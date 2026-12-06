package com.example.core.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * BLACK Messenger custom local namespace (`bm_*` prefix).
 * Completely isolated from Telegram MTProto (`tg_*`) lifecycle: logging out or removing a
 * Telegram account never deletes user-created BLACK custom chats, notes, folders, or UI rules.
 */
@Entity(
    tableName = "bm_custom_chats",
    indices = [
        Index(value = ["is_archived", "is_pinned", "updated_epoch_ms"]),
        Index(value = ["linked_tg_account_id", "linked_tg_chat_id"])
    ]
)
data class BmCustomChatEntity(
    @PrimaryKey
    @ColumnInfo(name = "custom_chat_id")
    val customChatId: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "chat_kind")
    val chatKind: String,
    @ColumnInfo(name = "accent_token")
    val accentToken: String = "cyan",
    /** Soft reference only (no FK) so Telegram account removal never deletes BLACK custom data. */
    @ColumnInfo(name = "linked_tg_account_id")
    val linkedTgAccountId: String? = null,
    @ColumnInfo(name = "linked_tg_chat_id")
    val linkedTgChatId: Long? = null,
    @ColumnInfo(name = "last_message_preview")
    val lastMessagePreview: String = "",
    @ColumnInfo(name = "is_pinned")
    val isPinned: Boolean = false,
    @ColumnInfo(name = "is_archived")
    val isArchived: Boolean = false,
    @ColumnInfo(name = "is_encrypted_local")
    val isEncryptedLocal: Boolean = true,
    @ColumnInfo(name = "created_epoch_ms")
    val createdEpochMs: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_epoch_ms")
    val updatedEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "bm_custom_messages",
    foreignKeys = [
        ForeignKey(
            entity = BmCustomChatEntity::class,
            parentColumns = ["custom_chat_id"],
            childColumns = ["custom_chat_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["custom_chat_id", "created_epoch_ms"])
    ]
)
data class BmCustomMessageEntity(
    @PrimaryKey
    @ColumnInfo(name = "message_id")
    val messageId: String,
    @ColumnInfo(name = "custom_chat_id")
    val customChatId: String,
    @ColumnInfo(name = "sender_label")
    val senderLabel: String,
    @ColumnInfo(name = "body_payload")
    val bodyPayload: String,
    @ColumnInfo(name = "attachment_uri")
    val attachmentUri: String? = null,
    @ColumnInfo(name = "attachment_mime")
    val attachmentMime: String? = null,
    @ColumnInfo(name = "reply_to_message_id")
    val replyToMessageId: String? = null,
    @ColumnInfo(name = "is_starred")
    val isStarred: Boolean = false,
    @ColumnInfo(name = "is_encrypted")
    val isEncrypted: Boolean = true,
    @ColumnInfo(name = "created_epoch_ms")
    val createdEpochMs: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "edited_epoch_ms")
    val editedEpochMs: Long? = null
)

@Entity(
    tableName = "bm_chat_folders",
    indices = [
        Index(value = ["sort_order"])
    ]
)
data class BmChatFolderEntity(
    @PrimaryKey
    @ColumnInfo(name = "folder_id")
    val folderId: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "icon_key")
    val iconKey: String,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int = 0,
    /** Nullable account filter; null shows items across all accounts + custom chats. */
    @ColumnInfo(name = "account_scope_id")
    val accountScopeId: String? = null,
    @ColumnInfo(name = "created_epoch_ms")
    val createdEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "bm_folder_chat_refs",
    foreignKeys = [
        ForeignKey(
            entity = BmChatFolderEntity::class,
            parentColumns = ["folder_id"],
            childColumns = ["folder_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(
            value = ["folder_id", "origin_system", "tg_account_id", "target_chat_id"],
            unique = true
        )
    ]
)
data class BmFolderChatRefEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "ref_id")
    val refId: Long = 0L,
    @ColumnInfo(name = "folder_id")
    val folderId: String,
    /** Discriminator: "TELEGRAM" or "BLACK_LOCAL" enforcing explicit cross-system isolation. */
    @ColumnInfo(name = "origin_system")
    val originSystem: String,
    @ColumnInfo(name = "tg_account_id")
    val tgAccountId: String? = null,
    @ColumnInfo(name = "target_chat_id")
    val targetChatId: String,
    @ColumnInfo(name = "added_epoch_ms")
    val addedEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "bm_upload_tasks",
    indices = [
        Index(value = ["account_id", "state"]),
        Index(value = ["createdAtEpochMs"])
    ]
)
data class UploadTaskEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "account_id", defaultValue = "default")
    val accountId: String = "default",
    val pipeline: String,
    val targetChatId: String,
    val fileUri: String,
    val fileName: String,
    val mimeType: String,
    val totalBytes: Long,
    val uploadedBytes: Long,
    val chunkSizeBytes: Int,
    val speedBytesPerSec: Double,
    val etaSeconds: Long,
    val state: String,
    val attemptCount: Int,
    val isDryRun: Boolean,
    val errorMessage: String?,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)
