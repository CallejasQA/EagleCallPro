package com.example.presentation.health

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.LogLevel
import com.example.domain.model.SystemHealthStatus
import com.example.domain.repository.RecordingRepository
import com.example.domain.usecase.CheckSystemHealthUseCase
import com.example.service.CallRecordingService
import com.example.service.WatchdogWorker
import com.example.util.PermissionHealthChecker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PermissionHealthViewModel(
    private val checkSystemHealthUseCase: CheckSystemHealthUseCase,
    private val healthChecker: PermissionHealthChecker,
    private val repository: RecordingRepository
) : ViewModel() {

    private val _healthStatus = MutableStateFlow(checkSystemHealthUseCase())
    val healthStatus: StateFlow<SystemHealthStatus> = _healthStatus.asStateFlow()

    fun refreshHealth() {
        _healthStatus.value = checkSystemHealthUseCase()
    }

    fun getMissingRuntimePermissions(): Array<String> =
        healthChecker.missingRuntimePermissions()

    fun activateProtectionAndProceed(context: Context, onActivated: () -> Unit) {
        refreshHealth()
        if (!_healthStatus.value.allCriticalGranted) return

        viewModelScope.launch {
            repository.logDiagnostic(
                tag = "HealthGate",
                level = LogLevel.INFO,
                message = "Todos los permisos críticos verificados (${_healthStatus.value.grantedCount}/${_healthStatus.value.totalCount}). Iniciando protección activa."
            )
        }
        WatchdogWorker.schedule(context)
        CallRecordingService.startMonitoring(context)
        onActivated()
    }
}
