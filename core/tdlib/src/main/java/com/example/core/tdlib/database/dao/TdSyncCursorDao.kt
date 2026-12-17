package com.example.core.tdlib.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.example.core.tdlib.database.entity.TdSyncCursorEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TdSyncCursorDao {
    @Query("SELECT * FROM td_sync_cursors WHERE account_id = :accountId ORDER BY chat_list_type ASC")
    fun observeForAccount(accountId: String): Flow<List<TdSyncCursorEntity>>

    @Query("SELECT * FROM td_sync_cursors WHERE account_id = :accountId AND chat_list_type = :chatListType LIMIT 1")
    suspend fun getCursor(accountId: String, chatListType: String): TdSyncCursorEntity?

    @Upsert
    suspend fun upsert(entity: TdSyncCursorEntity)

    @Query("DELETE FROM td_sync_cursors WHERE account_id = :accountId")
    suspend fun deleteForAccount(accountId: String)

    @Query("DELETE FROM td_sync_cursors")
    suspend fun deleteAll()
}
