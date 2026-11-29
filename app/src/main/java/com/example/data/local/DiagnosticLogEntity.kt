package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.DiagnosticLog
import com.example.domain.model.LogLevel

@Entity(tableName = "diagnostic_logs")
data class DiagnosticLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val timestamp: Long,
    val formattedTime: String,
    val tag: String,
    val level: String,
    val message: String
)

fun DiagnosticLogEntity.toDomain(): DiagnosticLog = DiagnosticLog(
    id = id,
    timestamp = timestamp,
    formattedTime = formattedTime,
    tag = tag,
    level = runCatching { LogLevel.valueOf(level) }.getOrDefault(LogLevel.INFO),
    message = message
)
