package com.example.domain.repository

import com.example.domain.model.CallRecording
import com.example.domain.model.DiagnosticLog
import com.example.domain.model.LogLevel
import kotlinx.coroutines.flow.Flow

interface RecordingRepository {
    fun observeRecordings(query: String = ""): Flow<List<CallRecording>>
    suspend fun insertRecording(recording: CallRecording): Long
    suspend fun updateRecording(recording: CallRecording)
    suspend fun deleteRecording(recording: CallRecording)
    fun observeDiagnosticLogs(): Flow<List<DiagnosticLog>>
    suspend fun logDiagnostic(tag: String, level: LogLevel, message: String)
    suspend fun clearDiagnosticLogs()
}
