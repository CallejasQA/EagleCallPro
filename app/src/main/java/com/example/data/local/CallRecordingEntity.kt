package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.CallRecording
import com.example.domain.model.RecordingStatus

@Entity(tableName = "call_recordings")
data class CallRecordingEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val phoneNumber: String,
    val contactName: String?,
    val timestampStart: Long,
    val formattedDate: String,
    val durationSeconds: Long,
    val filePath: String,
    val fileSizeBytes: Long,
    val audioSourceUsed: String,
    val status: String
)

fun CallRecordingEntity.toDomain(): CallRecording = CallRecording(
    id = id,
    phoneNumber = phoneNumber,
    contactName = contactName,
    timestampStart = timestampStart,
    formattedDate = formattedDate,
    durationSeconds = durationSeconds,
    filePath = filePath,
    fileSizeBytes = fileSizeBytes,
    audioSourceUsed = audioSourceUsed,
    status = runCatching { RecordingStatus.valueOf(status) }.getOrDefault(RecordingStatus.CORRUPTED)
)

fun CallRecording.toEntity(): CallRecordingEntity = CallRecordingEntity(
    id = id,
    phoneNumber = phoneNumber,
    contactName = contactName,
    timestampStart = timestampStart,
    formattedDate = formattedDate,
    durationSeconds = durationSeconds,
    filePath = filePath,
    fileSizeBytes = fileSizeBytes,
    audioSourceUsed = audioSourceUsed,
    status = status.name
)
