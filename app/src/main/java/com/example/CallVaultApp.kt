package com.example

import android.app.Application
import androidx.work.Configuration
import androidx.work.WorkManager
import com.example.di.appModule
import com.example.service.CallRecordingService
import com.example.service.WatchdogWorker
import com.example.util.PermissionHealthChecker
import org.koin.android.ext.android.inject
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin

class CallVaultApp : Application(), Configuration.Provider {

    private val healthChecker: PermissionHealthChecker by inject()

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(android.util.Log.INFO)
            .build()

    override fun onCreate() {
        super.onCreate()
        if (GlobalContext.getOrNull() == null) {
            startKoin {
                androidContext(this@CallVaultApp)
                modules(appModule)
            }
        }

        if (!WorkManager.isInitialized()) {
            runCatching {
                WorkManager.initialize(this, workManagerConfiguration)
            }
        }

        runCatching {
            WatchdogWorker.schedule(this)
        }

        if (healthChecker.hasCriticalRuntimePermissions()) {
            runCatching {
                CallRecordingService.startMonitoring(this)
            }
        }
    }
}
