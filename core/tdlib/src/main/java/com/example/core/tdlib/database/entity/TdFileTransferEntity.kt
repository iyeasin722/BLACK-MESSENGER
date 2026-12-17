package com.example.core.tdlib.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "td_file_transfers",
    primaryKeys = ["account_id", "file_id"],
    foreignKeys = [
        ForeignKey(
            entity = TdSessionEntity::class,
            parentColumns = ["account_id"],
            childColumns = ["account_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["account_id"]),
        Index(value = ["status"])
    ]
)
data class TdFileTransferEntity(
    @ColumnInfo(name = "account_id")
    val accountId: String,
    @ColumnInfo(name = "file_id")
    val fileId: Int,
    @ColumnInfo(name = "remote_unique_id")
    val remoteUniqueId: String,
    @ColumnInfo(name = "local_path")
    val localPath: String,
    @ColumnInfo(name = "expected_size_bytes")
    val expectedSizeBytes: Long,
    @ColumnInfo(name = "downloaded_size_bytes")
    val downloadedSizeBytes: Long,
    @ColumnInfo(name = "uploaded_size_bytes")
    val uploadedSizeBytes: Long,
    @ColumnInfo(name = "status")
    val status: String,
    @ColumnInfo(name = "mime_type")
    val mimeType: String,
    @ColumnInfo(name = "updated_at_epoch_ms")
    val updatedAtEpochMs: Long
)
