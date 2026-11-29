package com.example.domain.usecase

import com.example.domain.model.CallRecording
import com.example.domain.repository.RecordingRepository
import kotlinx.coroutines.flow.Flow

class ObserveRecordingsUseCase(
    private val repository: RecordingRepository
) {
    operator fun invoke(query: String): Flow<List<CallRecording>> =
        repository.observeRecordings(query.trim())
}
