package com.example.videoplayer

import java.util.Locale

enum class VideoSourceType {
    LOCAL_PICKED,
    SAF_FOLDER,
    APP_OFFLINE,
    TELEGRAM_CHANNEL,
    TDLIB_CACHE
}

enum class VideoResizeOption(val label: String) {
    FIT("Fit"),
    ZOOM("Zoom / Crop"),
    FILL("Stretch"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3")
}

enum class VideoSortOrder(val label: String) {
    NEWEST("Newest"),
    NAME_ASC("Name A-Z"),
    SIZE_DESC("Largest"),
    DURATION_DESC("Longest")
}

enum class VideoLibraryTab(val label: String) {
    LIBRARY("Library"),
    FOLDERS("Folders"),
    RECENT("Recent"),
    FAVORITES("Favorites"),
    HISTORY("History"),
    OFFLINE("Offline"),
    CHANNELS("Telegram")
}

data class VideoTrackUi(
    val id: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String?,
    val mimeType: String?,
    val isSelected: Boolean
)

data class VideoDownloadProgress(
    val fileId: Int,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val isDownloading: Boolean,
    val isCompleted: Boolean,
    val localPath: String?,
    val supportsStreaming: Boolean,
    val error: String? = null
) {
    val fraction: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

data class BlackVideoItem(
    val videoKey: String,
    val sourceType: VideoSourceType,
    val title: String,
    val folderName: String,
    val uriOrPath: String,
    val mimeType: String = "video/mp4",
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val sizeBytes: Long = 0L,
    val thumbnailPath: String? = null,
    val telegramChatId: Long? = null,
    val telegramMessageId: Long? = null,
    val telegramFileId: Int? = null,
    val telegramChannelTitle: String? = null,
    val supportsStreaming: Boolean = false,
    val isProtectedContent: Boolean = false,
    val isOfflineSaved: Boolean = false,
    val lastPositionMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val subtitleOffsetMs: Long = 0L,
    val externalSubtitleUri: String? = null,
    val externalSubtitleName: String? = null,
    val resizeMode: VideoResizeOption = VideoResizeOption.FIT,
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedEpochMs: Long = 0L,
    val modifiedEpochMs: Long = 0L
) {
    val resolutionLabel: String
        get() = if (width > 0 && height > 0) "${width}x${height}" else "Unknown"

    val formatLabel: String
        get() {
            val mime = mimeType.substringAfter('/', mimeType).uppercase(Locale.US)
            return if (mime.isBlank() || mime == "*") "VIDEO" else mime
        }
}

data class VideoPlaybackSnapshot(
    val activeVideo: BlackVideoItem? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val hasEnded: Boolean = false,
    val positionMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val bufferedPercentage: Int = 0,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val resizeMode: VideoResizeOption = VideoResizeOption.FIT,
    val subtitleOffsetMs: Long = 0L,
    val externalSubtitleName: String? = null,
    val externalSubtitleCueCount: Int = 0,
    val activeSubtitleTexts: List<String> = emptyList(),
    val audioTracks: List<VideoTrackUi> = emptyList(),
    val subtitleTracks: List<VideoTrackUi> = emptyList(),
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val videoCodecLabel: String = "",
    val audioCodecLabel: String = "",
    val bitrateBps: Int = 0,
    val isBackgroundAudioMode: Boolean = false,
    val errorMessage: String? = null,
    val downloadProgress: VideoDownloadProgress? = null
)

object VideoPlayerMath {
    val supportedSpeeds: List<Float> = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)

    fun computeSeekTarget(currentMs: Long, deltaMs: Long, durationMs: Long): Long {
        val raw = currentMs + deltaMs
        return if (durationMs > 0L) raw.coerceIn(0L, durationMs) else raw.coerceAtLeast(0L)
    }

    fun clampSpeed(speed: Float): Float = speed.coerceIn(0.25f, 2.0f)

    fun clampBrightness(value: Float): Float = value.coerceIn(0.05f, 1.0f)

    fun clampVolumeFraction(value: Float): Float = value.coerceIn(0f, 1f)

    fun clampZoomScale(scale: Float): Float = scale.coerceIn(1.0f, 3.0f)

    fun clampPipAspectRatio(width: Int, height: Int): Pair<Int, Int> {
        if (width <= 0 || height <= 0) return 16 to 9
        val ratio = width.toFloat() / height.toFloat()
        return when {
            ratio > 2.39f -> 239 to 100
            ratio < (1f / 2.39f) -> 100 to 239
            else -> width to height
        }
    }

    fun formatDuration(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }
}
