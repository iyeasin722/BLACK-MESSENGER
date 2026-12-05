package com.example.core.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "upload_tasks")
data class UploadTaskEntity(
    @PrimaryKey val id: String,
    val pipeline: String,
    val targetChatId: String,
    val fileUri: String,
    val fileName: String,
    val mimeType: String,
    val totalBytes: Long,
    val uploadedBytes: Long,
    val chunkSizeBytes: Int,
    val speedBytesPerSec: Double,
    val etaSeconds: Long,
    val state: String,
    val attemptCount: Int,
    val isDryRun: Boolean,
    val errorMessage: String?,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Dao
interface UploadDao {
    @Query("SELECT * FROM upload_tasks ORDER BY createdAtEpochMs DESC")
    fun observeAllUploads(): Flow<List<UploadTaskEntity>>

    @Query("SELECT * FROM upload_tasks WHERE id = :id LIMIT 1")
    suspend fun getUploadById(id: String): UploadTaskEntity?

    @Query("SELECT * FROM upload_tasks WHERE state IN ('QUEUED', 'FAILED') ORDER BY createdAtEpochMs ASC")
    suspend fun getPendingOrRetryableUploads(): List<UploadTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUpload(task: UploadTaskEntity)

    @Query("DELETE FROM upload_tasks WHERE id = :id")
    suspend fun deleteUpload(id: String)

    @Query("DELETE FROM upload_tasks WHERE state IN ('COMPLETED', 'CANCELLED')")
    suspend fun clearFinishedUploads()
}

@Database(
    entities = [UploadTaskEntity::class],
    version = 3,
    exportSchema = false
)
abstract class BlackMessengerDatabase : RoomDatabase() {
    abstract fun uploadDao(): UploadDao
}
