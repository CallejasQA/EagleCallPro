package com.example.domain.usecase

import com.example.domain.model.CallRecording
import com.example.domain.repository.RecordingRepository

class DeleteRecordingUseCase(
    private val repository: RecordingRepository
) {
    suspend operator fun invoke(recording: CallRecording) {
        repository.deleteRecording(recording)
    }
}
