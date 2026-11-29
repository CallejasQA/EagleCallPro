package com.example.util

import android.content.Context
import android.os.Environment
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FileNamingHelper {

    fun getRecordingsDirectory(context: Context): File {
        val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir
        val recordingsDir = File(baseDir, "Recordings/CallLogs")
        if (!recordingsDir.exists()) {
            recordingsDir.mkdirs()
        }
        return recordingsDir
    }

    fun sanitizePhoneNumber(rawNumber: String?): String {
        val trimmed = rawNumber?.trim().orEmpty()
        if (trimmed.isBlank() ||
            trimmed.equals("unknown", ignoreCase = true) ||
            trimmed.equals("private", ignoreCase = true) ||
            trimmed == "-1" ||
            trimmed == "-2" ||
            trimmed == "-3"
        ) {
            return "UNKNOWN"
        }
        val cleaned = trimmed.replace(Regex("[^0-9+]"), "")
        return cleaned.ifBlank { "UNKNOWN" }
    }

    fun createRecordingFile(context: Context, rawNumber: String?, timestampMillis: Long): File {
        val numberTag = sanitizePhoneNumber(rawNumber)
        val fileDateFormat = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US)
        val dateSegment = fileDateFormat.format(Date(timestampMillis))
        val fileName = "INCOMING_${numberTag}_${dateSegment}.mp3"
        return File(getRecordingsDirectory(context), fileName)
    }

    fun formatIso8601(timestampMillis: Long): String {
        val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
        return isoFormat.format(Date(timestampMillis))
    }
}
