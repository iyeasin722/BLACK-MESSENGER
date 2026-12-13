package com.example.core.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bm_video_library",
    indices = [
        Index(value = ["source_type", "modified_epoch_ms"]),
        Index(value = ["folder_name"]),
        Index(value = ["is_offline_saved"])
    ]
)
data class BmVideoLibraryEntity(
    @PrimaryKey
    @ColumnInfo(name = "video_key")
    val videoKey: String,
    @ColumnInfo(name = "source_type")
    val sourceType: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "folder_name")
    val folderName: String,
    @ColumnInfo(name = "uri_or_path")
    val uriOrPath: String,
    @ColumnInfo(name = "mime_type")
    val mimeType: String = "video/mp4",
    @ColumnInfo(name = "duration_ms")
    val durationMs: Long = 0L,
    @ColumnInfo(name = "width")
    val width: Int = 0,
    @ColumnInfo(name = "height")
    val height: Int = 0,
    @ColumnInfo(name = "size_bytes")
    val sizeBytes: Long = 0L,
    @ColumnInfo(name = "thumbnail_path")
    val thumbnailPath: String? = null,
    @ColumnInfo(name = "telegram_chat_id")
    val telegramChatId: Long? = null,
    @ColumnInfo(name = "telegram_message_id")
    val telegramMessageId: Long? = null,
    @ColumnInfo(name = "telegram_file_id")
    val telegramFileId: Int? = null,
    @ColumnInfo(name = "telegram_channel_title")
    val telegramChannelTitle: String? = null,
    @ColumnInfo(name = "supports_streaming")
    val supportsStreaming: Boolean = false,
    @ColumnInfo(name = "is_protected_content")
    val isProtectedContent: Boolean = false,
    @ColumnInfo(name = "is_offline_saved")
    val isOfflineSaved: Boolean = false,
    @ColumnInfo(name = "added_epoch_ms")
    val addedEpochMs: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "modified_epoch_ms")
    val modifiedEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "bm_video_playback",
    indices = [
        Index(value = ["is_favorite"]),
        Index(value = ["last_played_epoch_ms"])
    ]
)
data class BmVideoPlaybackEntity(
    @PrimaryKey
    @ColumnInfo(name = "video_key")
    val videoKey: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "uri_or_path")
    val uriOrPath: String,
    @ColumnInfo(name = "last_position_ms")
    val lastPositionMs: Long = 0L,
    @ColumnInfo(name = "duration_ms")
    val durationMs: Long = 0L,
    @ColumnInfo(name = "playback_speed")
    val playbackSpeed: Float = 1.0f,
    @ColumnInfo(name = "subtitle_offset_ms")
    val subtitleOffsetMs: Long = 0L,
    @ColumnInfo(name = "external_subtitle_uri")
    val externalSubtitleUri: String? = null,
    @ColumnInfo(name = "external_subtitle_name")
    val externalSubtitleName: String? = null,
    @ColumnInfo(name = "resize_mode_name")
    val resizeModeName: String = "FIT",
    @ColumnInfo(name = "is_favorite")
    val isFavorite: Boolean = false,
    @ColumnInfo(name = "play_count")
    val playCount: Int = 0,
    @ColumnInfo(name = "last_played_epoch_ms")
    val lastPlayedEpochMs: Long = 0L
)

@Entity(tableName = "bm_video_folders")
data class BmVideoFolderEntity(
    @PrimaryKey
    @ColumnInfo(name = "tree_uri")
    val treeUri: String,
    @ColumnInfo(name = "display_name")
    val displayName: String,
    @ColumnInfo(name = "added_epoch_ms")
    val addedEpochMs: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "last_scanned_epoch_ms")
    val lastScannedEpochMs: Long = System.currentTimeMillis()
)
