package com.example.core.tdlib

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.tdlib.config.TdLibConfig
import com.example.core.tdlib.config.TdLibStorageLayout
import com.example.core.tdlib.database.RoomTelegramModeSecureStore
import com.example.core.tdlib.database.TelegramModeDatabase
import com.example.core.tdlib.database.entity.TdChatDraftEntity
import com.example.core.tdlib.security.EncryptedPayloadCodec
import com.example.core.tdlib.wrapper.TdLibClientTransportFactory
import com.example.core.tdlib.wrapper.TdLibCoroutineClient
import com.example.core.tdlib.wrapper.TdLibDraftRecord
import com.example.core.tdlib.wrapper.TdLibFileTransferRecord
import com.example.core.tdlib.wrapper.TdLibSessionManager
import com.example.core.tdlib.wrapper.TdLibSessionRecord
import com.example.core.tdlib.wrapper.TdLibSyncCursorRecord
import dev.g000sha256.tdl.dto.AuthorizationStateWaitPhoneNumber
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.io.path.createTempDirectory

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TelegramModeDatabaseTest {

    private lateinit var context: Context
    private lateinit var database: TelegramModeDatabase
    private lateinit var store: RoomTelegramModeSecureStore
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = TelegramModeDatabase.buildInMemory(context)
        val codec = EncryptedPayloadCodec(TestAesGcmCipher())
        store = RoomTelegramModeSecureStore(
            sessionDao = database.sessionDao(),
            syncCursorDao = database.syncCursorDao(),
            chatDraftDao = database.chatDraftDao(),
            fileTransferDao = database.fileTransferDao(),
            codec = codec
        )
        tempDir = createTempDirectory("tdlib_db_test").toFile()
    }

    @After
    fun tearDown() {
        database.close()
        tempDir.deleteRecursively()
    }

    @Test
    fun `sensitive session phone and draft text are stored encrypted and decrypted on read`() = runTest {
        store.upsertSession(sampleSession("default", "+8801712345678", isActive = true))
        store.upsertDraft(
            TdLibDraftRecord(
                accountId = "default",
                chatId = 42L,
                text = "Confidential unsent message",
                replyToMessageId = 99L,
                updatedAtEpochMs = 1000L
            )
        )

        val rawSession = database.sessionDao().getById("default")!!
        assertTrue(rawSession.encryptedPhone.startsWith(EncryptedPayloadCodec.PREFIX_V1))
        assertFalse(rawSession.encryptedPhone.contains("8801712345678"))

        val rawDraft = database.chatDraftDao().getDraft("default", 42L)!!
        assertTrue(rawDraft.encryptedText.startsWith(EncryptedPayloadCodec.PREFIX_V1))
        assertFalse(rawDraft.encryptedText.contains("Confidential"))

        assertEquals("+8801712345678", store.getSession("default")?.phoneNumber)
        assertEquals("Confidential unsent message", store.getDraft("default", 42L)?.text)

        database.chatDraftDao().upsert(
            TdChatDraftEntity(
                accountId = "default",
                chatId = 42L,
                encryptedText = "v1:corrupted-base64!!!",
                replyToMessageId = null,
                updatedAtEpochMs = 2000L
            )
        )
        assertEquals("", store.getDraft("default", 42L)?.text)
    }

    @Test
    fun `setActiveSession atomically switches active flag and delete cascades per account`() = runTest {
        store.upsertSession(sampleSession("acct_a", "+15550001111", isActive = true))
        store.upsertSession(sampleSession("acct_b", "+15550002222", isActive = false))

        store.upsertSyncCursor(TdLibSyncCursorRecord("acct_a", "MAIN", 10L, 1L, false, 100L))
        store.upsertSyncCursor(TdLibSyncCursorRecord("acct_b", "MAIN", 20L, 2L, true, 100L))
        store.upsertDraft(TdLibDraftRecord("acct_a", 1L, "draft a", null, 100L))
        store.upsertDraft(TdLibDraftRecord("acct_b", 2L, "draft b", null, 100L))
        store.upsertFileTransfer(
            TdLibFileTransferRecord("acct_a", 7, "rem_a", "/tmp/a", 100, 50, 0, "DOWNLOADING", "video/mp4", 100L)
        )
        store.upsertFileTransfer(
            TdLibFileTransferRecord("acct_b", 8, "rem_b", "/tmp/b", 200, 200, 0, "COMPLETED", "image/jpeg", 100L)
        )

        store.setActiveSession("acct_b", 500L)
        val sessions = store.observeSessions().first()
        assertEquals(1, sessions.count { it.isActive })
        assertEquals("acct_b", store.observeActiveSession().first()?.accountId)

        store.deleteSession("acct_a")

        assertNull(store.getSession("acct_a"))
        assertTrue(store.observeSyncCursors("acct_a").first().isEmpty())
        assertTrue(store.observeDrafts("acct_a").first().isEmpty())
        assertTrue(store.observeFileTransfers("acct_a").first().isEmpty())

        assertEquals(1, store.observeSyncCursors("acct_b").first().size)
        assertEquals("draft b", store.getDraft("acct_b", 2L)?.text)
        assertEquals(1, store.observeFileTransfersByStatus("acct_b", "COMPLETED").first().size)
    }

    @Test
    fun `sessionManager logOutAndWipe logs out active account and cleans store, key, and dirs`() = runTest {
        val transport = FakeTdLibClientTransport().apply {
            initialAuthState = AuthorizationStateWaitPhoneNumber()
        }
        val layout = TdLibStorageLayout(tempDir)
        val keyStore = FakeTdLibKeyStore()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val client = TdLibCoroutineClient(
            nativeBridge = FakeTdLibNativeBridge(shouldLoad = true),
            transportFactory = TdLibClientTransportFactory { transport },
            storageLayout = layout,
            keyStore = keyStore,
            scope = scope
        )
        val manager = TdLibSessionManager(client, layout, keyStore, store)

        val config = TdLibConfig(apiId = 123456, apiHash = "0123456789abcdef0123456789abcdef")
        store.upsertSession(sampleSession("acct_keep", "+15559990000", isActive = false))
        val keepDirs = layout.ensureDirectories("acct_keep")
        File(keepDirs.databaseDir, "keep.bin").writeText("ok")
        keyStore.getOrCreateKey("acct_keep")

        manager.startSession(config, accountId = "acct_drop")
        val dropDirs = layout.resolve("acct_drop")
        File(dropDirs.databaseDir, "drop.bin").writeText("bye")
        keyStore.getOrCreateKey("acct_drop")

        manager.logOutAndWipe("acct_drop")

        assertEquals(1, transport.logOutCount)
        assertEquals(1, transport.closeCount)
        assertNull(store.getSession("acct_drop"))
        assertTrue("acct_drop" in keyStore.clearedAccounts)
        assertFalse(dropDirs.databaseDir.parentFile!!.exists())

        assertEquals("+15559990000", store.getSession("acct_keep")?.phoneNumber)
        assertTrue(File(keepDirs.databaseDir, "keep.bin").exists())
        assertTrue(keyStore.keys.containsKey("acct_keep"))
        scope.cancel()
    }

    @Test
    fun `wipeFiles removes database file and sqlite sidecars`() {
        val suffixes = listOf("", "-wal", "-shm", "-journal")
        val files = suffixes.map { suffix ->
            context.getDatabasePath("${TelegramModeDatabase.DATABASE_NAME}$suffix").apply {
                parentFile?.mkdirs()
                writeText("stub")
            }
        }
        assertTrue(files.all { it.exists() })

        assertTrue(TelegramModeDatabase.wipeFiles(context))
        assertTrue(files.none { it.exists() })
    }

    private fun sampleSession(accountId: String, phone: String, isActive: Boolean) = TdLibSessionRecord(
        accountId = accountId,
        tdUserId = if (accountId == "acct_a") 101L else 202L,
        phoneNumber = phone,
        displayName = "User $accountId",
        username = accountId,
        authState = "Ready",
        dbDirName = accountId,
        isActive = isActive,
        createdAtEpochMs = 100L,
        updatedAtEpochMs = 100L
    )
}
