package com.example.domain.model

enum class HealthCheckId {
    PHONE_STATE,
    CALL_LOG,
    RECORD_AUDIO,
    POST_NOTIFICATIONS,
    READ_CONTACTS,
    ACCESSIBILITY_SERVICE,
    BATTERY_OPTIMIZATION
}

data class HealthCheckItem(
    val id: HealthCheckId,
    val title: String,
    val description: String,
    val isGranted: Boolean,
    val isCritical: Boolean,
    val actionLabel: String
)

data class SystemHealthStatus(
    val checks: List<HealthCheckItem> = emptyList()
) {
    val totalCount: Int get() = checks.size
    val grantedCount: Int get() = checks.count { it.isGranted }
    val allCriticalGranted: Boolean get() = checks.filter { it.isCritical }.all { it.isGranted }
    val allGranted: Boolean get() = checks.isNotEmpty() && checks.all { it.isGranted }
}
