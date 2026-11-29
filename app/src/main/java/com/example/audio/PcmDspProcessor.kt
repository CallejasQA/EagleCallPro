package com.example.audio

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class PcmAnalysis(
    val maxAmplitude: Int,
    val rms: Double,
    val isEffectivelySilent: Boolean
)

/**
 * Pure DSP utility for analyzing PCM 16-bit buffers (Zero-Buffer / Silence detection)
 * and applying clamped digital gain boost before MP3 encoding.
 */
object PcmDspProcessor {

    // OS-silenced streams return 0s or tiny DC offsets <= 4
    private const val SILENCE_MAX_AMPLITUDE_THRESHOLD = 4
    private const val SILENCE_RMS_THRESHOLD = 1.5

    // If any chunk hits >= 15 amplitude, real acoustic/voice signal is confirmed immediately
    private const val ACTIVE_SIGNAL_AMPLITUDE_THRESHOLD = 15

    fun analyze(samples: ShortArray, count: Int): PcmAnalysis {
        if (count <= 0) {
            return PcmAnalysis(maxAmplitude = 0, rms = 0.0, isEffectivelySilent = true)
        }
        var maxAbs = 0
        var sumSquares = 0.0
        for (i in 0 until count) {
            val v = samples[i].toInt()
            val absVal = abs(v)
            if (absVal > maxAbs) maxAbs = absVal
            sumSquares += v.toDouble() * v.toDouble()
        }
        val rms = sqrt(sumSquares / count.toDouble())
        val isSilent = maxAbs <= SILENCE_MAX_AMPLITUDE_THRESHOLD && rms < SILENCE_RMS_THRESHOLD
        return PcmAnalysis(
            maxAmplitude = maxAbs,
            rms = rms,
            isEffectivelySilent = isSilent
        )
    }

    fun hasConfirmedSignal(analysis: PcmAnalysis): Boolean =
        analysis.maxAmplitude >= ACTIVE_SIGNAL_AMPLITUDE_THRESHOLD

    fun applyDigitalGain(samples: ShortArray, count: Int, gainMultiplier: Float) {
        if (count <= 0 || gainMultiplier == 1.0f) return
        for (i in 0 until count) {
            val boosted = (samples[i] * gainMultiplier).roundToInt()
            samples[i] = boosted
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
    }
}
