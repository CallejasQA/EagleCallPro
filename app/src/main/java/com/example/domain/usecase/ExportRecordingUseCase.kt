package com.example.domain.usecase

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.domain.model.CallRecording
import java.io.File

class ExportRecordingUseCase(private val context: Context) {
    operator fun invoke(recording: CallRecording): Intent? {
        val file = File(recording.filePath)
        if (!file.exists() || file.length() == 0L) return null
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "audio/mpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
