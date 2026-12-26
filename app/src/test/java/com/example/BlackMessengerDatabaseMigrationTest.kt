package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.data.local.BlackMessengerDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class BlackMessengerDatabaseMigrationTest {

    private val createdDbNames = mutableListOf<String>()

    private fun context(): Context = ApplicationProvider.getApplicationContext()

    private fun uniqueDbName(prefix: String): String {
        val name = "${prefix}_${System.nanoTime()}.db"
        createdDbNames += name
        return name
    }

    private fun openRawDb(dbName: String, version: Int, setup: (SQLiteDatabase) -> Unit): File {
        val dbFile = context().getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()
        val raw = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            raw.version = version
            setup(raw)
        } finally {
            raw.close()
        }
        return dbFile
    }

    private fun openMigratedRoomDb(dbName: String): BlackMessengerDatabase =
        Room.databaseBuilder(context(), BlackMessengerDatabase::class.java, dbName)
            .addMigrations(
                BlackMessengerDatabase.MIGRATION_1_2,
                BlackMessengerDatabase.MIGRATION_2_3,
                BlackMessengerDatabase.MIGRATION_3_4,
                BlackMessengerDatabase.MIGRATION_4_5
            )
            .allowMainThreadQueries()
            .build()

    private fun createLegacyUploadTasksTable(raw: SQLiteDatabase) {
        raw.execSQL(
            """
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
            """.trimIndent()
        )
    }

    private fun insertLegacyUploadTask(raw: SQLiteDatabase, id: String, fileName: String) {
        raw.execSQL(
            """
            INSERT INTO `upload_tasks` (
                `id`, `pipeline`, `targetChatId`, `fileUri`, `fileName`, `mimeType`,
                `totalBytes`, `uploadedBytes`, `chunkSizeBytes`, `speedBytesPerSec`,
                `etaSeconds`, `state`, `attemptCount`, `isDryRun`, `errorMessage`,
                `createdAtEpochMs`, `updatedAtEpochMs`
            ) VALUES (
                ?, 'TELEGRAM_TDLIB', '12345', 'content://media/1', ?, 'video/mp4',
                4096, 1024, 512, 128.0, 24, 'QUEUED', 1, 0, NULL, 1000, 2000
            )
            """.trimIndent(),
            arrayOf(id, fileName)
        )
    }

    private fun tableNames(db: BlackMessengerDatabase): Set<String> {
        val names = mutableSetOf<String>()
        db.openHelper.readableDatabase.query(
            "SELECT name FROM sqlite_master WHERE type = 'table'"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                names += cursor.getString(0)
            }
        }
        return names
    }

    @After
    fun tearDown() {
        val ctx = context()
        createdDbNames.forEach { ctx.deleteDatabase(it) }
    }

    @Test
    fun `fresh v5 install creates all expected tables`() = runTest {
        val dbName = uniqueDbName("fresh_v5")
        val db = openMigratedRoomDb(dbName)
        try {
            val tables = tableNames(db)
            val expected = setOf(
                "bm_upload_tasks",
                "tg_accounts",
                "tg_users",
                "tg_chats",
                "tg_messages",
                "bm_custom_chats",
                "bm_custom_messages",
                "bm_chat_folders",
                "bm_folder_chat_refs",
                "bm_video_library",
                "bm_video_playback",
                "bm_video_folders"
            )
            assertTrue("Missing tables: ${expected - tables}", tables.containsAll(expected))
            assertTrue(db.bmVideoDao().observeLibraryVideos().first().isEmpty())
            assertTrue(db.uploadDao().observeAllUploads().first().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun `upgrade from v1 to v5 preserves legacy upload_tasks rows with default account_id`() = runTest {
        val dbName = uniqueDbName("migrate_1_to_5")
        openRawDb(dbName, version = 1) { raw ->
            createLegacyUploadTasksTable(raw)
            insertLegacyUploadTask(raw, "v1_task", "from_v1.mp4")
        }

        val db = openMigratedRoomDb(dbName)
        try {
            val row = db.uploadDao().getUploadById("v1_task")
            assertNotNull(row)
            assertEquals("default", row!!.accountId)
            assertEquals("from_v1.mp4", row.fileName)
            assertEquals(4096L, row.totalBytes)
            assertEquals(1024L, row.uploadedBytes)
        } finally {
            db.close()
        }
    }

    @Test
    fun `upgrade from v2 to v5 preserves legacy upload_tasks rows`() = runTest {
        val dbName = uniqueDbName("migrate_2_to_5")
        openRawDb(dbName, version = 2) { raw ->
            createLegacyUploadTasksTable(raw)
            insertLegacyUploadTask(raw, "v2_task", "from_v2.mp4")
        }

        val db = openMigratedRoomDb(dbName)
        try {
            val row = db.uploadDao().getUploadById("v2_task")
            assertNotNull(row)
            assertEquals("default", row!!.accountId)
            assertEquals("from_v2.mp4", row.fileName)
        } finally {
            db.close()
        }
    }

    @Test
    fun `upgrade from v3 to v5 preserves legacy upload_tasks and creates v4 and v5 tables`() = runTest {
        val dbName = uniqueDbName("migrate_3_to_5")
        openRawDb(dbName, version = 3) { raw ->
            createLegacyUploadTasksTable(raw)
            insertLegacyUploadTask(raw, "v3_task", "from_v3.mp4")
        }

        val db = openMigratedRoomDb(dbName)
        try {
            val row = db.uploadDao().getUploadById("v3_task")
            assertNotNull(row)
            assertEquals("default", row!!.accountId)
            assertEquals("from_v3.mp4", row.fileName)

            val tables = tableNames(db)
            assertTrue("tg_accounts" in tables)
            assertTrue("bm_video_library" in tables)
            assertTrue("bm_video_playback" in tables)
            assertTrue("bm_video_folders" in tables)
            assertTrue(db.bmVideoDao().observeLibraryVideos().first().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun `upgrade from v4 to v5 preserves multi-account isolation and adds video tables`() = runTest {
        val dbName = uniqueDbName("migrate_4_to_5")
        openRawDb(dbName, version = 4) { raw ->
            // Create v4 tables using existing migration logic from an empty v3 schema
            raw.execSQL(
                """
                CREATE TABLE `bm_upload_tasks` (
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
                    `account_id` TEXT NOT NULL DEFAULT 'default',
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            raw.execSQL("CREATE INDEX IF NOT EXISTS `index_bm_upload_tasks_account_id_state` ON `bm_upload_tasks` (`account_id`, `state`)")
            raw.execSQL("CREATE INDEX IF NOT EXISTS `index_bm_upload_tasks_createdAtEpochMs` ON `bm_upload_tasks` (`createdAtEpochMs`)")

            // Explicit column list so column order after ALTER TABLE never shifts values
            raw.execSQL(
                """
                INSERT INTO `bm_upload_tasks` (
                    `id`, `account_id`, `pipeline`, `targetChatId`, `fileUri`, `fileName`, `mimeType`,
                    `totalBytes`, `uploadedBytes`, `chunkSizeBytes`, `speedBytesPerSec`,
                    `etaSeconds`, `state`, `attemptCount`, `isDryRun`, `errorMessage`,
                    `createdAtEpochMs`, `updatedAtEpochMs`
                ) VALUES
                    ('u_a', 'acct_a', 'TELEGRAM_TDLIB', '1', 'file://a', 'a.bin', 'application/octet-stream', 100, 50, 64, 10.0, 5, 'QUEUED', 0, 0, NULL, 100, 200),
                    ('u_b', 'acct_b', 'TELEGRAM_TDLIB', '2', 'file://b', 'b.bin', 'application/octet-stream', 200, 100, 64, 10.0, 10, 'COMPLETED', 1, 0, NULL, 150, 250)
                """.trimIndent()
            )

            raw.execSQL(
                """
                CREATE TABLE `tg_accounts` (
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
            raw.execSQL("CREATE INDEX IF NOT EXISTS `index_tg_accounts_tg_user_id` ON `tg_accounts` (`tg_user_id`)")
            raw.execSQL("CREATE INDEX IF NOT EXISTS `index_tg_accounts_is_active` ON `tg_accounts` (`is_active`)")
            raw.execSQL(
                """
                INSERT INTO `tg_accounts` (
                    `account_id`, `tg_user_id`, `display_name`, `phone_masked`, `username`,
                    `profile_photo_path`, `unread_total`, `is_active`, `last_synced_epoch_ms`
                ) VALUES
                    ('acct_a', 101, 'Alice', '+1***111', 'alice', NULL, 2, 1, 1000),
                    ('acct_b', 202, 'Bob', '+1***222', 'bob', NULL, 0, 0, 1000)
                """.trimIndent()
            )

            // Remaining v4 tables
            raw.execSQL(
                """
                CREATE TABLE `tg_users` (
                    `account_id` TEXT NOT NULL, `user_id` INTEGER NOT NULL, `first_name` TEXT NOT NULL,
                    `last_name` TEXT NOT NULL, `display_name` TEXT NOT NULL, `username` TEXT,
                    `phone_number` TEXT NOT NULL, `status_label` TEXT NOT NULL, `profile_photo_path` TEXT,
                    `is_contact` INTEGER NOT NULL, `is_mutual_contact` INTEGER NOT NULL, `is_bot` INTEGER NOT NULL,
                    `is_blocked` INTEGER NOT NULL, `updated_epoch_ms` INTEGER NOT NULL,
                    PRIMARY KEY(`account_id`, `user_id`),
                    FOREIGN KEY(`account_id`) REFERENCES `tg_accounts`(`account_id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            raw.execSQL("CREATE INDEX IF NOT EXISTS `index_tg_users_account_id` ON `tg_users` (`account_id`)")
            raw.execSQL("CREATE INDEX IF NOT EXISTS `index_tg_users_account_id_username` ON `tg_users` (`account_id`, `username`)")
            raw.execSQL("CREATE INDEX IF NOT EXISTS `index_tg_users_account_id_is_contact` ON `tg_users` (`account_id`, `is_contact`)")

            raw.execSQL(
                """
                CREATE TABLE `tg_chats` (
                    `account_id` TEXT NOT NULL, `chat_id` INTEGER NOT NULL, `chat_type` TEXT NOT NULL,
                    `title` TEXT NOT NULL, `subtitle` TEXT NOT NULL, `last_message_id` INTEGER,
                    `last_message_preview` TEXT NOT NULL, `last_message_date_sec` INTEGER NOT NULL,
                    `unread_count` INTEGER NOT NULL, `last_read_inbox_message_id` INTEGER NOT NULL,
                    `last_read_outbox_message_id` INTEGER NOT NULL, `is_pinned` INTEGER NOT NULL,
                    `is_archived` INTEGER NOT NULL, `is_muted` INTEGER NOT NULL, `is_secret` INTEGER NOT NULL,
                    `is_bot` INTEGER NOT NULL, `is_channel` INTEGER NOT NULL, `can_post_messages` INTEGER NOT NULL,
                    `private_peer_user_id` INTEGER, `order_rank` INTEGER NOT NULL, `updated_epoch_ms` INTEGER NOT NULL,
                    PRIMARY KEY(`account_id`, `chat_id`),
                    FOREIGN KEY(`account_id`) REFERENCES `tg_accounts`(`account_id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            raw.execSQL("CREATE INDEX IF NOT EXISTS `index_tg_chats_account_id_is_archived_is_pinned_order_rank` ON `tg_chats` (`account_id`, `is_archived`, `is_pinned`, `order_rank`)")

            raw.execSQL(
                """
                CREATE TABLE `tg_messages` (
                    `account_id` TEXT NOT NULL, `chat_id` INTEGER NOT NULL, `message_id` INTEGER NOT NULL,
                    `sender_user_id` INTEGER, `sender_name` TEXT NOT NULL, `is_outgoing` INTEGER NOT NULL,
                    `text_body` TEXT NOT NULL, `date_sec` INTEGER NOT NULL, `edit_date_sec` INTEGER NOT NULL,
                    `is_pinned` INTEGER NOT NULL, `send_state` TEXT NOT NULL, `send_error` TEXT,
                    `reply_to_message_id` INTEGER, `reply_to_sender` TEXT, `reply_to_snippet` TEXT,
                    `forward_from_label` TEXT, `media_kind` TEXT, `td_file_id` INTEGER,
                    `media_file_name` TEXT, `media_mime_type` TEXT, `media_size_bytes` INTEGER,
                    `local_file_path` TEXT, `reactions_json` TEXT NOT NULL,
                    PRIMARY KEY(`account_id`, `chat_id`, `message_id`),
                    FOREIGN KEY(`account_id`, `chat_id`) REFERENCES `tg_chats`(`account_id`, `chat_id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            raw.execSQL("CREATE INDEX IF NOT EXISTS `index_tg_messages_account_id_chat_id_date_sec` ON `tg_messages` (`account_id`, `chat_id`, `date_sec`)")
            raw.execSQL("CREATE INDEX IF NOT EXISTS `index_tg_messages_account_id_sender_user_id` ON `tg_messages` (`account_id`, `sender_user_id`)")

            raw.execSQL(
                """
                CREATE TABLE `bm_custom_chats` (
                    `custom_chat_id` TEXT NOT NULL, `title` TEXT NOT NULL, `chat_kind` TEXT NOT NULL,
                    `accent_token` TEXT NOT NULL, `linked_tg_account_id` TEXT, `linked_tg_chat_id` INTEGER,
                    `last_message_preview` TEXT NOT NULL, `is_pinned` INTEGER NOT NULL, `is_archived` INTEGER NOT NULL,
                    `is_encrypted_local` INTEGER NOT NULL, `created_epoch_ms` INTEGER NOT NULL, `updated_epoch_ms` INTEGER NOT NULL,
                    PRIMARY KEY(`custom_chat_id`)
                )
                """.trimIndent()
            )
            raw.execSQL("CREATE INDEX IF NOT EXISTS `index_bm_custom_chats_is_archived_is_pinned_updated_epoch_ms` ON `bm_custom_chats` (`is_archived`, `is_pinned`, `updated_epoch_ms`)")
            raw.execSQL("CREATE INDEX IF NOT EXISTS `index_bm_custom_chats_linked_tg_account_id_linked_tg_chat_id` ON `bm_custom_chats` (`linked_tg_account_id`, `linked_tg_chat_id`)")

            raw.execSQL(
                """
                CREATE TABLE `bm_custom_messages` (
                    `message_id` TEXT NOT NULL, `custom_chat_id` TEXT NOT NULL, `sender_label` TEXT NOT NULL,
                    `body_payload` TEXT NOT NULL, `attachment_uri` TEXT, `attachment_mime` TEXT,
                    `reply_to_message_id` TEXT, `is_starred` INTEGER NOT NULL, `is_encrypted` INTEGER NOT NULL,
                    `created_epoch_ms` INTEGER NOT NULL, `edited_epoch_ms` INTEGER,
                    PRIMARY KEY(`message_id`),
                    FOREIGN KEY(`custom_chat_id`) REFERENCES `bm_custom_chats`(`custom_chat_id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            raw.execSQL("CREATE INDEX IF NOT EXISTS `index_bm_custom_messages_custom_chat_id_created_epoch_ms` ON `bm_custom_messages` (`custom_chat_id`, `created_epoch_ms`)")

            raw.execSQL(
                """
                CREATE TABLE `bm_chat_folders` (
                    `folder_id` TEXT NOT NULL, `name` TEXT NOT NULL, `icon_key` TEXT NOT NULL,
                    `sort_order` INTEGER NOT NULL, `account_scope_id` TEXT, `created_epoch_ms` INTEGER NOT NULL,
                    PRIMARY KEY(`folder_id`)
                )
                """.trimIndent()
            )
            raw.execSQL("CREATE INDEX IF NOT EXISTS `index_bm_chat_folders_sort_order` ON `bm_chat_folders` (`sort_order`)")

            raw.execSQL(
                """
                CREATE TABLE `bm_folder_chat_refs` (
                    `ref_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `folder_id` TEXT NOT NULL,
                    `origin_system` TEXT NOT NULL, `tg_account_id` TEXT, `target_chat_id` TEXT NOT NULL,
                    `added_epoch_ms` INTEGER NOT NULL,
                    FOREIGN KEY(`folder_id`) REFERENCES `bm_chat_folders`(`folder_id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            raw.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_bm_folder_chat_refs_folder_id_origin_system_tg_account_id_target_chat_id` ON `bm_folder_chat_refs` (`folder_id`, `origin_system`, `tg_account_id`, `target_chat_id`)")
        }

        val db = openMigratedRoomDb(dbName)
        try {
            val acctAUploads = db.uploadDao().observeUploadsForAccount("acct_a").first()
            val acctBUploads = db.uploadDao().observeUploadsForAccount("acct_b").first()
            assertEquals(listOf("u_a"), acctAUploads.map { it.id })
            assertEquals(listOf("u_b"), acctBUploads.map { it.id })

            val accounts = db.tgCacheDao().observeAccounts().first()
            assertEquals(setOf("acct_a", "acct_b"), accounts.map { it.accountId }.toSet())
            assertTrue(db.bmVideoDao().observeLibraryVideos().first().isEmpty())
        } finally {
            db.close()
        }
    }
}
