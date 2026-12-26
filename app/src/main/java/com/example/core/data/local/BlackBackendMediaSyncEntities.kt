package com.example.core.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Media metadata, chunked uploads, notifications, and offline sync queue Room entities
 * complementing [BlackBackendCacheEntities.kt] for the BLACK SERVER PostgreSQL schema.
 */

@Entity(
    tableName = "bs_media_files",
    indices = [
        Index(value = ["owner_id"]),
        Index(value = ["conversation_id"]),
        Index(value = ["storage_key"], unique = true),
        Index(value = ["upload_status"])
    ]
)
data class BsMediaFileEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "owner_id")
    val ownerId: String,
    @ColumnInfo(name = "conversation_id")
    val conversationId: String? = null,
    @ColumnInfo(name = "storage_provider")
    val storageProvider: String, // local | s3 | r2
    @ColumnInfo(name = "storage_key")
    val storageKey: String,
    @ColumnInfo(name = "original_name")
    val originalName: String,
    @ColumnInfo(name = "mime_type")
    val mimeType: String,
    @ColumnInfo(name = "size_bytes")
    val sizeBytes: Long,
    @ColumnInfo(name = "checksum_sha256")
    val checksumSha256: String? = null,
    @ColumnInfo(name = "media_kind")
    val mediaKind: String, // image | video | audio | file
    @ColumnInfo(name = "metadata_json")
    val metadataJson: String = "{}",
    @ColumnInfo(name = "upload_status")
    val uploadStatus: String = "pending", // pending | uploading | completed | deleted
    @ColumnInfo(name = "local_file_path")
    val localFilePath: String? = null,
    @ColumnInfo(name = "deleted_at_ms")
    val deletedAtMs: Long? = null,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long
)

@Entity(
    tableName = "bs_media_upload_chunks",
    foreignKeys = [
        ForeignKey(
            entity = BsMediaFileEntity::class,
            parentColumns = ["id"],
            childColumns = ["media_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["media_id"]),
        Index(value = ["media_id", "chunk_index"], unique = true)
    ]
)
data class BsMediaUploadChunkEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "media_id")
    val mediaId: String,
    @ColumnInfo(name = "chunk_index")
    val chunkIndex: Int,
    @ColumnInfo(name = "byte_offset")
    val byteOffset: Long,
    @ColumnInfo(name = "byte_length")
    val byteLength: Long,
    @ColumnInfo(name = "checksum_sha256")
    val checksumSha256: String? = null,
    @ColumnInfo(name = "is_uploaded")
    val isUploaded: Boolean = false,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long
)

@Entity(
    tableName = "bs_notifications",
    indices = [
        Index(value = ["user_id", "created_at_ms"]),
        Index(value = ["conversation_id"]),
        Index(value = ["delivery_status"])
    ]
)
data class BsNotificationEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "user_id")
    val userId: String,
    @ColumnInfo(name = "conversation_id")
    val conversationId: String? = null,
    @ColumnInfo(name = "message_id")
    val messageId: String? = null,
    @ColumnInfo(name = "notification_type")
    val notificationType: String, // message | group | channel | call | system
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "body")
    val body: String,
    @ColumnInfo(name = "payload_json")
    val payloadJson: String = "{}",
    @ColumnInfo(name = "delivery_status")
    val deliveryStatus: String = "pending", // pending | sent | failed | read
    @ColumnInfo(name = "read_at_ms")
    val readAtMs: Long? = null,
    @ColumnInfo(name = "sent_at_ms")
    val sentAtMs: Long? = null,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long
)

/**
 * Client-side offline mutation queue mirroring the server `outbox_events` contract
 * for reliable retry with exponential backoff when connectivity returns.
 */
@Entity(
    tableName = "bs_sync_outbox",
    indices = [
        Index(value = ["status", "next_retry_at_ms"]),
        Index(value = ["aggregate_type", "aggregate_id"])
    ]
)
data class BsSyncOutboxEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "aggregate_type")
    val aggregateType: String,
    @ColumnInfo(name = "aggregate_id")
    val aggregateId: String,
    @ColumnInfo(name = "event_type")
    val eventType: String,
    @ColumnInfo(name = "payload_json")
    val payloadJson: String,
    @ColumnInfo(name = "status")
    val status: String = "pending", // pending | processing | dispatched | failed
    @ColumnInfo(name = "retry_count")
    val retryCount: Int = 0,
    @ColumnInfo(name = "next_retry_at_ms")
    val nextRetryAtMs: Long,
    @ColumnInfo(name = "last_error")
    val lastError: String? = null,
    @ColumnInfo(name = "dispatched_at_ms")
    val dispatchedAtMs: Long? = null,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long
)

@Entity(tableName = "bs_sync_cursor")
data class BsSyncCursorEntity(
    @PrimaryKey
    @ColumnInfo(name = "scope_key")
    val scopeKey: String,
    @ColumnInfo(name = "last_synced_at_ms")
    val lastSyncedAtMs: Long,
    @ColumnInfo(name = "cursor_token")
    val cursorToken: String? = null
)
