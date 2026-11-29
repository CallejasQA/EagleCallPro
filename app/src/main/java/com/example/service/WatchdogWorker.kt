package com.example.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.domain.model.LogLevel
import com.example.domain.repository.RecordingRepository
import com.example.util.PermissionHealthChecker
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.concurrent.TimeUnit

class WatchdogWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams), KoinComponent {

    private val healthChecker: PermissionHealthChecker by inject()
    private val repository: RecordingRepository by inject()

    override suspend fun doWork(): Result {
        if (!healthChecker.hasCriticalRuntimePermissions()) {
            return Result.success()
        }

        if (!CallRecordingService.isServiceRunning.value) {
            repository.logDiagnostic(
                tag = "WatchdogWorker",
                level = LogLevel.WARN,
                message = "Servicio de grabación detenido. Ejecutando auto-recuperación."
            )
            runCatching {
                CallRecordingService.startMonitoring(applicationContext)
            }.onFailure { err ->
                repository.logDiagnostic(
                    tag = "WatchdogWorker",
                    level = LogLevel.ERROR,
                    message = "Fallo al reiniciar servicio desde Watchdog: ${err.message}"
                )
            }
        }
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "call_vault_service_watchdog"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<WatchdogWorker>(
                15L,
                TimeUnit.MINUTES
            ).build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
