package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import com.example.domain.model.LogLevel
import com.example.domain.repository.RecordingRepository
import com.example.util.PermissionHealthChecker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class BootCompletedReceiver : BroadcastReceiver(), KoinComponent {

    private val healthChecker: PermissionHealthChecker by inject()
    private val repository: RecordingRepository by inject()

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (!healthChecker.hasCriticalRuntimePermissions()) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val incomingNumber = if (action == TelephonyManager.ACTION_PHONE_STATE_CHANGED) {
                    @Suppress("DEPRECATION")
                    intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
                } else {
                    null
                }

                repository.logDiagnostic(
                    tag = "BootReceiver",
                    level = LogLevel.INFO,
                    message = "Evento recibido ($action). Verificando servicio de escucha."
                )

                CallRecordingService.startMonitoring(
                    context = context,
                    hintIncomingNumber = incomingNumber
                )
            } catch (e: Exception) {
                repository.logDiagnostic(
                    tag = "BootReceiver",
                    level = LogLevel.ERROR,
                    message = "No se pudo arrancar servicio tras $action: ${e.message}"
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
