package com.example.domain.model

enum class RecordingStatus {
    COMPLETED,
    FAILED,
    CORRUPTED
}

data class CallRecording(
    val id: Long = 0L,
    val phoneNumber: String,
    val contactName: String?,
    val timestampStart: Long,
    val formattedDate: String,
    val durationSeconds: Long,
    val filePath: String,
    val fileSizeBytes: Long,
    val audioSourceUsed: String,
    val status: RecordingStatus
)
