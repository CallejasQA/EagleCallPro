package com.example.data.repository

import com.example.data.local.CallRecordingDao
import com.example.data.local.DiagnosticLogDao
import com.example.data.local.DiagnosticLogEntity
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.domain.model.CallRecording
import com.example.domain.model.DiagnosticLog
import com.example.domain.model.LogLevel
import com.example.domain.repository.RecordingRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class RecordingRepositoryImpl(
    private val recordingDao: CallRecordingDao,
    private val diagnosticLogDao: DiagnosticLogDao
) : RecordingRepository {

    override fun observeRecordings(query: String): Flow<List<CallRecording>> {
        val source = if (query.isBlank()) {
            recordingDao.observeAll()
        } else {
            recordingDao.searchRecordings(query)
        }
        return source.map { list -> list.map { it.toDomain() } }
    }

    override suspend fun insertRecording(recording: CallRecording): Long =
        withContext(Dispatchers.IO) {
            recordingDao.insert(recording.toEntity())
        }

    override suspend fun updateRecording(recording: CallRecording) =
        withContext(Dispatchers.IO) {
            recordingDao.update(recording.toEntity())
        }

    override suspend fun deleteRecording(recording: CallRecording) =
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(recording.filePath)
                if (file.exists()) {
                    file.delete()
                }
            }.onFailure { err ->
                logDiagnostic(
                    tag = "Repository",
                    level = LogLevel.WARN,
                    message = "No se pudo eliminar el archivo físico: ${err.message}"
                )
            }
            recordingDao.deleteById(recording.id)
        }

    override fun observeDiagnosticLogs(): Flow<List<DiagnosticLog>> =
        diagnosticLogDao.observeRecentLogs().map { logs -> logs.map { it.toDomain() } }

    override suspend fun logDiagnostic(tag: String, level: LogLevel, message: String) {
        withContext(Dispatchers.IO) {
            runCatching {
                val now = System.currentTimeMillis()
                val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                diagnosticLogDao.insert(
                    DiagnosticLogEntity(
                        timestamp = now,
                        formattedTime = formatter.format(Date(now)),
                        tag = tag,
                        level = level.name,
                        message = message
                    )
                )
                diagnosticLogDao.pruneOldLogs()
            }
        }
    }

    override suspend fun clearDiagnosticLogs() = withContext(Dispatchers.IO) {
        diagnosticLogDao.clearAll()
    }
}
