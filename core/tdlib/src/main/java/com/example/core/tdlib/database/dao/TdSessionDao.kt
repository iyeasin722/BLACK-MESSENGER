package com.example.core.tdlib.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.example.core.tdlib.database.entity.TdSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TdSessionDao {
    @Query("SELECT * FROM td_sessions ORDER BY is_active DESC, updated_at_epoch_ms DESC")
    fun observeAll(): Flow<List<TdSessionEntity>>

    @Query("SELECT * FROM td_sessions WHERE is_active = 1 LIMIT 1")
    fun observeActive(): Flow<TdSessionEntity?>

    @Query("SELECT * FROM td_sessions WHERE account_id = :accountId LIMIT 1")
    suspend fun getById(accountId: String): TdSessionEntity?

    @Query("SELECT account_id FROM td_sessions")
    suspend fun getAllAccountIds(): List<String>

    @Upsert
    suspend fun upsert(entity: TdSessionEntity)

    @Query("UPDATE td_sessions SET is_active = 0")
    suspend fun clearActiveFlags()

    @Query("UPDATE td_sessions SET is_active = 1, updated_at_epoch_ms = :updatedAtEpochMs WHERE account_id = :accountId")
    suspend fun setActiveFlag(accountId: String, updatedAtEpochMs: Long)

    @Transaction
    suspend fun setActiveAccount(accountId: String, updatedAtEpochMs: Long) {
        clearActiveFlags()
        setActiveFlag(accountId, updatedAtEpochMs)
    }

    @Query("UPDATE td_sessions SET auth_state = :authState, updated_at_epoch_ms = :updatedAtEpochMs WHERE account_id = :accountId")
    suspend fun updateAuthState(accountId: String, authState: String, updatedAtEpochMs: Long)

    @Query("DELETE FROM td_sessions WHERE account_id = :accountId")
    suspend fun deleteById(accountId: String)

    @Query("DELETE FROM td_sessions")
    suspend fun deleteAll()
}
