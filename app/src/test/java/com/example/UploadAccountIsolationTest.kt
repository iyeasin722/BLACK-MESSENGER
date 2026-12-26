package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import com.example.core.data.local.BlackMessengerDatabase
import com.example.core.data.local.UploadTaskEntity
import com.example.core.security.InMemoryMultiAccountStore
import com.example.tdlib.TelegramRepository
import com.example.upload.UploadEngine
import com.example.upload.UploadPipeline
import com.example.upload.UploadState
import dev.g000sha256.tdl.dto.AuthorizationStateReady
import dev.g000sha256.tdl.dto.AuthorizationStateWaitTdlibParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class UploadAccountIsolationTest {

    private lateinit var db: BlackMessengerDatabase
    private lateinit var workManager: WorkManager

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(context, BlackMessengerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        runCatching {
            WorkManager.initialize(context, Configuration.Builder().build())
        }
        workManager = WorkManager.getInstance(context)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun makeTask(
        id: String,
        accountId: String,
        state: UploadState,
        fileUri: String = "memory://$id"
    ) = UploadTaskEntity(
        id = id,
        accountId = accountId,
        pipeline = UploadPipeline.TELEGRAM_TDLIB.name,
        targetChatId = "10",
        fileUri = fileUri,
        fileName = "$id.bin",
        mimeType = "application/octet-stream",
        totalBytes = 1024L,
        uploadedBytes = 0L,
        chunkSizeBytes = 512 * 1024,
        speedBytesPerSec = 0.0,
        etaSeconds = 0L,
        state = state.name,
        attemptCount = 0,
        isDryRun = false,
        errorMessage = null,
        createdAtEpochMs = System.currentTimeMillis(),
        updatedAtEpochMs = System.currentTimeMillis()
    )

    @Test
    fun `upload flow and worker queue isolate tasks strictly per active account and auth state`() = runTest {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val driver1 = FakeTdLibSessionDriver().apply {
            meUser = TdLibTestFactories.makeUser(101L, "Acct", "One", "acct1", "8801711111111")
        }
        val driver2 = FakeTdLibSessionDriver().apply {
            meUser = TdLibTestFactories.makeUser(202L, "Acct", "Two", "acct2", "8801822222222")
        }
        val queue = ArrayDeque(listOf(driver1, driver2))
        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val env = FakeTdLibEnvironmentProvider()
        val staging = FakeTelegramMediaStaging()
        val repoScope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = TelegramRepository.createForTest(
            environment = env,
            driverFactory = FakeTdLibSessionDriverFactory { queue.removeFirst() },
            encryptionKeyProvider = keyProvider,
            mediaStaging = staging,
            scope = repoScope,
            accountStore = InMemoryMultiAccountStore(keyProvider)
        )

        val engine = UploadEngine(
            context = context,
            uploadDao = db.uploadDao(),
            workManager = workManager,
            telegramRepository = repo,
            mediaStaging = staging,
            tdLibEnvironment = env
        )

        try {
            repo.initializeClient()
            val acct1 = repo.activeAccountId.value

            val taskAcct1Queued = makeTask("t1_queued", acct1, UploadState.QUEUED)
            val taskAcct1Done = makeTask("t1_done", acct1, UploadState.COMPLETED)
            db.uploadDao().upsertUpload(taskAcct1Queued)
            db.uploadDao().upsertUpload(taskAcct1Done)

            // Before auth is Ready, worker must not execute queued tasks.
            engine.processPendingQueueFromWorker()
            assertNotNull(db.uploadDao().getUploadById("t1_queued"))

            // Authenticate Account 1
            driver1.emitAuthState(AuthorizationStateWaitTdlibParameters())
            driver1.emitAuthState(AuthorizationStateReady())
            assertEquals(setOf("t1_queued", "t1_done"), engine.uploadsFlow.first().map { it.id }.toSet())

            // Add Account 2 and switch active account to Account 2
            assertTrue(repo.startAddAccount().isSuccess)
            val acct2 = repo.activeAccountId.value
            val taskAcct2Queued = makeTask("t2_queued", acct2, UploadState.QUEUED)
            val taskAcct2Done = makeTask("t2_done", acct2, UploadState.COMPLETED)
            db.uploadDao().upsertUpload(taskAcct2Queued)
            db.uploadDao().upsertUpload(taskAcct2Done)

            driver2.emitAuthState(AuthorizationStateWaitTdlibParameters())
            driver2.emitAuthState(AuthorizationStateReady())

            // Account 2 must ONLY observe Account 2 uploads.
            assertEquals(setOf("t2_queued", "t2_done"), engine.uploadsFlow.first().map { it.id }.toSet())

            // Account 2 worker run processes ONLY Account 2's memory:// task and leaves Account 1's untouched.
            engine.processPendingQueueFromWorker()
            assertNull(db.uploadDao().getUploadById("t2_queued"))
            assertNotNull(db.uploadDao().getUploadById("t1_queued"))

            // clearFinishedForAccount removes only Account 2's completed row, preserving Account 1's.
            db.uploadDao().clearFinishedUploadsForAccount(acct2)
            assertNull(db.uploadDao().getUploadById("t2_done"))
            assertNotNull(db.uploadDao().getUploadById("t1_done"))
            yield()
        } finally {
            repoScope.cancel()
        }
    }
}
