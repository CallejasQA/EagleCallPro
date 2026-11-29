package com.example.di

import androidx.room.Room
import com.example.audio.AudioGainPreferences
import com.example.audio.AudioPlaybackManager
import com.example.audio.LameMp3Encoder
import com.example.audio.Mp3AudioRecorder
import com.example.audio.Mp3Encoder
import com.example.data.local.CallVaultDatabase
import com.example.data.repository.RecordingRepositoryImpl
import com.example.domain.model.LogLevel
import com.example.domain.repository.RecordingRepository
import com.example.domain.usecase.CheckSystemHealthUseCase
import com.example.domain.usecase.DeleteRecordingUseCase
import com.example.domain.usecase.ExportRecordingUseCase
import com.example.domain.usecase.ObserveRecordingsUseCase
import com.example.presentation.health.PermissionHealthViewModel
import com.example.presentation.recordings.RecordingsViewModel
import com.example.util.ContactNameResolver
import com.example.util.PermissionHealthChecker
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    single {
        Room.databaseBuilder(
            androidContext(),
            CallVaultDatabase::class.java,
            CallVaultDatabase.DATABASE_NAME
        ).build()
    }

    single { get<CallVaultDatabase>().callRecordingDao() }
    single { get<CallVaultDatabase>().diagnosticLogDao() }

    single<RecordingRepository> {
        RecordingRepositoryImpl(
            recordingDao = get(),
            diagnosticLogDao = get()
        )
    }

    single { PermissionHealthChecker(androidContext()) }
    single { ContactNameResolver(androidContext()) }
    single { AudioGainPreferences(androidContext()) }

    factory { ObserveRecordingsUseCase(get()) }
    factory { DeleteRecordingUseCase(get()) }
    factory { ExportRecordingUseCase(androidContext()) }
    factory { CheckSystemHealthUseCase(get()) }

    factory<Mp3Encoder> { LameMp3Encoder() }

    single {
        val repo: RecordingRepository = get()
        Mp3AudioRecorder(
            gainPreferences = get(),
            encoderFactory = { LameMp3Encoder() },
            onDiagnosticLog = { tag, isError, isWarn, message ->
                val level = when {
                    isError -> LogLevel.ERROR
                    isWarn -> LogLevel.WARN
                    else -> LogLevel.INFO
                }
                repo.logDiagnostic(
                    tag = tag,
                    level = level,
                    message = message
                )
            }
        )
    }

    single { AudioPlaybackManager(androidContext()) }

    viewModel {
        PermissionHealthViewModel(
            checkSystemHealthUseCase = get(),
            healthChecker = get(),
            repository = get()
        )
    }

    viewModel {
        RecordingsViewModel(
            observeRecordingsUseCase = get(),
            deleteRecordingUseCase = get(),
            exportRecordingUseCase = get(),
            checkSystemHealthUseCase = get(),
            repository = get(),
            playbackManager = get(),
            gainPreferences = get()
        )
    }
}
