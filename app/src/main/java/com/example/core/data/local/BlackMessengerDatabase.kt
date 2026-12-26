package com.example.core.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface UploadDao {
    @Query("SELECT * FROM bm_upload_tasks ORDER BY createdAtEpochMs DESC")
    fun observeAllUploads(): Flow<List<UploadTaskEntity>>

    @Query("SELECT * FROM bm_upload_tasks WHERE account_id = :accountId ORDER BY createdAtEpochMs DESC")
    fun observeUploadsForAccount(accountId: String): Flow<List<UploadTaskEntity>>

    @Query("SELECT * FROM bm_upload_tasks WHERE id = :id LIMIT 1")
    suspend fun getUploadById(id: String): UploadTaskEntity?

    @Query("SELECT * FROM bm_upload_tasks WHERE state IN ('QUEUED', 'FAILED') ORDER BY createdAtEpochMs ASC")
    suspend fun getPendingOrRetryableUploads(): List<UploadTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUpload(task: UploadTaskEntity)

    @Query("DELETE FROM bm_upload_tasks WHERE id = :id")
    suspend fun deleteUpload(id: String)

    @Query("DELETE FROM bm_upload_tasks WHERE state IN ('COMPLETED', 'CANCELLED')")
    suspend fun clearFinishedUploads()

    @Query("DELETE FROM bm_upload_tasks WHERE account_id = :accountId AND state IN ('COMPLETED', 'CANCELLED')")
    suspend fun clearFinishedUploadsForAccount(accountId: String)
}

@Database(
    entities = [
        TgAccountCacheEntity::class,
        TgUserCacheEntity::class,
        TgChatCacheEntity::class,
        TgMessageCacheEntity::class,
        BmCustomChatEntity::class,
        BmCustomMessageEntity::class,
        BmChatFolderEntity::class,
        BmFolderChatRefEntity::class,
        UploadTaskEntity::class,
        BmVideoLibraryEntity::class,
        BmVideoPlaybackEntity::class,
        BmVideoFolderEntity::class
    ],
    version = 5,
    exportSchema = true
)
abstract class BlackMessengerDatabase : RoomDatabase() {
    abstract fun uploadDao(): UploadDao
    abstract fun tgCacheDao(): TgCacheDao
    abstract fun bmCustomDao(): BmCustomDao
    abstract fun bmVideoDao(): BmVideoDao

    companion object {
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bm_video_library` (
                        `video_key` TEXT NOT NULL,
                        `source_type` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `folder_name` TEXT NOT NULL,
                        `uri_or_path` TEXT NOT NULL,
                        `mime_type` TEXT NOT NULL,
                        `duration_ms` INTEGER NOT NULL,
                        `width` INTEGER NOT NULL,
                        `height` INTEGER NOT NULL,
                        `size_bytes` INTEGER NOT NULL,
                        `thumbnail_path` TEXT,
                        `telegram_chat_id` INTEGER,
                        `telegram_message_id` INTEGER,
                        `telegram_file_id` INTEGER,
                        `telegram_channel_title` TEXT,
                        `supports_streaming` INTEGER NOT NULL,
                        `is_protected_content` INTEGER NOT NULL,
                        `is_offline_saved` INTEGER NOT NULL,
                        `added_epoch_ms` INTEGER NOT NULL,
                        `modified_epoch_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`video_key`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bm_video_library_source_type_modified_epoch_ms` ON `bm_video_library` (`source_type`, `modified_epoch_ms`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bm_video_library_folder_name` ON `bm_video_library` (`folder_name`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bm_video_library_is_offline_saved` ON `bm_video_library` (`is_offline_saved`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bm_video_playback` (
                        `video_key` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `uri_or_path` TEXT NOT NULL,
                        `last_position_ms` INTEGER NOT NULL,
                        `duration_ms` INTEGER NOT NULL,
                        `playback_speed` REAL NOT NULL,
                        `subtitle_offset_ms` INTEGER NOT NULL,
                        `external_subtitle_uri` TEXT,
                        `external_subtitle_name` TEXT,
                        `resize_mode_name` TEXT NOT NULL,
                        `is_favorite` INTEGER NOT NULL,
                        `play_count` INTEGER NOT NULL,
                        `last_played_epoch_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`video_key`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bm_video_playback_is_favorite` ON `bm_video_playback` (`is_favorite`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bm_video_playback_last_played_epoch_ms` ON `bm_video_playback` (`last_played_epoch_ms`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bm_video_folders` (
                        `tree_uri` TEXT NOT NULL,
                        `display_name` TEXT NOT NULL,
                        `added_epoch_ms` INTEGER NOT NULL,
                        `last_scanned_epoch_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`tree_uri`)
                    )
                    """.trimIndent()
                )
            }
        }

        private const val CREATE_LEGACY_UPLOAD_TASKS_V3_SQL = """
            CREATE TABLE IF NOT EXISTS `upload_tasks` (
                `id` TEXT NOT NULL,
                `pipeline` TEXT NOT NULL,
                `targetChatId` TEXT NOT NULL,
                `fileUri` TEXT NOT NULL,
                `fileName` TEXT NOT NULL,
                `mimeType` TEXT NOT NULL,
                `totalBytes` INTEGER NOT NULL,
                `uploadedBytes` INTEGER NOT NULL,
                `chunkSizeBytes` INTEGER NOT NULL,
                `speedBytesPerSec` REAL NOT NULL,
                `etaSeconds` INTEGER NOT NULL,
                `state` TEXT NOT NULL,
                `attemptCount` INTEGER NOT NULL,
                `isDryRun` INTEGER NOT NULL,
                `errorMessage` TEXT,
                `createdAtEpochMs` INTEGER NOT NULL,
                `updatedAtEpochMs` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
        """

        private const val CREATE_BM_UPLOAD_TASKS_V4_SQL = """
            CREATE TABLE IF NOT EXISTS `bm_upload_tasks` (
                `id` TEXT NOT NULL,
                `account_id` TEXT NOT NULL DEFAULT 'default',
                `pipeline` TEXT NOT NULL,
                `targetChatId` TEXT NOT NULL,
                `fileUri` TEXT NOT NULL,
                `fileName` TEXT NOT NULL,
                `mimeType` TEXT NOT NULL,
                `totalBytes` INTEGER NOT NULL,
                `uploadedBytes` INTEGER NOT NULL,
                `chunkSizeBytes` INTEGER NOT NULL,
                `speedBytesPerSec` REAL NOT NULL,
                `etaSeconds` INTEGER NOT NULL,
                `state` TEXT NOT NULL,
                `attemptCount` INTEGER NOT NULL,
                `isDryRun` INTEGER NOT NULL,
                `errorMessage` TEXT,
                `createdAtEpochMs` INTEGER NOT NULL,
                `updatedAtEpochMs` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
        """

        private fun tableExists(db: SupportSQLiteDatabase, tableName: String): Boolean {
            db.query(
                "SELECT name FROM sqlite_master WHERE type = 'table' AND name = ?",
                arrayOf(tableName)
            ).use { cursor ->
                return cursor.moveToFirst()
            }
        }

        private fun columnExists(
            db: SupportSQLiteDatabase,
            tableName: String,
            columnName: String
        ): Boolean {
            db.query("PRAGMA table_info(`$tableName`)").use { cursor ->
                val nameIndex = cursor.getColumnIndex("name")
                while (cursor.moveToNext()) {
                    if (nameIndex >= 0 && cursor.getString(nameIndex) == columnName) {
                        return true
                    }
                }
            }
            return false
        }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Non-destructive baseline migration: preserve any existing upload_tasks rows.
                db.execSQL(CREATE_LEGACY_UPLOAD_TASKS_V3_SQL.trimIndent())
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Non-destructive migration into v3 upload_tasks contract while preserving all rows.
                db.execSQL(CREATE_LEGACY_UPLOAD_TASKS_V3_SQL.trimIndent())
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val hasLegacy = tableExists(db, "upload_tasks")
                val hasRenamed = tableExists(db, "bm_upload_tasks")
                if (hasLegacy && !hasRenamed) {
                    db.execSQL("ALTER TABLE upload_tasks RENAME TO bm_upload_tasks")
                } else if (!hasRenamed) {
                    db.execSQL(CREATE_BM_UPLOAD_TASKS_V4_SQL.trimIndent())
                }
                if (!columnExists(db, "bm_upload_tasks", "account_id")) {
                    db.execSQL("ALTER TABLE bm_upload_tasks ADD COLUMN account_id TEXT NOT NULL DEFAULT 'default'")
                }
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bm_upload_tasks_account_id_state` ON `bm_upload_tasks` (`account_id`, `state`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bm_upload_tasks_createdAtEpochMs` ON `bm_upload_tasks` (`createdAtEpochMs`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tg_accounts` (
                        `account_id` TEXT NOT NULL,
                        `tg_user_id` INTEGER,
                        `display_name` TEXT NOT NULL,
                        `phone_masked` TEXT NOT NULL,
                        `username` TEXT,
                        `profile_photo_path` TEXT,
                        `unread_total` INTEGER NOT NULL,
                        `is_active` INTEGER NOT NULL,
                        `last_synced_epoch_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`account_id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tg_accounts_tg_user_id` ON `tg_accounts` (`tg_user_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tg_accounts_is_active` ON `tg_accounts` (`is_active`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tg_users` (
                        `account_id` TEXT NOT NULL,
                        `user_id` INTEGER NOT NULL,
                        `first_name` TEXT NOT NULL,
                        `last_name` TEXT NOT NULL,
                        `display_name` TEXT NOT NULL,
                        `username` TEXT,
                        `phone_number` TEXT NOT NULL,
                        `status_label` TEXT NOT NULL,
                        `profile_photo_path` TEXT,
                        `is_contact` INTEGER NOT NULL,
                        `is_mutual_contact` INTEGER NOT NULL,
                        `is_bot` INTEGER NOT NULL,
                        `is_blocked` INTEGER NOT NULL,
                        `updated_epoch_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`account_id`, `user_id`),
                        FOREIGN KEY(`account_id`) REFERENCES `tg_accounts`(`account_id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tg_users_account_id` ON `tg_users` (`account_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tg_users_account_id_username` ON `tg_users` (`account_id`, `username`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tg_users_account_id_is_contact` ON `tg_users` (`account_id`, `is_contact`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tg_chats` (
                        `account_id` TEXT NOT NULL,
                        `chat_id` INTEGER NOT NULL,
                        `chat_type` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `subtitle` TEXT NOT NULL,
                        `last_message_id` INTEGER,
                        `last_message_preview` TEXT NOT NULL,
                        `last_message_date_sec` INTEGER NOT NULL,
                        `unread_count` INTEGER NOT NULL,
                        `last_read_inbox_message_id` INTEGER NOT NULL,
                        `last_read_outbox_message_id` INTEGER NOT NULL,
                        `is_pinned` INTEGER NOT NULL,
                        `is_archived` INTEGER NOT NULL,
                        `is_muted` INTEGER NOT NULL,
                        `is_secret` INTEGER NOT NULL,
                        `is_bot` INTEGER NOT NULL,
                        `is_channel` INTEGER NOT NULL,
                        `can_post_messages` INTEGER NOT NULL,
                        `private_peer_user_id` INTEGER,
                        `order_rank` INTEGER NOT NULL,
                        `updated_epoch_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`account_id`, `chat_id`),
                        FOREIGN KEY(`account_id`) REFERENCES `tg_accounts`(`account_id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tg_chats_account_id_is_archived_is_pinned_order_rank` ON `tg_chats` (`account_id`, `is_archived`, `is_pinned`, `order_rank`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tg_messages` (
                        `account_id` TEXT NOT NULL,
                        `chat_id` INTEGER NOT NULL,
                        `message_id` INTEGER NOT NULL,
                        `sender_user_id` INTEGER,
                        `sender_name` TEXT NOT NULL,
                        `is_outgoing` INTEGER NOT NULL,
                        `text_body` TEXT NOT NULL,
                        `date_sec` INTEGER NOT NULL,
                        `edit_date_sec` INTEGER NOT NULL,
                        `is_pinned` INTEGER NOT NULL,
                        `send_state` TEXT NOT NULL,
                        `send_error` TEXT,
                        `reply_to_message_id` INTEGER,
                        `reply_to_sender` TEXT,
                        `reply_to_snippet` TEXT,
                        `forward_from_label` TEXT,
                        `media_kind` TEXT,
                        `td_file_id` INTEGER,
                        `media_file_name` TEXT,
                        `media_mime_type` TEXT,
                        `media_size_bytes` INTEGER,
                        `local_file_path` TEXT,
                        `reactions_json` TEXT NOT NULL,
                        PRIMARY KEY(`account_id`, `chat_id`, `message_id`),
                        FOREIGN KEY(`account_id`, `chat_id`) REFERENCES `tg_chats`(`account_id`, `chat_id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tg_messages_account_id_chat_id_date_sec` ON `tg_messages` (`account_id`, `chat_id`, `date_sec`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tg_messages_account_id_sender_user_id` ON `tg_messages` (`account_id`, `sender_user_id`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bm_custom_chats` (
                        `custom_chat_id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `chat_kind` TEXT NOT NULL,
                        `accent_token` TEXT NOT NULL,
                        `linked_tg_account_id` TEXT,
                        `linked_tg_chat_id` INTEGER,
                        `last_message_preview` TEXT NOT NULL,
                        `is_pinned` INTEGER NOT NULL,
                        `is_archived` INTEGER NOT NULL,
                        `is_encrypted_local` INTEGER NOT NULL,
                        `created_epoch_ms` INTEGER NOT NULL,
                        `updated_epoch_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`custom_chat_id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bm_custom_chats_is_archived_is_pinned_updated_epoch_ms` ON `bm_custom_chats` (`is_archived`, `is_pinned`, `updated_epoch_ms`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bm_custom_chats_linked_tg_account_id_linked_tg_chat_id` ON `bm_custom_chats` (`linked_tg_account_id`, `linked_tg_chat_id`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bm_custom_messages` (
                        `message_id` TEXT NOT NULL,
                        `custom_chat_id` TEXT NOT NULL,
                        `sender_label` TEXT NOT NULL,
                        `body_payload` TEXT NOT NULL,
                        `attachment_uri` TEXT,
                        `attachment_mime` TEXT,
                        `reply_to_message_id` TEXT,
                        `is_starred` INTEGER NOT NULL,
                        `is_encrypted` INTEGER NOT NULL,
                        `created_epoch_ms` INTEGER NOT NULL,
                        `edited_epoch_ms` INTEGER,
                        PRIMARY KEY(`message_id`),
                        FOREIGN KEY(`custom_chat_id`) REFERENCES `bm_custom_chats`(`custom_chat_id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bm_custom_messages_custom_chat_id_created_epoch_ms` ON `bm_custom_messages` (`custom_chat_id`, `created_epoch_ms`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bm_chat_folders` (
                        `folder_id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `icon_key` TEXT NOT NULL,
                        `sort_order` INTEGER NOT NULL,
                        `account_scope_id` TEXT,
                        `created_epoch_ms` INTEGER NOT NULL,
                        PRIMARY KEY(`folder_id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bm_chat_folders_sort_order` ON `bm_chat_folders` (`sort_order`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bm_folder_chat_refs` (
                        `ref_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `folder_id` TEXT NOT NULL,
                        `origin_system` TEXT NOT NULL,
                        `tg_account_id` TEXT,
                        `target_chat_id` TEXT NOT NULL,
                        `added_epoch_ms` INTEGER NOT NULL,
                        FOREIGN KEY(`folder_id`) REFERENCES `bm_chat_folders`(`folder_id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_bm_folder_chat_refs_folder_id_origin_system_tg_account_id_target_chat_id` ON `bm_folder_chat_refs` (`folder_id`, `origin_system`, `tg_account_id`, `target_chat_id`)")
            }
        }
    }
}
