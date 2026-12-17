package com.example.core.tdlib.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "td_sessions")
data class TdSessionEntity(
    @PrimaryKey
    @ColumnInfo(name = "account_id")
    val accountId: String,
    @ColumnInfo(name = "td_user_id")
    val tdUserId: Long,
    @ColumnInfo(name = "encrypted_phone")
    val encryptedPhone: String,
    @ColumnInfo(name = "display_name")
    val displayName: String,
    @ColumnInfo(name = "username")
    val username: String?,
    @ColumnInfo(name = "auth_state")
    val authState: String,
    @ColumnInfo(name = "db_dir_name")
    val dbDirName: String,
    @ColumnInfo(name = "is_active")
    val isActive: Boolean,
    @ColumnInfo(name = "created_at_epoch_ms")
    val createdAtEpochMs: Long,
    @ColumnInfo(name = "updated_at_epoch_ms")
    val updatedAtEpochMs: Long
)
