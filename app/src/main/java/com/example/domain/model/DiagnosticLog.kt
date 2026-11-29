package com.example.domain.model

enum class LogLevel {
    INFO,
    WARN,
    ERROR
}

data class DiagnosticLog(
    val id: Long = 0L,
    val timestamp: Long,
    val formattedTime: String,
    val tag: String,
    val level: LogLevel,
    val message: String
)
