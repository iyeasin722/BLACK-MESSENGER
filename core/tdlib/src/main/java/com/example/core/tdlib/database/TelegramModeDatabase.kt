package com.example.core.tdlib.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.core.tdlib.database.dao.TdChatDraftDao
import com.example.core.tdlib.database.dao.TdFileTransferDao
import com.example.core.tdlib.database.dao.TdSessionDao
import com.example.core.tdlib.database.dao.TdSyncCursorDao
import com.example.core.tdlib.database.entity.TdChatDraftEntity
import com.example.core.tdlib.database.entity.TdFileTransferEntity
import com.example.core.tdlib.database.entity.TdSessionEntity
import com.example.core.tdlib.database.entity.TdSyncCursorEntity

/**
 * Dedicated, isolated Room database for Telegram Mode metadata (sessions, sync cursors,
 * encrypted message drafts, and file transfer tracking).
 *
 * Kept separate from `BlackMessengerDatabase` so Telegram Mode local state can be migrated,
 * excluded from backups, and wiped independently without disturbing BLACK Mode tables.
 * Sensitive columns (`encrypted_phone`, `encrypted_text`) are encrypted at the application
 * layer via `EncryptedPayloadCodec` (Android Keystore AES-256-GCM) before insertion.
 */
@Database(
    entities = [
        TdSessionEntity::class,
        TdSyncCursorEntity::class,
        TdChatDraftEntity::class,
        TdFileTransferEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class TelegramModeDatabase : RoomDatabase() {
    abstract fun sessionDao(): TdSessionDao
    abstract fun syncCursorDao(): TdSyncCursorDao
    abstract fun chatDraftDao(): TdChatDraftDao
    abstract fun fileTransferDao(): TdFileTransferDao

    companion object {
        const val DATABASE_NAME = "telegram_mode_secure.db"

        fun build(context: Context): TelegramModeDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                TelegramModeDatabase::class.java,
                DATABASE_NAME
            )
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .addCallback(ForeignKeysCallback)
                .build()

        fun buildInMemory(context: Context): TelegramModeDatabase =
            Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                TelegramModeDatabase::class.java
            )
                .addCallback(ForeignKeysCallback)
                .allowMainThreadQueries()
                .build()

        /**
         * Removes the database file along with its SQLite WAL, SHM, and journal sidecars.
         */
        fun wipeFiles(context: Context): Boolean {
            val suffixes = listOf("", "-wal", "-shm", "-journal")
            var allDeleted = true
            for (suffix in suffixes) {
                val file = context.applicationContext.getDatabasePath("$DATABASE_NAME$suffix")
                if (file.exists() && !file.delete()) {
                    allDeleted = false
                }
            }
            return allDeleted
        }

        private object ForeignKeysCallback : Callback() {
            override fun onOpen(db: SupportSQLiteDatabase) {
                super.onOpen(db)
                if (!db.inTransaction()) {
                    db.setForeignKeyConstraintsEnabled(true)
                }
            }
        }
    }
}
