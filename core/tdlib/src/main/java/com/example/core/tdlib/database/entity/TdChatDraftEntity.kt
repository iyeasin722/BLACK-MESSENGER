package com.example.core.tdlib.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "td_chat_drafts",
    primaryKeys = ["account_id", "chat_id"],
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
data class TdChatDraftEntity(
    @ColumnInfo(name = "account_id")
    val accountId: String,
    @ColumnInfo(name = "chat_id")
    val chatId: Long,
    @ColumnInfo(name = "encrypted_text")
    val encryptedText: String,
    @ColumnInfo(name = "reply_to_message_id")
    val replyToMessageId: Long?,
    @ColumnInfo(name = "updated_at_epoch_ms")
    val updatedAtEpochMs: Long
)
