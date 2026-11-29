package com.example.presentation.recordings

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioGainPreferences
import com.example.audio.AudioPlaybackManager
import com.example.audio.AudioPlaybackState
import com.example.domain.model.CallRecording
import com.example.domain.model.DiagnosticLog
import com.example.domain.model.LogLevel
import com.example.domain.model.SystemHealthStatus
import com.example.domain.repository.RecordingRepository
import com.example.domain.usecase.CheckSystemHealthUseCase
import com.example.domain.usecase.DeleteRecordingUseCase
import com.example.domain.usecase.ExportRecordingUseCase
import com.example.domain.usecase.ObserveRecordingsUseCase
import com.example.service.CallAccessibilityService
import com.example.service.CallRecordingService
import com.example.service.LiveRecordingBanner
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class RecordingsViewModel(
    private val observeRecordingsUseCase: ObserveRecordingsUseCase,
    private val deleteRecordingUseCase: DeleteRecordingUseCase,
    private val exportRecordingUseCase: ExportRecordingUseCase,
    private val checkSystemHealthUseCase: CheckSystemHealthUseCase,
    private val repository: RecordingRepository,
    private val playbackManager: AudioPlaybackManager,
    private val gainPreferences: AudioGainPreferences
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val recordings: StateFlow<List<CallRecording>> = _searchQuery
        .flatMapLatest { query -> observeRecordingsUseCase(query) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val diagnosticLogs: StateFlow<List<DiagnosticLog>> = repository.observeDiagnosticLogs()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _healthStatus = MutableStateFlow(checkSystemHealthUseCase())
    val healthStatus: StateFlow<SystemHealthStatus> = _healthStatus.asStateFlow()

    val isServiceRunning: StateFlow<Boolean> = CallRecordingService.isServiceRunning
    val isAccessibilityConnected: StateFlow<Boolean> = CallAccessibilityService.isConnected
    val liveRecording: StateFlow<LiveRecordingBanner> = CallRecordingService.liveRecording
    val playbackState: StateFlow<AudioPlaybackState> = playbackManager.playbackState
    val gainMultiplier: StateFlow<Float> = gainPreferences.gainMultiplier

    private val _recordingPendingDelete = MutableStateFlow<CallRecording?>(null)
    val recordingPendingDelete: StateFlow<CallRecording?> = _recordingPendingDelete.asStateFlow()

    private val _uiMessage = MutableStateFlow<String?>(null)
    val uiMessage: StateFlow<String?> = _uiMessage.asStateFlow()

    fun refreshHealth() {
        _healthStatus.value = checkSystemHealthUseCase()
    }

    fun onSearchQueryChange(newQuery: String) {
        _searchQuery.value = newQuery
    }

    fun togglePlayPause(recording: CallRecording) {
        playbackManager.togglePlayPause(recording)
    }

    fun seekTo(positionMs: Long) {
        playbackManager.seekTo(positionMs)
    }

    fun setPlaybackSpeed(speed: Float) {
        playbackManager.setPlaybackSpeed(speed)
    }

    fun requestDelete(recording: CallRecording) {
        _recordingPendingDelete.value = recording
    }

    fun cancelDelete() {
        _recordingPendingDelete.value = null
    }

    fun confirmDelete() {
        val target = _recordingPendingDelete.value ?: return
        _recordingPendingDelete.value = null
        viewModelScope.launch {
            playbackManager.stopIfPlaying(target.id)
            deleteRecordingUseCase(target)
            repository.logDiagnostic(
                tag = "Dashboard",
                level = LogLevel.INFO,
                message = "Grabación eliminada: ${target.phoneNumber} (${target.formattedDate})"
            )
            _uiMessage.value = "Grabación eliminada correctamente."
        }
    }

    fun createShareIntent(recording: CallRecording): Intent? {
        val intent = exportRecordingUseCase(recording)
        if (intent == null) {
            _uiMessage.value = "No se encontró el archivo MP3 para exportar."
        }
        return intent
    }

    fun ensureServiceActive(context: Context) {
        refreshHealth()
        if (_healthStatus.value.allCriticalGranted) {
            runCatching {
                CallRecordingService.startMonitoring(context)
            }.onFailure { err ->
                _uiMessage.value = "No se pudo iniciar el servicio: ${err.message}"
            }
        }
    }

    fun setGainMultiplier(gain: Float) {
        gainPreferences.setGainMultiplier(gain)
        _uiMessage.value = "Ganancia PCM ajustada a ${gain}x"
    }

    fun clearLogs() {
        viewModelScope.launch {
            repository.clearDiagnosticLogs()
        }
    }

    fun dismissMessage() {
        _uiMessage.value = null
    }
}
