package com.example.core.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Dedicated offline-cache Room database for the BLACK SERVER PostgreSQL backend.
 * Kept separate from [BlackMessengerDatabase] (Telegram MTProto + local custom tools)
 * so migrations and session wipes stay isolated.
 */
@Database(
    entities = [
        BsUserEntity::class,
        BsUserProfileEntity::class,
        BsUserDeviceEntity::class,
        BsUserSessionEntity::class,
        BsBlockedUserEntity::class,
        BsConversationEntity::class,
        BsConversationMemberEntity::class,
        BsGroupEntity::class,
        BsGroupMemberEntity::class,
        BsChannelEntity::class,
        BsChannelMemberEntity::class,
        BsMessageEntity::class,
        BsMessageAttachmentEntity::class,
        BsMessageReactionEntity::class,
        BsMessageReceiptEntity::class,
        BsMediaFileEntity::class,
        BsMediaUploadChunkEntity::class,
        BsNotificationEntity::class,
        BsSyncOutboxEntity::class,
        BsSyncCursorEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class BlackBackendCacheDatabase : RoomDatabase() {
    abstract fun backendCacheDao(): BlackBackendCacheDao
}
