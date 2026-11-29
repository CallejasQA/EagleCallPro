package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.example.audio.Mp3AudioRecorder
import com.example.audio.RecordingResult
import com.example.domain.model.LogLevel
import com.example.domain.repository.RecordingRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.io.File

/**
 * Active owner/trigger of call audio capture on Android 10–15.
 * Creating and starting AudioRecord directly from a connected AccessibilityService context
 * satisfies Android's AudioPolicyService rules so VOICE_RECOGNITION receives live call audio
 * instead of OS-silenced 0 dB buffers.
 */
class CallAccessibilityService : AccessibilityService(), KoinComponent {

    private val mp3AudioRecorder: Mp3AudioRecorder by inject()
    private val repository: RecordingRepository by inject()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeInstance = this
        _isConnected.value = true
        serviceScope.launch {
            repository.logDiagnostic(
                tag = "AccessibilityService",
                level = LogLevel.INFO,
                message = "CallAccessibilityService conectado: contexto privilegiado de audio listo."
            )
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally minimal: window content retrieval is disabled in XML config.
    }

    override fun onInterrupt() {
        // No interruption handling needed.
    }

    override fun onUnbind(intent: Intent?): Boolean {
        clearInstance()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        clearInstance()
        super.onDestroy()
    }

    private fun clearInstance() {
        if (activeInstance === this) {
            activeInstance = null
        }
        _isConnected.value = false
    }

    fun startAudioCapture(outputFile: File, onError: (String) -> Unit) {
        serviceScope.launch {
            repository.logDiagnostic(
                tag = "AccessibilityService",
                level = LogLevel.INFO,
                message = "Disparando captura MP3 desde contexto activo de AccessibilityService."
            )
        }
        mp3AudioRecorder.startRecording(
            captureContext = this@CallAccessibilityService,
            outputFile = outputFile,
            onError = onError
        )
    }

    suspend fun stopAudioCapture(): RecordingResult = mp3AudioRecorder.stopRecording()

    companion object {
        @Volatile
        private var activeInstance: CallAccessibilityService? = null

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun startCallCaptureIfConnected(outputFile: File, onError: (String) -> Unit): Boolean {
            val instance = activeInstance ?: return false
            instance.startAudioCapture(outputFile, onError)
            return true
        }

        suspend fun stopCallCaptureIfConnected(): RecordingResult? {
            val instance = activeInstance ?: return null
            return instance.stopAudioCapture()
        }
    }
}
