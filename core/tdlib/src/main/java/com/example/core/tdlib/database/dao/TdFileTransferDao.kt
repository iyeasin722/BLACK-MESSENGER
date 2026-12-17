package com.example.core.tdlib.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.example.core.tdlib.database.entity.TdFileTransferEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TdFileTransferDao {
    @Query("SELECT * FROM td_file_transfers WHERE account_id = :accountId ORDER BY updated_at_epoch_ms DESC")
    fun observeForAccount(accountId: String): Flow<List<TdFileTransferEntity>>

    @Query("SELECT * FROM td_file_transfers WHERE account_id = :accountId AND status = :status ORDER BY updated_at_epoch_ms DESC")
    fun observeByStatus(accountId: String, status: String): Flow<List<TdFileTransferEntity>>

    @Query("SELECT * FROM td_file_transfers WHERE account_id = :accountId AND file_id = :fileId LIMIT 1")
    suspend fun getTransfer(accountId: String, fileId: Int): TdFileTransferEntity?

    @Upsert
    suspend fun upsert(entity: TdFileTransferEntity)

    @Query("DELETE FROM td_file_transfers WHERE account_id = :accountId AND file_id = :fileId")
    suspend fun deleteTransfer(accountId: String, fileId: Int)

    @Query("DELETE FROM td_file_transfers WHERE account_id = :accountId")
    suspend fun deleteForAccount(accountId: String)

    @Query("DELETE FROM td_file_transfers")
    suspend fun deleteAll()
}
