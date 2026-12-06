package com.example.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface BmCustomDao {

    // ── Custom BLACK Local Chats / Workspaces ──────────────────────────────

    @Query(
        """
        SELECT * FROM bm_custom_chats
        WHERE is_archived = :archived
        ORDER BY is_pinned DESC, updated_epoch_ms DESC
        """
    )
    fun observeCustomChats(archived: Boolean = false): Flow<List<BmCustomChatEntity>>

    @Query("SELECT * FROM bm_custom_chats WHERE custom_chat_id = :customChatId LIMIT 1")
    suspend fun getCustomChat(customChatId: String): BmCustomChatEntity?

    @Upsert
    suspend fun upsertCustomChat(chat: BmCustomChatEntity)

    @Query("DELETE FROM bm_custom_chats WHERE custom_chat_id = :customChatId")
    suspend fun deleteCustomChat(customChatId: String)

    // ── Custom BLACK Local Messages / Notes ────────────────────────────────

    @Query(
        """
        SELECT * FROM bm_custom_messages
        WHERE custom_chat_id = :customChatId
        ORDER BY created_epoch_ms ASC
        """
    )
    fun observeCustomMessages(customChatId: String): Flow<List<BmCustomMessageEntity>>

    @Upsert
    suspend fun upsertCustomMessage(message: BmCustomMessageEntity)

    @Query("DELETE FROM bm_custom_messages WHERE message_id = :messageId")
    suspend fun deleteCustomMessage(messageId: String)

    // ── Unified Custom Folders (`bm_chat_folders` + `bm_folder_chat_refs`) ─

    @Query("SELECT * FROM bm_chat_folders ORDER BY sort_order ASC, created_epoch_ms ASC")
    fun observeFolders(): Flow<List<BmChatFolderEntity>>

    @Upsert
    suspend fun upsertFolder(folder: BmChatFolderEntity)

    @Query("DELETE FROM bm_chat_folders WHERE folder_id = :folderId")
    suspend fun deleteFolder(folderId: String)

    @Query("SELECT * FROM bm_folder_chat_refs WHERE folder_id = :folderId ORDER BY added_epoch_ms DESC")
    fun observeFolderRefs(folderId: String): Flow<List<BmFolderChatRefEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addFolderChatRef(ref: BmFolderChatRefEntity)

    @Query(
        """
        DELETE FROM bm_folder_chat_refs
        WHERE folder_id = :folderId
          AND origin_system = :originSystem
          AND target_chat_id = :targetChatId
        """
    )
    suspend fun removeFolderChatRef(folderId: String, originSystem: String, targetChatId: String)
}
