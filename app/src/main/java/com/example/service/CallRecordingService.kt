package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.audio.Mp3AudioRecorder
import com.example.domain.model.CallRecording
import com.example.domain.model.LogLevel
import com.example.domain.model.RecordingStatus
import com.example.domain.repository.RecordingRepository
import com.example.util.ContactNameResolver
import com.example.util.FileNamingHelper
import com.example.util.PermissionHealthChecker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import java.io.File

data class LiveRecordingBanner(
    val isRecording: Boolean = false,
    val phoneNumber: String = "",
    val contactName: String? = null,
    val startedAtMs: Long = 0L
)

class CallRecordingService : Service() {

    private val repository: RecordingRepository by inject()
    private val healthChecker: PermissionHealthChecker by inject()
    private val contactNameResolver: ContactNameResolver by inject()
    private val mp3AudioRecorder: Mp3AudioRecorder by inject()

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var callStateObserver: CallStateObserver? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private var activeRecordingStartMs: Long = 0L
    private var activeRecordingNumber: String = "UNKNOWN"
    private var activeRecordingContact: String? = null
    private var activeRecordingFile: File? = null
    private var hintedIncomingNumber: String? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        _isServiceRunning.value = true

        callStateObserver = CallStateObserver(
            context = this,
            onIncomingCallRinging = { number ->
                val resolved = number?.takeIf { it.isNotBlank() } ?: hintedIncomingNumber
                activeRecordingNumber = FileNamingHelper.sanitizePhoneNumber(resolved)
                serviceScope.launch {
                    repository.logDiagnostic(
                        tag = "CallState",
                        level = LogLevel.INFO,
                        message = "Llamada entrante sonando: $activeRecordingNumber"
                    )
                }
            },
            onIncomingCallAnswered = { number ->
                handleIncomingCallAnswered(number)
            },
            onCallEnded = {
                handleCallEnded()
            },
            onDiagnostic = { msg ->
                serviceScope.launch {
                    repository.logDiagnostic("CallState", LogLevel.INFO, msg)
                }
            }
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        intent?.getStringExtra(EXTRA_HINT_NUMBER)?.takeIf { it.isNotBlank() }?.let {
            hintedIncomingNumber = it
        }

        if (!healthChecker.hasCriticalRuntimePermissions()) {
            serviceScope.launch {
                repository.logDiagnostic(
                    tag = "CallRecordingService",
                    level = LogLevel.WARN,
                    message = "Servicio detenido por falta de permisos críticos."
                )
            }
            stopSelf()
            return START_NOT_STICKY
        }

        promoteToForeground(
            isRecording = _liveRecording.value.isRecording,
            phoneNumber = _liveRecording.value.phoneNumber
        )

        callStateObserver?.start()
        return START_STICKY
    }

    private fun handleIncomingCallAnswered(rawNumber: String?) {
        serviceScope.launch {
            // Brief delay allows CallLog or telephony extras to settle if needed
            val candidateNumber = rawNumber?.takeIf { it.isNotBlank() }
                ?: hintedIncomingNumber?.takeIf { it.isNotBlank() }
                ?: contactNameResolver.queryLatestIncomingNumberFromCallLog()

            val sanitizedNumber = FileNamingHelper.sanitizePhoneNumber(candidateNumber)
            val contactName = contactNameResolver.resolveContactName(sanitizedNumber)
            val startMs = System.currentTimeMillis()
            val outFile = FileNamingHelper.createRecordingFile(
                context = applicationContext,
                rawNumber = sanitizedNumber,
                timestampMillis = startMs
            )

            activeRecordingStartMs = startMs
            activeRecordingNumber = sanitizedNumber
            activeRecordingContact = contactName
            activeRecordingFile = outFile

            acquireWakeLock()

            _liveRecording.value = LiveRecordingBanner(
                isRecording = true,
                phoneNumber = sanitizedNumber,
                contactName = contactName,
                startedAtMs = startMs
            )

            promoteToForeground(isRecording = true, phoneNumber = contactName ?: sanitizedNumber)

            val triggeredByAccessibility = CallAccessibilityService.startCallCaptureIfConnected(
                outputFile = outFile,
                onError = { errorMsg ->
                    serviceScope.launch {
                        repository.logDiagnostic("CallRecordingService", LogLevel.ERROR, errorMsg)
                    }
                }
            )

            if (!triggeredByAccessibility) {
                repository.logDiagnostic(
                    tag = "CallRecordingService",
                    level = LogLevel.WARN,
                    message = "AccessibilityService desconectado; iniciando captura fallback desde CallRecordingService."
                )
                mp3AudioRecorder.startRecording(
                    captureContext = this@CallRecordingService,
                    outputFile = outFile,
                    onError = { errorMsg ->
                        serviceScope.launch {
                            repository.logDiagnostic("CallRecordingService", LogLevel.ERROR, errorMsg)
                        }
                    }
                )
            }
        }
    }

    private fun handleCallEnded() {
        serviceScope.launch {
            // Allow trailing voice frames to flush cleanly
            delay(250L)
            val result = CallAccessibilityService.stopCallCaptureIfConnected()
                ?: mp3AudioRecorder.stopRecording()
            releaseWakeLock()

            val startMs = activeRecordingStartMs.takeIf { it > 0L } ?: System.currentTimeMillis()
            val finalNumber = activeRecordingNumber.ifBlank { "UNKNOWN" }

            // Re-try CallLog lookup if number was unavailable at ring time
            val resolvedNumber = if (finalNumber == "UNKNOWN") {
                val fromLog = contactNameResolver.queryLatestIncomingNumberFromCallLog()
                FileNamingHelper.sanitizePhoneNumber(fromLog)
            } else {
                finalNumber
            }

            val resolvedContact = activeRecordingContact
                ?: contactNameResolver.resolveContactName(resolvedNumber)

            val status = when {
                result.success && result.fileSizeBytes > 512L -> RecordingStatus.COMPLETED
                result.fileSizeBytes > 0L -> RecordingStatus.CORRUPTED
                else -> RecordingStatus.FAILED
            }

            val recording = CallRecording(
                phoneNumber = resolvedNumber,
                contactName = resolvedContact,
                timestampStart = startMs,
                formattedDate = FileNamingHelper.formatIso8601(startMs),
                durationSeconds = result.durationSeconds,
                filePath = result.filePath.ifBlank { activeRecordingFile?.absolutePath.orEmpty() },
                fileSizeBytes = result.fileSizeBytes,
                audioSourceUsed = result.audioSourceUsed,
                status = status
            )

            repository.insertRecording(recording)
            repository.logDiagnostic(
                tag = "CallRecordingService",
                level = if (status == RecordingStatus.COMPLETED) LogLevel.INFO else LogLevel.WARN,
                message = "Grabación finalizada ($status): $resolvedNumber | ${result.durationSeconds}s | ${result.fileSizeBytes}B | Fuente=${result.audioSourceUsed}"
            )

            hintedIncomingNumber = null
            activeRecordingFile = null
            activeRecordingStartMs = 0L
            _liveRecording.value = LiveRecordingBanner(isRecording = false)
            promoteToForeground(isRecording = false, phoneNumber = "")
        }
    }

    private fun promoteToForeground(isRecording: Boolean, phoneNumber: String) {
        val notification = buildNotification(isRecording, phoneNumber)
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
            0
        }

        runCatching {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                serviceType
            )
        }.onFailure { err ->
            serviceScope.launch {
                repository.logDiagnostic(
                    tag = "CallRecordingService",
                    level = LogLevel.ERROR,
                    message = "Error iniciando ForegroundService: ${err.message}"
                )
            }
        }
    }

    private fun buildNotification(isRecording: Boolean, phoneNumber: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelId = if (isRecording) CHANNEL_RECORDING else CHANNEL_MONITORING
        val title = if (isRecording) {
            getString(R.string.status_recording_now)
        } else {
            getString(R.string.status_active_listening)
        }
        val body = if (isRecording) {
            "Capturando llamada entrante de $phoneNumber en MP3 (192 kbps)"
        } else {
            "Vigilancia permanente de llamadas entrantes lista"
        }

        return NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(
                if (isRecording) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_LOW
            )
            .setCategory(
                if (isRecording) NotificationCompat.CATEGORY_CALL else NotificationCompat.CATEGORY_SERVICE
            )
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val monitoringChannel = NotificationChannel(
                CHANNEL_MONITORING,
                getString(R.string.notification_channel_monitoring_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_monitoring_desc)
                setShowBadge(false)
            }
            val recordingChannel = NotificationChannel(
                CHANNEL_RECORDING,
                getString(R.string.notification_channel_recording_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.notification_channel_recording_desc)
                setSound(null, null)
            }
            manager.createNotificationChannel(monitoringChannel)
            manager.createNotificationChannel(recordingChannel)
        }
    }

    private fun acquireWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) return
            val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            wakeLock = powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "CallVault::RecordingWakeLock"
            ).apply {
                setReferenceCounted(false)
                // Safety timeout of 4 hours max
                acquire(4 * 60 * 60 * 1000L)
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
            wakeLock = null
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        // Re-schedule Watchdog if user swipes the app away from Recents
        WatchdogWorker.schedule(applicationContext)
    }

    override fun onDestroy() {
        _isServiceRunning.value = false
        _liveRecording.value = LiveRecordingBanner(isRecording = false)
        callStateObserver?.stop()
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val NOTIFICATION_ID = 1001
        private const val CHANNEL_MONITORING = "call_vault_monitoring"
        private const val CHANNEL_RECORDING = "call_vault_recording"
        private const val EXTRA_HINT_NUMBER = "extra_hint_number"

        private val _isServiceRunning = MutableStateFlow(false)
        val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

        private val _liveRecording = MutableStateFlow(LiveRecordingBanner())
        val liveRecording: StateFlow<LiveRecordingBanner> = _liveRecording.asStateFlow()

        fun startMonitoring(context: Context, hintIncomingNumber: String? = null) {
            val intent = Intent(context, CallRecordingService::class.java).apply {
                if (!hintIncomingNumber.isNullOrBlank()) {
                    putExtra(EXTRA_HINT_NUMBER, hintIncomingNumber)
                }
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopMonitoring(context: Context) {
            context.stopService(Intent(context, CallRecordingService::class.java))
        }
    }
}
