package com.example.upload

import java.util.Locale

enum class UploadPipeline(val label: String) {
    TELEGRAM_TDLIB("Telegram TDLib Pipeline"),
    BLACK_MULTIPART("BLACK Multipart Pipeline")
}

enum class UploadState(val label: String) {
    QUEUED("Queued"),
    UPLOADING("Uploading"),
    PAUSED("Paused"),
    FAILED("Failed"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled")
}

data class UploadTaskUi(
    val id: String,
    val pipeline: UploadPipeline,
    val targetChatId: String,
    val fileUri: String,
    val fileName: String,
    val mimeType: String,
    val totalBytes: Long,
    val uploadedBytes: Long,
    val speedBytesPerSec: Double,
    val etaSeconds: Long,
    val state: UploadState,
    val attemptCount: Int,
    val isDryRun: Boolean,
    val errorMessage: String?
) {
    val progressFraction: Float
        get() = if (totalBytes <= 0L) 0f else (uploadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)

    val progressPercent: Int
        get() = (progressFraction * 100f).toInt().coerceIn(0, 100)

    fun formattedSpeed(): String {
        if (speedBytesPerSec <= 0.0) return "0 KB/s"
        val kb = speedBytesPerSec / 1024.0
        return if (kb >= 1024.0) {
            String.format(Locale.US, "%.2f MB/s", kb / 1024.0)
        } else {
            String.format(Locale.US, "%.1f KB/s", kb)
        }
    }

    fun formattedEta(): String {
        if (state == UploadState.COMPLETED) return "Done"
        if (state == UploadState.PAUSED) return "Paused"
        if (etaSeconds <= 0L) return "--"
        val mins = etaSeconds / 60
        val secs = etaSeconds % 60
        return if (mins > 0) "${mins}m ${secs}s" else "${secs}s"
    }

    fun formattedBytes(): String {
        fun fmt(b: Long): String {
            val mb = b / (1024.0 * 1024.0)
            return if (mb >= 1.0) String.format(Locale.US, "%.2f MB", mb)
            else String.format(Locale.US, "%.1f KB", b / 1024.0)
        }
        return "${fmt(uploadedBytes)} / ${fmt(totalBytes)}"
    }
}
