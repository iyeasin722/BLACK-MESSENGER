package com.example.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BlackBackendCacheDao {
    // --- Users & Profiles ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUsers(users: List<BsUserEntity>)

    @Query("SELECT * FROM bs_users WHERE id = :userId LIMIT 1")
    fun observeUser(userId: String): Flow<BsUserEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfiles(profiles: List<BsUserProfileEntity>)

    @Query("SELECT * FROM bs_user_profiles WHERE user_id = :userId LIMIT 1")
    fun observeProfile(userId: String): Flow<BsUserProfileEntity?>

    // --- Devices, Sessions & Safety ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDevices(devices: List<BsUserDeviceEntity>)

    @Query("SELECT * FROM bs_user_devices WHERE user_id = :userId AND revoked_at_ms IS NULL ORDER BY last_active_at_ms DESC")
    fun observeActiveDevices(userId: String): Flow<List<BsUserDeviceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSessions(sessions: List<BsUserSessionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBlockedUsers(blocked: List<BsBlockedUserEntity>)

    @Query("SELECT * FROM bs_blocked_users WHERE blocker_id = :blockerId")
    fun observeBlockedUsers(blockerId: String): Flow<List<BsBlockedUserEntity>>

    // --- Conversations, Groups & Channels ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversations(conversations: List<BsConversationEntity>)

    @Query("SELECT * FROM bs_conversations ORDER BY COALESCE(last_message_at_ms, created_at_ms) DESC")
    fun observeConversations(): Flow<List<BsConversationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversationMembers(members: List<BsConversationMemberEntity>)

    @Query("SELECT * FROM bs_conversation_members WHERE conversation_id = :conversationId")
    fun observeConversationMembers(conversationId: String): Flow<List<BsConversationMemberEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGroups(groups: List<BsGroupEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGroupMembers(members: List<BsGroupMemberEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChannels(channels: List<BsChannelEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChannelMembers(members: List<BsChannelMemberEntity>)

    // --- Messages, Attachments, Reactions & Receipts ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessages(messages: List<BsMessageEntity>)

    @Query(
        """
        SELECT * FROM bs_messages
        WHERE conversation_id = :conversationId AND deleted_at_ms IS NULL
        ORDER BY created_at_ms DESC
        LIMIT :limit
        """
    )
    fun observeMessages(conversationId: String, limit: Int = 100): Flow<List<BsMessageEntity>>

    @Query("SELECT * FROM bs_messages WHERE id = :messageId LIMIT 1")
    suspend fun getMessageById(messageId: String): BsMessageEntity?

    @Query("UPDATE bs_messages SET deleted_at_ms = :deletedAtMs, updated_at_ms = :deletedAtMs WHERE id = :messageId")
    suspend fun softDeleteMessage(messageId: String, deletedAtMs: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttachments(attachments: List<BsMessageAttachmentEntity>)

    @Query("SELECT * FROM bs_message_attachments WHERE message_id = :messageId")
    fun observeAttachments(messageId: String): Flow<List<BsMessageAttachmentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReactions(reactions: List<BsMessageReactionEntity>)

    @Query("SELECT * FROM bs_message_reactions WHERE message_id = :messageId")
    fun observeReactions(messageId: String): Flow<List<BsMessageReactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReceipts(receipts: List<BsMessageReceiptEntity>)

    @Query("SELECT * FROM bs_message_receipts WHERE message_id = :messageId")
    fun observeReceipts(messageId: String): Flow<List<BsMessageReceiptEntity>>

    // --- Media, Notifications & Sync Queue ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMediaFiles(files: List<BsMediaFileEntity>)

    @Query("SELECT * FROM bs_media_files WHERE id = :mediaId LIMIT 1")
    suspend fun getMediaFile(mediaId: String): BsMediaFileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUploadChunks(chunks: List<BsMediaUploadChunkEntity>)

    @Query("SELECT * FROM bs_media_upload_chunks WHERE media_id = :mediaId ORDER BY chunk_index ASC")
    suspend fun getUploadChunks(mediaId: String): List<BsMediaUploadChunkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotifications(notifications: List<BsNotificationEntity>)

    @Query("SELECT * FROM bs_notifications WHERE user_id = :userId ORDER BY created_at_ms DESC LIMIT :limit")
    fun observeNotifications(userId: String, limit: Int = 100): Flow<List<BsNotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueOutboxEvent(event: BsSyncOutboxEntity)

    @Query(
        """
        SELECT * FROM bs_sync_outbox
        WHERE status IN ('pending', 'failed') AND next_retry_at_ms <= :nowMs
        ORDER BY created_at_ms ASC
        LIMIT :limit
        """
    )
    suspend fun getDueOutboxEvents(nowMs: Long, limit: Int = 50): List<BsSyncOutboxEntity>

    @Query("DELETE FROM bs_sync_outbox WHERE id = :eventId")
    suspend fun deleteOutboxEvent(eventId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSyncCursor(cursor: BsSyncCursorEntity)

    @Query("SELECT * FROM bs_sync_cursor WHERE scope_key = :scopeKey LIMIT 1")
    suspend fun getSyncCursor(scopeKey: String): BsSyncCursorEntity?

    // --- Session Wipe ---
    @Query("DELETE FROM bs_users")
    suspend fun clearUsers()

    @Query("DELETE FROM bs_conversations")
    suspend fun clearConversations()

    @Query("DELETE FROM bs_notifications")
    suspend fun clearNotifications()

    @Query("DELETE FROM bs_media_files")
    suspend fun clearMediaFiles()

    @Query("DELETE FROM bs_sync_outbox")
    suspend fun clearOutbox()

    @Query("DELETE FROM bs_sync_cursor")
    suspend fun clearCursors()

    @Query("DELETE FROM bs_blocked_users")
    suspend fun clearBlockedUsers()
}
