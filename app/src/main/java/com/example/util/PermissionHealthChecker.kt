package com.example.util

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.content.ContextCompat
import com.example.domain.model.HealthCheckId
import com.example.domain.model.HealthCheckItem
import com.example.domain.model.SystemHealthStatus
import com.example.service.CallAccessibilityService

class PermissionHealthChecker(private val context: Context) {

    fun evaluate(): SystemHealthStatus {
        val checks = listOf(
            HealthCheckItem(
                id = HealthCheckId.PHONE_STATE,
                title = "Estado del Teléfono (READ_PHONE_STATE)",
                description = "Detecta el timbre de llamada entrante, respuesta y colgado en tiempo real.",
                isGranted = hasPermission(Manifest.permission.READ_PHONE_STATE),
                isCritical = true,
                actionLabel = "Conceder"
            ),
            HealthCheckItem(
                id = HealthCheckId.CALL_LOG,
                title = "Registro de Llamadas (READ_CALL_LOG)",
                description = "Obligatorio en Android 9+ para identificar el número telefónico entrante.",
                isGranted = hasPermission(Manifest.permission.READ_CALL_LOG),
                isCritical = true,
                actionLabel = "Conceder"
            ),
            HealthCheckItem(
                id = HealthCheckId.RECORD_AUDIO,
                title = "Captura de Audio (RECORD_AUDIO)",
                description = "Autoriza la captura PCM directa y codificación MP3 durante llamadas.",
                isGranted = hasPermission(Manifest.permission.RECORD_AUDIO),
                isCritical = true,
                actionLabel = "Conceder"
            ),
            HealthCheckItem(
                id = HealthCheckId.POST_NOTIFICATIONS,
                title = "Notificaciones (POST_NOTIFICATIONS)",
                description = "Muestra el estado persistente del servicio en primer plano en Android 13+.",
                isGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    hasPermission(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    true
                },
                isCritical = true,
                actionLabel = "Conceder"
            ),
            HealthCheckItem(
                id = HealthCheckId.READ_CONTACTS,
                title = "Resolución de Contactos (READ_CONTACTS)",
                description = "Asocia automáticamente el número entrante con el nombre en tu agenda.",
                isGranted = hasPermission(Manifest.permission.READ_CONTACTS),
                isCritical = false,
                actionLabel = "Conceder"
            ),
            HealthCheckItem(
                id = HealthCheckId.ACCESSIBILITY_SERVICE,
                title = "Servicio de Accesibilidad de Audio",
                description = "Habilita el acceso al flujo de voz en dispositivos Android 10–15.",
                isGranted = isAccessibilityServiceEnabled(),
                isCritical = true,
                actionLabel = "Abrir Accesibilidad"
            ),
            HealthCheckItem(
                id = HealthCheckId.BATTERY_OPTIMIZATION,
                title = "Exención de Optimización de Batería",
                description = "Evita que Doze Mode o el fabricante cierren el servicio de escucha.",
                isGranted = isIgnoringBatteryOptimizations(),
                isCritical = true,
                actionLabel = "Desactivar Ahorro"
            )
        )
        return SystemHealthStatus(checks = checks)
    }

    fun hasCriticalRuntimePermissions(): Boolean {
        val base = hasPermission(Manifest.permission.READ_PHONE_STATE) &&
            hasPermission(Manifest.permission.READ_CALL_LOG) &&
            hasPermission(Manifest.permission.RECORD_AUDIO)
        val notifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasPermission(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }
        return base && notifications
    }

    fun missingRuntimePermissions(): Array<String> {
        val required = mutableListOf(
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_CONTACTS
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            required.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        return required.filter { !hasPermission(it) }.toTypedArray()
    }

    private fun hasPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun isAccessibilityServiceEnabled(): Boolean {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        val expectedComponent = ComponentName(context, CallAccessibilityService::class.java)
        val enabledByManager = am?.getEnabledAccessibilityServiceList(
            AccessibilityServiceInfo.FEEDBACK_ALL_MASK
        )?.any { info ->
            val serviceInfo = info.resolveInfo?.serviceInfo
            serviceInfo != null &&
                serviceInfo.packageName == context.packageName &&
                serviceInfo.name == CallAccessibilityService::class.java.name
        } == true

        if (enabledByManager) return true

        val enabledServicesSetting = runCatching {
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            )
        }.getOrNull().orEmpty()

        return enabledServicesSetting.split(':').any { componentString ->
            val parsed = ComponentName.unflattenFromString(componentString)
            parsed == expectedComponent
        }
    }

    fun isIgnoringBatteryOptimizations(): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            ?: return false
        return powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }
}
