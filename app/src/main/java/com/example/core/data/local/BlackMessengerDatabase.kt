package com.example.core.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_chats")
data class ChatEntity(
    @PrimaryKey val compositeId: String,
    val chatId: String,
    val mode: String,
    val title: String,
    val handleOrSubtitle: String,
    val chatType: String,
    val lastMessagePreview: String,
    val timestampLabel: String,
    val unreadCount: Int,
    val isPinned: Boolean,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "cached_messages")
data class MessageEntity(
    @PrimaryKey val id: String,
    val chatCompositeId: String,
    val chatId: String,
    val mode: String,
    val senderName: String,
    val isOutgoing: Boolean,
    val text: String,
    val attachmentName: String?,
    val attachmentSizeBytes: Long?,
    val deliveryStatus: String,
    val createdAtEpochMs: Long
)

@Entity(tableName = "upload_tasks")
data class UploadTaskEntity(
    @PrimaryKey val id: String,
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

@Entity(tableName = "blocked_users")
data class BlockedUserEntity(
    @PrimaryKey val compositeUserId: String,
    val mode: String,
    val userId: String,
    val displayName: String,
    val reason: String,
    val blockedAtEpochMs: Long
)

@Entity(tableName = "call_history")
data class CallHistoryEntity(
    @PrimaryKey val callId: String,
    val peerUserId: String,
    val peerUsername: String,
    val peerDisplayName: String,
    val callType: String,
    val direction: String,
    val outcome: String,
    val durationSeconds: Int,
    val startedAtEpochMs: Long
)

@Dao
interface ChatDao {
    @Query("SELECT * FROM cached_chats WHERE mode = :mode ORDER BY isPinned DESC, updatedAtEpochMs DESC")
    fun observeChatsByMode(mode: String): Flow<List<ChatEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChats(chats: List<ChatEntity>)

    @Query("SELECT * FROM cached_messages WHERE chatCompositeId = :chatCompositeId ORDER BY createdAtEpochMs ASC")
    fun observeMessages(chatCompositeId: String): Flow<List<MessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(message: MessageEntity)

    @Query("DELETE FROM cached_chats WHERE mode = :mode")
    suspend fun clearChatsByMode(mode: String)

    @Query("DELETE FROM cached_chats")
    suspend fun clearAllChats()

    @Query("DELETE FROM cached_messages")
    suspend fun clearAllMessages()
}

@Dao
interface UploadDao {
    @Query("SELECT * FROM upload_tasks ORDER BY createdAtEpochMs DESC")
    fun observeAllUploads(): Flow<List<UploadTaskEntity>>

    @Query("SELECT * FROM upload_tasks WHERE id = :id LIMIT 1")
    suspend fun getUploadById(id: String): UploadTaskEntity?

    @Query("SELECT * FROM upload_tasks WHERE state IN ('QUEUED', 'FAILED') ORDER BY createdAtEpochMs ASC")
    suspend fun getPendingOrRetryableUploads(): List<UploadTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUpload(task: UploadTaskEntity)

    @Query("DELETE FROM upload_tasks WHERE id = :id")
    suspend fun deleteUpload(id: String)

    @Query("DELETE FROM upload_tasks WHERE state IN ('COMPLETED', 'CANCELLED')")
    suspend fun clearFinishedUploads()
}

@Dao
interface ModerationDao {
    @Query("SELECT * FROM blocked_users ORDER BY blockedAtEpochMs DESC")
    fun observeBlockedUsers(): Flow<List<BlockedUserEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun blockUser(entity: BlockedUserEntity)

    @Query("DELETE FROM blocked_users WHERE compositeUserId = :compositeUserId")
    suspend fun unblockUser(compositeUserId: String)
}

@Dao
interface CallHistoryDao {
    @Query("SELECT * FROM call_history ORDER BY startedAtEpochMs DESC LIMIT 100")
    fun observeCallHistory(): Flow<List<CallHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCall(entity: CallHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<CallHistoryEntity>)

    @Query("DELETE FROM call_history")
    suspend fun clearAllCalls()
}

@Database(
    entities = [
        ChatEntity::class,
        MessageEntity::class,
        UploadTaskEntity::class,
        BlockedUserEntity::class,
        CallHistoryEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class BlackMessengerDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao
    abstract fun uploadDao(): UploadDao
    abstract fun moderationDao(): ModerationDao
    abstract fun callHistoryDao(): CallHistoryDao
}
