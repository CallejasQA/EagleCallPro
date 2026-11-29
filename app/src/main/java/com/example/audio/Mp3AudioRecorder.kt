package com.example.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max

data class RecordingResult(
    val filePath: String,
    val fileSizeBytes: Long,
    val durationSeconds: Long,
    val audioSourceUsed: String,
    val success: Boolean,
    val errorMessage: String? = null
)

/**
 * Captures raw PCM audio (MONO, 16-bit, 44100 Hz / 16000 Hz fallback) via AudioRecord
 * bound to the active AccessibilityService Context (API 31+ setContext + privacySensitive=false),
 * performs a real-time 1.5s Zero-Buffer silence detector across:
 *   1. VOICE_RECOGNITION (primary)
 *   2. VOICE_COMMUNICATION (fallback 1)
 *   3. MIC (fallback 2)
 * applies configurable clamped PCM digital gain (2.5x - 3.5x), and encodes in real time to MP3 (192 kbps).
 */
class Mp3AudioRecorder(
    private val gainPreferences: AudioGainPreferences,
    private val encoderFactory: () -> Mp3Encoder = { LameMp3Encoder() },
    private val onDiagnosticLog: suspend (tag: String, isError: Boolean, isWarn: Boolean, message: String) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val isRecording = AtomicBoolean(false)
    private var recordingJob: Job? = null

    private var activeOutputFile: File? = null
    private var activeSourceLabel: String = "UNKNOWN"
    private var startedAtMs: Long = 0L

    private data class AudioSourceCandidate(val source: Int, val label: String)

    private val sourcePriority = listOf(
        AudioSourceCandidate(MediaRecorder.AudioSource.VOICE_RECOGNITION, "VOICE_RECOGNITION"),
        AudioSourceCandidate(MediaRecorder.AudioSource.VOICE_COMMUNICATION, "VOICE_COMMUNICATION"),
        AudioSourceCandidate(MediaRecorder.AudioSource.MIC, "MIC")
    )

    private data class ActiveAudioStream(
        val audioRecord: AudioRecord,
        val sampleRate: Int,
        val bufferSizeBytes: Int,
        val sourceLabel: String,
        val preBufferedChunks: List<ShortArray>
    )

    fun startRecording(
        captureContext: Context,
        outputFile: File,
        onError: (String) -> Unit = {}
    ) {
        if (!isRecording.compareAndSet(false, true)) return

        activeOutputFile = outputFile
        startedAtMs = System.currentTimeMillis()
        activeSourceLabel = "UNKNOWN"

        recordingJob = scope.launch {
            var audioRecord: AudioRecord? = null
            var encoder: Mp3Encoder? = null
            var outputStream: BufferedOutputStream? = null

            try {
                outputFile.parentFile?.mkdirs()

                val activeStream = acquireNonSilentAudioStream(captureContext)
                if (activeStream == null) {
                    val msg = "Ninguna fuente de audio disponible (hardware ocupado o bloqueado)."
                    onDiagnosticLog("Mp3AudioRecorder", true, false, msg)
                    isRecording.set(false)
                    onError(msg)
                    return@launch
                }

                audioRecord = activeStream.audioRecord
                val sampleRate = activeStream.sampleRate
                val bufferSizeInBytes = activeStream.bufferSizeBytes
                activeSourceLabel = activeStream.sourceLabel

                val gainMultiplier = gainPreferences.getCurrentGain()

                encoder = encoderFactory().apply {
                    open(
                        sampleRate = sampleRate,
                        channels = 1,
                        bitrateKbps = 192,
                        quality = 2
                    )
                }

                outputStream = BufferedOutputStream(FileOutputStream(outputFile), 16384)

                // Encode any audio already captured during the 1.5s Zero-Buffer probe so 0ms is lost
                for (chunk in activeStream.preBufferedChunks) {
                    PcmDspProcessor.applyDigitalGain(chunk, chunk.size, gainMultiplier)
                    val encoded = encoder.encode(pcm = chunk, offset = 0, samplesCount = chunk.size)
                    if (encoded.isNotEmpty()) {
                        outputStream.write(encoded)
                    }
                }

                onDiagnosticLog(
                    "Mp3AudioRecorder",
                    false,
                    false,
                    "Grabación MP3 activa: fuente=$activeSourceLabel, rate=${sampleRate}Hz, ganancia=${gainMultiplier}x, 192kbps"
                )

                val shortBufferSize = (bufferSizeInBytes / 2).coerceAtLeast(2048)
                val pcmBuffer = ShortArray(shortBufferSize)

                while (isActive && isRecording.get()) {
                    val readSamples = audioRecord.read(pcmBuffer, 0, pcmBuffer.size)
                    if (readSamples > 0) {
                        val liveGain = gainPreferences.getCurrentGain()
                        PcmDspProcessor.applyDigitalGain(pcmBuffer, readSamples, liveGain)
                        val encodedBytes = encoder.encode(
                            pcm = pcmBuffer,
                            offset = 0,
                            samplesCount = readSamples
                        )
                        if (encodedBytes.isNotEmpty()) {
                            outputStream.write(encodedBytes)
                        }
                    } else if (readSamples == AudioRecord.ERROR_INVALID_OPERATION ||
                        readSamples == AudioRecord.ERROR_DEAD_OBJECT
                    ) {
                        onDiagnosticLog(
                            "Mp3AudioRecorder",
                            true,
                            false,
                            "Interrupción de hardware AudioRecord (código=$readSamples)."
                        )
                        break
                    }
                }

                val flushedBytes = encoder.closeAndFlush()
                if (flushedBytes.isNotEmpty()) {
                    outputStream.write(flushedBytes)
                }
                encoder = null
                outputStream.flush()
            } catch (ce: CancellationException) {
                throw ce
            } catch (unsatisfied: UnsatisfiedLinkError) {
                val msg = "Error cargando librería nativa LAME MP3: ${unsatisfied.message}"
                onDiagnosticLog("Mp3AudioRecorder", true, false, msg)
                onError(msg)
            } catch (se: SecurityException) {
                val msg = "Permiso de audio revocado durante captura: ${se.message}"
                onDiagnosticLog("Mp3AudioRecorder", true, false, msg)
                onError(msg)
            } catch (e: Exception) {
                val msg = "Error en motor MP3: ${e.message}"
                onDiagnosticLog("Mp3AudioRecorder", true, false, msg)
                onError(msg)
            } finally {
                runCatching { encoder?.closeAndFlush() }
                runCatching { outputStream?.close() }
                runCatching {
                    audioRecord?.let { rec ->
                        if (rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                            rec.stop()
                        }
                        rec.release()
                    }
                }
                isRecording.set(false)
            }
        }
    }

    suspend fun stopRecording(): RecordingResult {
        isRecording.set(false)
        recordingJob?.cancelAndJoin()
        recordingJob = null

        val file = activeOutputFile
        val elapsedSec = ((System.currentTimeMillis() - startedAtMs) / 1000L).coerceAtLeast(0L)
        val sizeBytes = if (file != null && file.exists()) file.length() else 0L

        return RecordingResult(
            filePath = file?.absolutePath.orEmpty(),
            fileSizeBytes = sizeBytes,
            durationSeconds = elapsedSec,
            audioSourceUsed = activeSourceLabel,
            success = file != null && file.exists() && sizeBytes > 128L,
            errorMessage = if (sizeBytes <= 128L) "Archivo MP3 vacío o sin frames válidos." else null
        )
    }

    /**
     * Iterates strict priority cascade:
     *   VOICE_RECOGNITION -> VOICE_COMMUNICATION -> MIC
     * Starts AudioRecord and runs up to 1.5s Zero-Buffer silence detection.
     * If OS returns 0s / sub-threshold silence (or isClientSilenced), releases immediately (<200ms)
     * and jumps to the next AudioSource.
     */
    @SuppressLint("MissingPermission")
    private suspend fun acquireNonSilentAudioStream(captureContext: Context): ActiveAudioStream? {
        val sampleRates = intArrayOf(44100, 16000)

        for ((index, candidate) in sourcePriority.withIndex()) {
            val isLastCandidate = index == sourcePriority.lastIndex

            for (rate in sampleRates) {
                val minBuf = AudioRecord.getMinBufferSize(
                    rate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                if (minBuf == AudioRecord.ERROR || minBuf == AudioRecord.ERROR_BAD_VALUE) {
                    continue
                }

                val targetBuffer = max(minBuf * 2, 4096)
                var record: AudioRecord? = null

                try {
                    record = buildAudioRecord(
                        captureContext = captureContext,
                        audioSource = candidate.source,
                        sampleRate = rate,
                        bufferSizeBytes = targetBuffer
                    )

                    if (record.state != AudioRecord.STATE_INITIALIZED) {
                        record.release()
                        onDiagnosticLog(
                            "AudioFallback",
                            false,
                            true,
                            "Fuente ${candidate.label} @ ${rate}Hz no inicializada. Probando siguiente."
                        )
                        continue
                    }

                    record.startRecording()
                    if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                        record.release()
                        continue
                    }

                    // Probe up to 1.5 seconds of PCM samples to detect silent/blocked stream
                    val probeMaxSamples = (rate * 1.5).toInt()
                    val chunkSamples = max(targetBuffer / 4, 1024)
                    val tempBuf = ShortArray(chunkSamples)
                    val capturedChunks = mutableListOf<ShortArray>()

                    var probedSamples = 0
                    var maxAmplitudeSeen = 0
                    var maxRmsSeen = 0.0
                    var confirmedNonSilent = false

                    while (probedSamples < probeMaxSamples && isRecording.get()) {
                        val read = record.read(tempBuf, 0, tempBuf.size)
                        if (read <= 0) break

                        val analysis = PcmDspProcessor.analyze(tempBuf, read)
                        if (analysis.maxAmplitude > maxAmplitudeSeen) {
                            maxAmplitudeSeen = analysis.maxAmplitude
                        }
                        if (analysis.rms > maxRmsSeen) {
                            maxRmsSeen = analysis.rms
                        }

                        capturedChunks.add(tempBuf.copyOf(read))
                        probedSamples += read

                        if (PcmDspProcessor.hasConfirmedSignal(analysis)) {
                            confirmedNonSilent = true
                            break
                        }

                        // Fast-path check on Android 10+ if system explicitly marks this client silenced
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && probedSamples >= (rate * 0.4).toInt()) {
                            val silencedByPolicy = runCatching {
                                record.activeRecordingConfiguration?.isClientSilenced == true
                            }.getOrDefault(false)
                            if (silencedByPolicy && maxAmplitudeSeen <= 4) {
                                onDiagnosticLog(
                                    "ZeroBufferDetector",
                                    false,
                                    true,
                                    "${candidate.label} silenciada por AudioPolicyService (isClientSilenced=true)."
                                )
                                break
                            }
                        }
                    }

                    val streamHasAudio = confirmedNonSilent || (maxAmplitudeSeen > 4 && maxRmsSeen >= 1.5)
                    if (streamHasAudio) {
                        return ActiveAudioStream(
                            audioRecord = record,
                            sampleRate = rate,
                            bufferSizeBytes = targetBuffer,
                            sourceLabel = candidate.label,
                            preBufferedChunks = capturedChunks
                        )
                    }

                    // Stream produced 0s / silence over probe window
                    if (!isLastCandidate) {
                        onDiagnosticLog(
                            "ZeroBufferDetector",
                            false,
                            true,
                            "Silencio detectado en ${candidate.label} (max=$maxAmplitudeSeen, rms=${"%.2f".format(maxRmsSeen)}). Saltando al siguiente AudioSource."
                        )
                        runCatching {
                            record.stop()
                            record.release()
                        }
                        // Move immediately to next AudioSource in cascade (do not waste time retrying 16kHz on blocked source)
                        break
                    } else {
                        onDiagnosticLog(
                            "ZeroBufferDetector",
                            false,
                            true,
                            "Último fallback (${candidate.label}) en silencio inicial (max=$maxAmplitudeSeen). Manteniendo captura abierta."
                        )
                        return ActiveAudioStream(
                            audioRecord = record,
                            sampleRate = rate,
                            bufferSizeBytes = targetBuffer,
                            sourceLabel = candidate.label,
                            preBufferedChunks = capturedChunks
                        )
                    }
                } catch (se: SecurityException) {
                    runCatching { record?.release() }
                    onDiagnosticLog(
                        "AudioFallback",
                        true,
                        false,
                        "Fuente ${candidate.label} bloqueada por SecurityException: ${se.message}"
                    )
                    break
                } catch (e: Exception) {
                    runCatching { record?.release() }
                    onDiagnosticLog(
                        "AudioFallback",
                        false,
                        true,
                        "Fuente ${candidate.label} @ ${rate}Hz falló (${e.message})."
                    )
                }
            }
        }
        return null
    }

    @SuppressLint("MissingPermission")
    private fun buildAudioRecord(
        captureContext: Context,
        audioSource: Int,
        sampleRate: Int,
        bufferSizeBytes: Int
    ): AudioRecord {
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
            .build()

        val builder = AudioRecord.Builder()
            .setAudioSource(audioSource)
            .setAudioFormat(format)
            .setBufferSizeInBytes(bufferSizeBytes)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setPrivacySensitive(false)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setContext(captureContext)
        }

        return builder.build()
    }
}
