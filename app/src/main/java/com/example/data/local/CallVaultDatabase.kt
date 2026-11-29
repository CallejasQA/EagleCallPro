package com.example.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [CallRecordingEntity::class, DiagnosticLogEntity::class],
    version = 1,
    exportSchema = false
)
abstract class CallVaultDatabase : RoomDatabase() {
    abstract fun callRecordingDao(): CallRecordingDao
    abstract fun diagnosticLogDao(): DiagnosticLogDao

    companion object {
        const val DATABASE_NAME = "call_vault.db"
    }
}
