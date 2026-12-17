package com.example.core.tdlib.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "td_sync_cursors",
    primaryKeys = ["account_id", "chat_list_type"],
    foreignKeys = [
        ForeignKey(
            entity = TdSessionEntity::class,
            parentColumns = ["account_id"],
            childColumns = ["account_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["account_id"])]
)
data class TdSyncCursorEntity(
    @ColumnInfo(name = "account_id")
    val accountId: String,
    @ColumnInfo(name = "chat_list_type")
    val chatListType: String,
    @ColumnInfo(name = "last_order")
    val lastOrder: Long,
    @ColumnInfo(name = "last_chat_id")
    val lastChatId: Long,
    @ColumnInfo(name = "is_complete")
    val isComplete: Boolean,
    @ColumnInfo(name = "updated_at_epoch_ms")
    val updatedAtEpochMs: Long
)
