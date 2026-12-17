package com.example.core.tdlib.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.example.core.tdlib.database.entity.TdChatDraftEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TdChatDraftDao {
    @Query("SELECT * FROM td_chat_drafts WHERE account_id = :accountId ORDER BY updated_at_epoch_ms DESC")
    fun observeForAccount(accountId: String): Flow<List<TdChatDraftEntity>>

    @Query("SELECT * FROM td_chat_drafts WHERE account_id = :accountId AND chat_id = :chatId LIMIT 1")
    fun observeDraft(accountId: String, chatId: Long): Flow<TdChatDraftEntity?>

    @Query("SELECT * FROM td_chat_drafts WHERE account_id = :accountId AND chat_id = :chatId LIMIT 1")
    suspend fun getDraft(accountId: String, chatId: Long): TdChatDraftEntity?

    @Upsert
    suspend fun upsert(entity: TdChatDraftEntity)

    @Query("DELETE FROM td_chat_drafts WHERE account_id = :accountId AND chat_id = :chatId")
    suspend fun deleteDraft(accountId: String, chatId: Long)

    @Query("DELETE FROM td_chat_drafts WHERE account_id = :accountId")
    suspend fun deleteForAccount(accountId: String)

    @Query("DELETE FROM td_chat_drafts")
    suspend fun deleteAll()
}
