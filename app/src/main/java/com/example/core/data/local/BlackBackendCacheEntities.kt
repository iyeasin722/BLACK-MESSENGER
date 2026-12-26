package com.example.core.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Local Room offline-cache entities mirroring the BLACK SERVER PostgreSQL schema (`bs_*` prefix).
 *
 * Isolation & Security:
 * - Strictly namespaced with `bs_*` so it never collides with Telegram MTProto (`tg_*`) or
 *   device-local custom (`bm_*`) tables.
 * - Server-only secret tables/columns (`password_hash`, `refresh_tokens.token_hash`,
 *   `otp_verifications`, `reported_users`) are intentionally excluded from plain SQLite caching;
 *   auth tokens belong in Android Keystore-encrypted storage.
 */

@Entity(
    tableName = "bs_users",
    indices = [
        Index(value = ["username"], unique = true),
        Index(value = ["phone_number"]),
        Index(value = ["email"]),
        Index(value = ["account_status"])
    ]
)
data class BsUserEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "phone_number")
    val phoneNumber: String? = null,
    @ColumnInfo(name = "email")
    val email: String? = null,
    @ColumnInfo(name = "username")
    val username: String? = null,
    @ColumnInfo(name = "is_phone_verified")
    val isPhoneVerified: Boolean = false,
    @ColumnInfo(name = "is_email_verified")
    val isEmailVerified: Boolean = false,
    @ColumnInfo(name = "account_status")
    val accountStatus: String = "active",
    @ColumnInfo(name = "role")
    val role: String = "user",
    @ColumnInfo(name = "is_premium")
    val isPremium: Boolean = false,
    @ColumnInfo(name = "last_seen_at_ms")
    val lastSeenAtMs: Long? = null,
    @ColumnInfo(name = "deleted_at_ms")
    val deletedAtMs: Long? = null,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long
)

@Entity(
    tableName = "bs_user_profiles",
    foreignKeys = [
        ForeignKey(
            entity = BsUserEntity::class,
            parentColumns = ["id"],
            childColumns = ["user_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["display_name"])
    ]
)
data class BsUserProfileEntity(
    @PrimaryKey
    @ColumnInfo(name = "user_id")
    val userId: String,
    @ColumnInfo(name = "display_name")
    val displayName: String,
    @ColumnInfo(name = "bio")
    val bio: String = "",
    @ColumnInfo(name = "avatar_media_id")
    val avatarMediaId: String? = null,
    @ColumnInfo(name = "avatar_url")
    val avatarUrl: String? = null,
    @ColumnInfo(name = "privacy_last_seen")
    val privacyLastSeen: String = "everyone",
    @ColumnInfo(name = "privacy_profile_photo")
    val privacyProfilePhoto: String = "everyone",
    @ColumnInfo(name = "privacy_calls")
    val privacyCalls: String = "everyone",
    @ColumnInfo(name = "preferred_theme")
    val preferredTheme: String = "black_cyan",
    @ColumnInfo(name = "language_code")
    val languageCode: String = "en",
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long
)

@Entity(
    tableName = "bs_user_devices",
    foreignKeys = [
        ForeignKey(
            entity = BsUserEntity::class,
            parentColumns = ["id"],
            childColumns = ["user_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["user_id"]),
        Index(value = ["user_id", "device_uid"], unique = true)
    ]
)
data class BsUserDeviceEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "user_id")
    val userId: String,
    @ColumnInfo(name = "device_uid")
    val deviceUid: String,
    @ColumnInfo(name = "device_name")
    val deviceName: String,
    @ColumnInfo(name = "platform")
    val platform: String = "android",
    @ColumnInfo(name = "app_version")
    val appVersion: String = "1.0.0",
    @ColumnInfo(name = "push_provider")
    val pushProvider: String = "fcm",
    @ColumnInfo(name = "notify_messages")
    val notifyMessages: Boolean = true,
    @ColumnInfo(name = "notify_groups")
    val notifyGroups: Boolean = true,
    @ColumnInfo(name = "notify_channels")
    val notifyChannels: Boolean = true,
    @ColumnInfo(name = "notify_calls")
    val notifyCalls: Boolean = true,
    @ColumnInfo(name = "last_active_at_ms")
    val lastActiveAtMs: Long,
    @ColumnInfo(name = "revoked_at_ms")
    val revokedAtMs: Long? = null,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long
)

@Entity(
    tableName = "bs_user_sessions",
    foreignKeys = [
        ForeignKey(
            entity = BsUserEntity::class,
            parentColumns = ["id"],
            childColumns = ["user_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = BsUserDeviceEntity::class,
            parentColumns = ["id"],
            childColumns = ["device_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["user_id"]),
        Index(value = ["device_id"])
    ]
)
data class BsUserSessionEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "user_id")
    val userId: String,
    @ColumnInfo(name = "device_id")
    val deviceId: String,
    @ColumnInfo(name = "last_activity_at_ms")
    val lastActivityAtMs: Long,
    @ColumnInfo(name = "expires_at_ms")
    val expiresAtMs: Long,
    @ColumnInfo(name = "revoked_at_ms")
    val revokedAtMs: Long? = null,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long
)

@Entity(
    tableName = "bs_blocked_users",
    indices = [
        Index(value = ["blocker_id"]),
        Index(value = ["blocked_id"]),
        Index(value = ["blocker_id", "blocked_id"], unique = true)
    ]
)
data class BsBlockedUserEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "blocker_id")
    val blockerId: String,
    @ColumnInfo(name = "blocked_id")
    val blockedId: String,
    @ColumnInfo(name = "reason")
    val reason: String? = null,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long
)

@Entity(
    tableName = "bs_conversations",
    indices = [
        Index(value = ["type"]),
        Index(value = ["direct_key"], unique = true),
        Index(value = ["last_message_at_ms"])
    ]
)
data class BsConversationEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "type")
    val type: String, // private | group | channel | saved
    @ColumnInfo(name = "direct_key")
    val directKey: String? = null,
    @ColumnInfo(name = "title")
    val title: String? = null,
    @ColumnInfo(name = "created_by")
    val createdBy: String,
    /** Soft reference so offline sync batches can arrive in any order. */
    @ColumnInfo(name = "last_message_id")
    val lastMessageId: String? = null,
    @ColumnInfo(name = "last_message_at_ms")
    val lastMessageAtMs: Long? = null,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long
)

@Entity(
    tableName = "bs_conversation_members",
    foreignKeys = [
        ForeignKey(
            entity = BsConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversation_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["conversation_id"]),
        Index(value = ["user_id"]),
        Index(value = ["conversation_id", "user_id"], unique = true)
    ]
)
data class BsConversationMemberEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "conversation_id")
    val conversationId: String,
    @ColumnInfo(name = "user_id")
    val userId: String,
    @ColumnInfo(name = "role")
    val role: String = "member", // owner | admin | member | subscriber
    @ColumnInfo(name = "is_muted")
    val isMuted: Boolean = false,
    @ColumnInfo(name = "muted_until_ms")
    val mutedUntilMs: Long? = null,
    @ColumnInfo(name = "last_read_message_id")
    val lastReadMessageId: String? = null,
    @ColumnInfo(name = "last_read_at_ms")
    val lastReadAtMs: Long? = null,
    @ColumnInfo(name = "unread_count")
    val unreadCount: Int = 0,
    @ColumnInfo(name = "joined_at_ms")
    val joinedAtMs: Long,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long
)

@Entity(
    tableName = "bs_groups",
    foreignKeys = [
        ForeignKey(
            entity = BsConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversation_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["conversation_id"], unique = true),
        Index(value = ["owner_id"]),
        Index(value = ["invite_slug"], unique = true)
    ]
)
data class BsGroupEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "conversation_id")
    val conversationId: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "description")
    val description: String = "",
    @ColumnInfo(name = "avatar_media_id")
    val avatarMediaId: String? = null,
    @ColumnInfo(name = "owner_id")
    val ownerId: String,
    @ColumnInfo(name = "is_public")
    val isPublic: Boolean = false,
    @ColumnInfo(name = "invite_slug")
    val inviteSlug: String? = null,
    @ColumnInfo(name = "max_members")
    val maxMembers: Int = 5000,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long
)

@Entity(
    tableName = "bs_group_members",
    foreignKeys = [
        ForeignKey(
            entity = BsGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["group_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["group_id"]),
        Index(value = ["user_id"]),
        Index(value = ["group_id", "user_id"], unique = true)
    ]
)
data class BsGroupMemberEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "group_id")
    val groupId: String,
    @ColumnInfo(name = "user_id")
    val userId: String,
    @ColumnInfo(name = "role")
    val role: String = "member", // owner | admin | member
    @ColumnInfo(name = "can_send_messages")
    val canSendMessages: Boolean = true,
    @ColumnInfo(name = "joined_at_ms")
    val joinedAtMs: Long,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long
)

@Entity(
    tableName = "bs_channels",
    foreignKeys = [
        ForeignKey(
            entity = BsConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversation_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["conversation_id"], unique = true),
        Index(value = ["owner_id"]),
        Index(value = ["username"], unique = true)
    ]
)
data class BsChannelEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "conversation_id")
    val conversationId: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "username")
    val username: String? = null,
    @ColumnInfo(name = "description")
    val description: String = "",
    @ColumnInfo(name = "avatar_media_id")
    val avatarMediaId: String? = null,
    @ColumnInfo(name = "owner_id")
    val ownerId: String,
    @ColumnInfo(name = "is_public")
    val isPublic: Boolean = true,
    @ColumnInfo(name = "subscriber_count")
    val subscriberCount: Int = 1,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long
)

@Entity(
    tableName = "bs_channel_members",
    foreignKeys = [
        ForeignKey(
            entity = BsChannelEntity::class,
            parentColumns = ["id"],
            childColumns = ["channel_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["channel_id"]),
        Index(value = ["user_id"]),
        Index(value = ["channel_id", "user_id"], unique = true)
    ]
)
data class BsChannelMemberEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "channel_id")
    val channelId: String,
    @ColumnInfo(name = "user_id")
    val userId: String,
    @ColumnInfo(name = "role")
    val role: String = "subscriber", // owner | admin | subscriber
    @ColumnInfo(name = "is_muted")
    val isMuted: Boolean = false,
    @ColumnInfo(name = "subscribed_at_ms")
    val subscribedAtMs: Long,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long
)

@Entity(
    tableName = "bs_messages",
    foreignKeys = [
        ForeignKey(
            entity = BsConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversation_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["conversation_id", "created_at_ms"]),
        Index(value = ["sender_id"]),
        Index(value = ["reply_to_message_id"]),
        Index(value = ["conversation_id", "sender_id", "client_message_id"], unique = true)
    ]
)
data class BsMessageEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "conversation_id")
    val conversationId: String,
    @ColumnInfo(name = "sender_id")
    val senderId: String,
    @ColumnInfo(name = "client_message_id")
    val clientMessageId: String,
    @ColumnInfo(name = "message_type")
    val messageType: String = "text", // text | image | video | audio | file | system
    @ColumnInfo(name = "body")
    val body: String = "",
    @ColumnInfo(name = "reply_to_message_id")
    val replyToMessageId: String? = null,
    @ColumnInfo(name = "forwarded_from_message_id")
    val forwardedFromMessageId: String? = null,
    @ColumnInfo(name = "metadata_json")
    val metadataJson: String = "{}",
    /** Client-only sync state: synced | pending | failed */
    @ColumnInfo(name = "local_sync_state")
    val localSyncState: String = "synced",
    @ColumnInfo(name = "edited_at_ms")
    val editedAtMs: Long? = null,
    @ColumnInfo(name = "deleted_at_ms")
    val deletedAtMs: Long? = null,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long
)

@Entity(
    tableName = "bs_message_attachments",
    foreignKeys = [
        ForeignKey(
            entity = BsMessageEntity::class,
            parentColumns = ["id"],
            childColumns = ["message_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["message_id"]),
        Index(value = ["media_id"])
    ]
)
data class BsMessageAttachmentEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "message_id")
    val messageId: String,
    @ColumnInfo(name = "media_id")
    val mediaId: String,
    @ColumnInfo(name = "attachment_type")
    val attachmentType: String, // image | video | audio | file
    @ColumnInfo(name = "file_name")
    val fileName: String,
    @ColumnInfo(name = "mime_type")
    val mimeType: String,
    @ColumnInfo(name = "size_bytes")
    val sizeBytes: Long,
    @ColumnInfo(name = "width")
    val width: Int? = null,
    @ColumnInfo(name = "height")
    val height: Int? = null,
    @ColumnInfo(name = "duration_ms")
    val durationMs: Int? = null,
    /** Local cached file path once downloaded on device. */
    @ColumnInfo(name = "local_cache_path")
    val localCachePath: String? = null,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long
)

@Entity(
    tableName = "bs_message_reactions",
    foreignKeys = [
        ForeignKey(
            entity = BsMessageEntity::class,
            parentColumns = ["id"],
            childColumns = ["message_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["message_id"]),
        Index(value = ["message_id", "user_id", "emoji"], unique = true)
    ]
)
data class BsMessageReactionEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "message_id")
    val messageId: String,
    @ColumnInfo(name = "user_id")
    val userId: String,
    @ColumnInfo(name = "emoji")
    val emoji: String,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long
)

@Entity(
    tableName = "bs_message_receipts",
    foreignKeys = [
        ForeignKey(
            entity = BsMessageEntity::class,
            parentColumns = ["id"],
            childColumns = ["message_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["message_id"]),
        Index(value = ["user_id"]),
        Index(value = ["message_id", "user_id"], unique = true)
    ]
)
data class BsMessageReceiptEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "message_id")
    val messageId: String,
    @ColumnInfo(name = "user_id")
    val userId: String,
    @ColumnInfo(name = "delivered_at_ms")
    val deliveredAtMs: Long? = null,
    @ColumnInfo(name = "read_at_ms")
    val readAtMs: Long? = null,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long
)
