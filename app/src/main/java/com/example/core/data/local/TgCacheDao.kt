package com.example.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface TgCacheDao {

    // ── Telegram Accounts ──────────────────────────────────────────────────

    @Query("SELECT * FROM tg_accounts WHERE account_id = :accountId LIMIT 1")
    suspend fun getAccount(accountId: String): TgAccountCacheEntity?

    @Query("SELECT * FROM tg_accounts ORDER BY is_active DESC, last_synced_epoch_ms DESC")
    fun observeAccounts(): Flow<List<TgAccountCacheEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAccountIfMissing(account: TgAccountCacheEntity)

    @Upsert
    suspend fun upsertAccount(account: TgAccountCacheEntity)

    @Query("UPDATE tg_accounts SET is_active = (account_id = :activeAccountId)")
    suspend fun markActiveAccount(activeAccountId: String)

    @Query("DELETE FROM tg_accounts WHERE account_id = :accountId")
    suspend fun deleteAccountCascade(accountId: String)

    // ── Telegram Users & Contacts ──────────────────────────────────────────

    @Query("SELECT * FROM tg_users WHERE account_id = :accountId ORDER BY display_name ASC")
    fun observeUsers(accountId: String): Flow<List<TgUserCacheEntity>>

    @Query("SELECT * FROM tg_users WHERE account_id = :accountId AND is_contact = 1 ORDER BY display_name ASC")
    fun observeContacts(accountId: String): Flow<List<TgUserCacheEntity>>

    @Upsert
    suspend fun upsertUsers(users: List<TgUserCacheEntity>)

    // ── Telegram Chats ─────────────────────────────────────────────────────

    @Query(
        """
        SELECT * FROM tg_chats
        WHERE account_id = :accountId
        ORDER BY is_pinned DESC, order_rank DESC, last_message_date_sec DESC
        """
    )
    fun observeChats(accountId: String): Flow<List<TgChatCacheEntity>>

    @Query(
        """
        SELECT * FROM tg_chats
        WHERE account_id = :accountId
        ORDER BY is_pinned DESC, order_rank DESC, last_message_date_sec DESC
        """
    )
    suspend fun getChatsSnapshot(accountId: String): List<TgChatCacheEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertChatIfMissing(chat: TgChatCacheEntity)

    @Upsert
    suspend fun upsertChats(chats: List<TgChatCacheEntity>)

    @Query("DELETE FROM tg_chats WHERE account_id = :accountId AND chat_id = :chatId")
    suspend fun deleteChat(accountId: String, chatId: Long)

    // ── Telegram Messages ──────────────────────────────────────────────────

    @Query(
        """
        SELECT * FROM tg_messages
        WHERE account_id = :accountId AND chat_id = :chatId
        ORDER BY message_id ASC
        """
    )
    fun observeMessagesForChat(accountId: String, chatId: Long): Flow<List<TgMessageCacheEntity>>

    @Query(
        """
        SELECT * FROM tg_messages
        WHERE account_id = :accountId AND chat_id = :chatId
        ORDER BY message_id ASC
        """
    )
    suspend fun getMessagesSnapshot(accountId: String, chatId: Long): List<TgMessageCacheEntity>

    @Query(
        """
        SELECT * FROM tg_messages
        WHERE account_id = :accountId AND chat_id = :chatId AND text_body LIKE '%' || :query || '%'
        ORDER BY date_sec DESC
        LIMIT :limit
        """
    )
    suspend fun searchMessagesInChat(
        accountId: String,
        chatId: Long,
        query: String,
        limit: Int = 50
    ): List<TgMessageCacheEntity>

    @Query(
        """
        SELECT * FROM tg_messages
        WHERE account_id = :accountId AND text_body LIKE '%' || :query || '%'
        ORDER BY date_sec DESC
        LIMIT :limit
        """
    )
    suspend fun searchMessagesAcrossChats(
        accountId: String,
        query: String,
        limit: Int = 30
    ): List<TgMessageCacheEntity>

    @Query(
        """
        SELECT * FROM tg_messages
        WHERE account_id = :accountId
          AND (:chatId IS NULL OR chat_id = :chatId)
          AND (:minDateSec <= 0 OR date_sec >= :minDateSec)
          AND (:maxDateSec <= 0 OR date_sec <= :maxDateSec)
          AND (
              :query = ''
              OR text_body LIKE '%' || :query || '%'
              OR sender_name LIKE '%' || :query || '%'
              OR media_file_name LIKE '%' || :query || '%'
          )
        ORDER BY date_sec DESC
        LIMIT :limit
        """
    )
    suspend fun searchMessagesAdvanced(
        accountId: String,
        query: String,
        chatId: Long?,
        minDateSec: Int,
        maxDateSec: Int,
        limit: Int = 50
    ): List<TgMessageCacheEntity> = searchMessagesAcrossChats(accountId, query, limit)

    @Upsert
    suspend fun upsertMessages(messages: List<TgMessageCacheEntity>)

    @Query(
        """
        DELETE FROM tg_messages
        WHERE account_id = :accountId AND chat_id = :chatId AND message_id IN (:messageIds)
        """
    )
    suspend fun deleteMessages(accountId: String, chatId: Long, messageIds: List<Long>)

    @Transaction
    suspend fun syncAccountSnapshot(
        account: TgAccountCacheEntity,
        chats: List<TgChatCacheEntity>,
        users: List<TgUserCacheEntity>
    ) {
        upsertAccount(account)
        if (users.isNotEmpty()) upsertUsers(users)
        if (chats.isNotEmpty()) upsertChats(chats)
    }
}
