package com.example.core.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Telegram system cache namespace (`tg_*` prefix).
 * Strictly isolated per `account_id` and mirrored read-only from live TDLib MTProto state.
 * Deleting an account row cascades across `tg_users`, `tg_chats`, and `tg_messages` without
 * affecting any BLACK Messenger custom (`bm_*`) tables.
 */
@Entity(
    tableName = "tg_accounts",
    indices = [
        Index(value = ["tg_user_id"]),
        Index(value = ["is_active"])
    ]
)
data class TgAccountCacheEntity(
    @PrimaryKey
    @ColumnInfo(name = "account_id")
    val accountId: String,
    @ColumnInfo(name = "tg_user_id")
    val tgUserId: Long?,
    @ColumnInfo(name = "display_name")
    val displayName: String,
    @ColumnInfo(name = "phone_masked")
    val phoneMasked: String,
    @ColumnInfo(name = "username")
    val username: String?,
    @ColumnInfo(name = "profile_photo_path")
    val profilePhotoPath: String?,
    @ColumnInfo(name = "unread_total")
    val unreadTotal: Int = 0,
    @ColumnInfo(name = "is_active")
    val isActive: Boolean = false,
    @ColumnInfo(name = "last_synced_epoch_ms")
    val lastSyncedEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "tg_users",
    primaryKeys = ["account_id", "user_id"],
    foreignKeys = [
        ForeignKey(
            entity = TgAccountCacheEntity::class,
            parentColumns = ["account_id"],
            childColumns = ["account_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["account_id"]),
        Index(value = ["account_id", "username"]),
        Index(value = ["account_id", "is_contact"])
    ]
)
data class TgUserCacheEntity(
    @ColumnInfo(name = "account_id")
    val accountId: String,
    @ColumnInfo(name = "user_id")
    val userId: Long,
    @ColumnInfo(name = "first_name")
    val firstName: String,
    @ColumnInfo(name = "last_name")
    val lastName: String,
    @ColumnInfo(name = "display_name")
    val displayName: String,
    @ColumnInfo(name = "username")
    val username: String?,
    @ColumnInfo(name = "phone_number")
    val phoneNumber: String,
    @ColumnInfo(name = "status_label")
    val statusLabel: String,
    @ColumnInfo(name = "profile_photo_path")
    val profilePhotoPath: String?,
    @ColumnInfo(name = "is_contact")
    val isContact: Boolean = false,
    @ColumnInfo(name = "is_mutual_contact")
    val isMutualContact: Boolean = false,
    @ColumnInfo(name = "is_bot")
    val isBot: Boolean = false,
    @ColumnInfo(name = "is_blocked")
    val isBlocked: Boolean = false,
    @ColumnInfo(name = "updated_epoch_ms")
    val updatedEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "tg_chats",
    primaryKeys = ["account_id", "chat_id"],
    foreignKeys = [
        ForeignKey(
            entity = TgAccountCacheEntity::class,
            parentColumns = ["account_id"],
            childColumns = ["account_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["account_id", "is_archived", "is_pinned", "order_rank"])
    ]
)
data class TgChatCacheEntity(
    @ColumnInfo(name = "account_id")
    val accountId: String,
    @ColumnInfo(name = "chat_id")
    val chatId: Long,
    @ColumnInfo(name = "chat_type")
    val chatType: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "subtitle")
    val subtitle: String,
    @ColumnInfo(name = "last_message_id")
    val lastMessageId: Long?,
    @ColumnInfo(name = "last_message_preview")
    val lastMessagePreview: String,
    @ColumnInfo(name = "last_message_date_sec")
    val lastMessageDateSec: Int,
    @ColumnInfo(name = "unread_count")
    val unreadCount: Int = 0,
    @ColumnInfo(name = "last_read_inbox_message_id")
    val lastReadInboxMessageId: Long = 0L,
    @ColumnInfo(name = "last_read_outbox_message_id")
    val lastReadOutboxMessageId: Long = 0L,
    @ColumnInfo(name = "is_pinned")
    val isPinned: Boolean = false,
    @ColumnInfo(name = "is_archived")
    val isArchived: Boolean = false,
    @ColumnInfo(name = "is_muted")
    val isMuted: Boolean = false,
    @ColumnInfo(name = "is_secret")
    val isSecret: Boolean = false,
    @ColumnInfo(name = "is_bot")
    val isBot: Boolean = false,
    @ColumnInfo(name = "is_channel")
    val isChannel: Boolean = false,
    @ColumnInfo(name = "can_post_messages")
    val canPostMessages: Boolean = true,
    @ColumnInfo(name = "private_peer_user_id")
    val privatePeerUserId: Long? = null,
    @ColumnInfo(name = "order_rank")
    val orderRank: Long = 0L,
    @ColumnInfo(name = "updated_epoch_ms")
    val updatedEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "tg_messages",
    primaryKeys = ["account_id", "chat_id", "message_id"],
    foreignKeys = [
        ForeignKey(
            entity = TgChatCacheEntity::class,
            parentColumns = ["account_id", "chat_id"],
            childColumns = ["account_id", "chat_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["account_id", "chat_id", "date_sec"]),
        Index(value = ["account_id", "sender_user_id"])
    ]
)
data class TgMessageCacheEntity(
    @ColumnInfo(name = "account_id")
    val accountId: String,
    @ColumnInfo(name = "chat_id")
    val chatId: Long,
    @ColumnInfo(name = "message_id")
    val messageId: Long,
    @ColumnInfo(name = "sender_user_id")
    val senderUserId: Long?,
    @ColumnInfo(name = "sender_name")
    val senderName: String,
    @ColumnInfo(name = "is_outgoing")
    val isOutgoing: Boolean,
    @ColumnInfo(name = "text_body")
    val textBody: String,
    @ColumnInfo(name = "date_sec")
    val dateSec: Int,
    @ColumnInfo(name = "edit_date_sec")
    val editDateSec: Int = 0,
    @ColumnInfo(name = "is_pinned")
    val isPinned: Boolean = false,
    @ColumnInfo(name = "send_state")
    val sendState: String,
    @ColumnInfo(name = "send_error")
    val sendError: String? = null,
    @ColumnInfo(name = "reply_to_message_id")
    val replyToMessageId: Long? = null,
    @ColumnInfo(name = "reply_to_sender")
    val replyToSender: String? = null,
    @ColumnInfo(name = "reply_to_snippet")
    val replyToSnippet: String? = null,
    @ColumnInfo(name = "forward_from_label")
    val forwardFromLabel: String? = null,
    @ColumnInfo(name = "media_kind")
    val mediaKind: String? = null,
    @ColumnInfo(name = "td_file_id")
    val tdFileId: Int? = null,
    @ColumnInfo(name = "media_file_name")
    val mediaFileName: String? = null,
    @ColumnInfo(name = "media_mime_type")
    val mediaMimeType: String? = null,
    @ColumnInfo(name = "media_size_bytes")
    val mediaSizeBytes: Long? = null,
    @ColumnInfo(name = "local_file_path")
    val localFilePath: String? = null,
    @ColumnInfo(name = "reactions_json")
    val reactionsJson: String = "[]"
)
