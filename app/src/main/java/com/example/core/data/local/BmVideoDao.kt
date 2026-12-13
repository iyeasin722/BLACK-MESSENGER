package com.example.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BmVideoDao {
    @Query("SELECT * FROM bm_video_library ORDER BY modified_epoch_ms DESC")
    fun observeLibraryVideos(): Flow<List<BmVideoLibraryEntity>>

    @Query("SELECT * FROM bm_video_library WHERE is_offline_saved = 1 AND is_protected_content = 0 ORDER BY modified_epoch_ms DESC")
    fun observeOfflineVideos(): Flow<List<BmVideoLibraryEntity>>

    @Query("SELECT * FROM bm_video_library WHERE video_key = :videoKey LIMIT 1")
    suspend fun getLibraryVideo(videoKey: String): BmVideoLibraryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLibraryVideo(entity: BmVideoLibraryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLibraryVideos(entities: List<BmVideoLibraryEntity>)

    @Query("DELETE FROM bm_video_library WHERE video_key = :videoKey")
    suspend fun deleteLibraryVideo(videoKey: String)

    @Query("DELETE FROM bm_video_library WHERE source_type = :sourceType")
    suspend fun deleteBySourceType(sourceType: String)

    @Query("DELETE FROM bm_video_library WHERE source_type = 'SAF_FOLDER' AND uri_or_path NOT IN (:activeUris)")
    suspend fun pruneStaleSafVideos(activeUris: List<String>)

    @Query("SELECT * FROM bm_video_playback ORDER BY last_played_epoch_ms DESC")
    fun observeAllPlaybackStates(): Flow<List<BmVideoPlaybackEntity>>

    @Query("SELECT * FROM bm_video_playback WHERE last_played_epoch_ms > 0 ORDER BY last_played_epoch_ms DESC LIMIT :limit")
    fun observeHistory(limit: Int = 50): Flow<List<BmVideoPlaybackEntity>>

    @Query("SELECT * FROM bm_video_playback WHERE is_favorite = 1 ORDER BY last_played_epoch_ms DESC, title ASC")
    fun observeFavorites(): Flow<List<BmVideoPlaybackEntity>>

    @Query("SELECT * FROM bm_video_playback WHERE video_key = :videoKey LIMIT 1")
    suspend fun getPlaybackState(videoKey: String): BmVideoPlaybackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaybackState(entity: BmVideoPlaybackEntity)

    @Query("DELETE FROM bm_video_playback WHERE video_key = :videoKey")
    suspend fun deletePlaybackState(videoKey: String)

    @Query("SELECT * FROM bm_video_folders ORDER BY added_epoch_ms DESC")
    fun observeAuthorizedFolders(): Flow<List<BmVideoFolderEntity>>

    @Query("SELECT * FROM bm_video_folders")
    suspend fun getAuthorizedFoldersSnapshot(): List<BmVideoFolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAuthorizedFolder(folder: BmVideoFolderEntity)

    @Query("DELETE FROM bm_video_folders WHERE tree_uri = :treeUri")
    suspend fun deleteAuthorizedFolder(treeUri: String)
}
