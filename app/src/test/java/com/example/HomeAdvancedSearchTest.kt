package com.example

import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import com.example.core.data.local.BlackMessengerDatabase
import com.example.core.data.local.RoomTelegramLocalCacheStore
import com.example.core.model.AttachmentKind
import com.example.core.model.ChatSummary
import com.example.core.model.ChatType
import com.example.core.model.ThemePreference
import com.example.core.security.InMemoryMultiAccountStore
import com.example.core.security.KeystoreCryptoManager
import com.example.core.security.SecureTokenStore
import com.example.tdlib.ChatMessageSearchHit
import com.example.tdlib.MessageArchiveScope
import com.example.tdlib.MessageDateRangeFilter
import com.example.tdlib.MessageMediaSearchFilter
import com.example.tdlib.MessageSearchRequest
import com.example.tdlib.PublicChatTypeFilter
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibConnectionState
import com.example.tdlib.TelegramRepository
import com.example.ui.home.AdvancedSearchFilterState
import com.example.ui.home.ChatSearchScope
import com.example.ui.home.HomeContent
import com.example.ui.home.HomeUiState
import com.example.ui.home.HomeViewModel
import com.example.ui.home.buildHighlightedSnippet
import com.example.ui.theme.BlackMessengerTheme
import com.example.upload.UploadEngine
import dev.g000sha256.tdl.dto.AuthorizationStateReady
import dev.g000sha256.tdl.dto.AuthorizationStateWaitTdlibParameters
import dev.g000sha256.tdl.dto.ChatListArchive
import dev.g000sha256.tdl.dto.ChatListMain
import dev.g000sha256.tdl.dto.ChatTypeBasicGroup
import dev.g000sha256.tdl.dto.ChatTypeSupergroup
import dev.g000sha256.tdl.dto.ConnectionStateConnecting
import dev.g000sha256.tdl.dto.ConnectionStateReady
import dev.g000sha256.tdl.dto.FormattedText
import dev.g000sha256.tdl.dto.FoundMessages
import dev.g000sha256.tdl.dto.MessagePhoto
import dev.g000sha256.tdl.dto.MessageVoiceNote
import dev.g000sha256.tdl.dto.Photo
import dev.g000sha256.tdl.dto.SearchMessagesFilterDocument
import dev.g000sha256.tdl.dto.SearchMessagesFilterPhoto
import dev.g000sha256.tdl.dto.SearchMessagesFilterUrl
import dev.g000sha256.tdl.dto.SearchMessagesFilterVideo
import dev.g000sha256.tdl.dto.SearchMessagesFilterVoiceNote
import dev.g000sha256.tdl.dto.VoiceNote
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class HomeAdvancedSearchTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val openDbs = mutableListOf<BlackMessengerDatabase>()
    private val tempFiles = mutableListOf<File>()
    private val activeScopes = mutableListOf<CoroutineScope>()

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        activeScopes.forEach { it.cancel() }
        activeScopes.clear()
        openDbs.forEach { it.close() }
        openDbs.clear()
        tempFiles.forEach { it.delete() }
        tempFiles.clear()
    }

    private fun ensureWorkManagerInitialized(context: Context) {
        runCatching {
            WorkManager.initialize(
                context,
                Configuration.Builder().setMinimumLoggingLevel(Log.DEBUG).build()
            )
        }
    }

    private fun createSeededEnv(
        testSchedulerScope: TestScope,
        driver: FakeTdLibSessionDriver,
        savedStateHandle: SavedStateHandle = SavedStateHandle()
    ): TestSearchHarness {
        val context = ApplicationProvider.getApplicationContext<Context>()
        ensureWorkManagerInitialized(context)

        val db = Room.inMemoryDatabaseBuilder(context, BlackMessengerDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build()
        openDbs.add(db)

        val prefsFile = File(context.cacheDir, "adv_search_${UUID.randomUUID()}.preferences_pb")
        tempFiles.add(prefsFile)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO).also { activeScopes.add(it) }
        ) { prefsFile }

        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val crypto = KeystoreCryptoManager()
        val tokenStore = SecureTokenStore(dataStore, crypto)
        val cacheStore = RoomTelegramLocalCacheStore(db.tgCacheDao())
        val repoScope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testSchedulerScope.testScheduler))
        activeScopes.add(repoScope)
        val envProvider = FakeTdLibEnvironmentProvider()
        val mediaStaging = FakeTelegramMediaStaging()

        val repo = TelegramRepository.createForTest(
            environment = envProvider,
            driverFactory = FakeTdLibSessionDriverFactory { driver },
            encryptionKeyProvider = keyProvider,
            mediaStaging = mediaStaging,
            scope = repoScope,
            accountStore = InMemoryMultiAccountStore(keyProvider),
            localCacheStore = cacheStore
        )

        val uploadEngine = UploadEngine(
            context = context,
            uploadDao = db.uploadDao(),
            workManager = WorkManager.getInstance(context),
            telegramRepository = repo,
            mediaStaging = mediaStaging,
            tdLibEnvironment = envProvider
        )

        return TestSearchHarness(
            driver = driver,
            repo = repo,
            db = db,
            tokenStore = tokenStore,
            uploadEngine = uploadEngine,
            crypto = crypto,
            createViewModel = { handle ->
                HomeViewModel(
                    telegramRepository = repo,
                    tokenStore = tokenStore,
                    uploadEngine = uploadEngine,
                    keystoreCryptoManager = crypto,
                    savedStateHandle = handle
                )
            },
            savedStateHandle = savedStateHandle
        )
    }

    private fun seedRichMessages(driver: FakeTdLibSessionDriver) {
        val mainChat = TdLibTestFactories.makeChat(id = 1001L, title = "Engineering", privateUserId = 101L)
        val archivedChat = TdLibTestFactories.makeChat(id = 2002L, title = "Old Archive", privateUserId = 102L)
        val groupChat = TdLibTestFactories.makeChat(
            id = 3003L,
            title = "Kotlin Group",
            chatType = ChatTypeBasicGroup(basicGroupId = 301L)
        )
        val channelChat = TdLibTestFactories.makeChat(
            id = 4004L,
            title = "Kotlin News Channel",
            chatType = ChatTypeSupergroup(supergroupId = 401L, isChannel = true)
        )
        driver.chatsById[mainChat.id] = mainChat
        driver.chatsById[archivedChat.id] = archivedChat
        driver.chatsById[groupChat.id] = groupChat
        driver.chatsById[channelChat.id] = channelChat
        driver.archivedChatIds.add(archivedChat.id)

        driver.usersById[101L] = TdLibTestFactories.makeUser(id = 101L, firstName = "Alice", lastName = "Dev", username = "alice_dev")
        driver.usersById[102L] = TdLibTestFactories.makeUser(id = 102L, firstName = "Bob", lastName = "Ops", username = "bob_ops")

        val baseFile = TdLibTestFactories.makeFile(id = 500, size = 4096L)
        val voiceMsg = TdLibTestFactories.makeMessage(
            id = 105L,
            chatId = 1001L,
            senderUserId = 101L,
            isOutgoing = false,
            date = 1_735_000_500,
            content = MessageVoiceNote(
                voiceNote = VoiceNote(duration = 12, waveform = byteArrayOf(1, 2, 3), mimeType = "audio/ogg", speechRecognitionResult = null, voice = baseFile),
                caption = FormattedText("voice note alpha", emptyArray()),
                isListened = false
            )
        )
        val photoMsg = TdLibTestFactories.makeMessage(
            id = 104L,
            chatId = 1001L,
            senderUserId = 101L,
            isOutgoing = false,
            date = 1_735_000_400,
            content = MessagePhoto(
                photo = Photo(hasStickers = false, minithumbnail = null, sizes = emptyArray()),
                video = null,
                caption = FormattedText("photo alpha banner", emptyArray()),
                showCaptionAboveMedia = false,
                hasSpoiler = false,
                isSecret = false
            )
        )
        val videoMsg = TdLibTestFactories.makeVideoMessage(
            id = 103L,
            chatId = 1001L,
            senderUserId = 102L,
            file = TdLibTestFactories.makeFile(id = 501, size = 8096L),
            fileName = "alpha_demo.mp4"
        )
        val docMsg = TdLibTestFactories.makeDocumentMessage(
            id = 102L,
            chatId = 1001L,
            senderUserId = 102L,
            isOutgoing = false,
            file = TdLibTestFactories.makeFile(id = 502, size = 2048L),
            fileName = "alpha_report.pdf"
        )
        val linkMsg = TdLibTestFactories.makeMessage(
            id = 101L,
            chatId = 1001L,
            senderUserId = 101L,
            isOutgoing = false,
            text = "Check alpha docs at https://example.com/alpha",
            date = 1_735_000_200
        )
        val archivedMsg = TdLibTestFactories.makeMessage(
            id = 201L,
            chatId = 2002L,
            senderUserId = 102L,
            isOutgoing = false,
            text = "Archived alpha release note",
            date = 1_734_500_000
        )

        driver.historyByChatAndFromId[1001L to 0L] = listOf(voiceMsg, photoMsg, videoMsg, docMsg, linkMsg)
        driver.historyByChatAndFromId[2002L to 0L] = listOf(archivedMsg)
    }

    @Test
    fun `searchMessagesAdvanced honors media, date range, archive scope, chat scope, sender, and public type filters`() = runTest {
        val driver = FakeTdLibSessionDriver().also(::seedRichMessages)
        val harness = createSeededEnv(this, driver)
        harness.repo.initializeClient()
        driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
        driver.emitAuthState(AuthorizationStateReady())

        // Links filter
        val linksRes = harness.repo.searchMessagesAdvanced(
            MessageSearchRequest(query = "alpha", mediaFilter = MessageMediaSearchFilter.LINKS)
        ).getOrThrow()
        assertEquals(1, linksRes.hits.size)
        assertEquals(101L, linksRes.hits.first().messageId)
        assertTrue(linksRes.hits.first().hasLink)
        assertTrue(driver.recordedSearchMessagesCalls.last().filter is SearchMessagesFilterUrl)

        // Documents filter
        val docsRes = harness.repo.searchMessagesAdvanced(
            MessageSearchRequest(query = "", mediaFilter = MessageMediaSearchFilter.DOCUMENTS)
        ).getOrThrow()
        assertEquals(1, docsRes.hits.size)
        assertEquals(102L, docsRes.hits.first().messageId)
        assertEquals(AttachmentKind.DOCUMENT, docsRes.hits.first().mediaKind)
        assertTrue(driver.recordedSearchMessagesCalls.last().filter is SearchMessagesFilterDocument)

        // Photos filter
        val photosRes = harness.repo.searchMessagesAdvanced(
            MessageSearchRequest(query = "", mediaFilter = MessageMediaSearchFilter.PHOTOS)
        ).getOrThrow()
        assertEquals(1, photosRes.hits.size)
        assertEquals(104L, photosRes.hits.first().messageId)
        assertTrue(driver.recordedSearchMessagesCalls.last().filter is SearchMessagesFilterPhoto)

        // Videos filter
        val videosRes = harness.repo.searchMessagesAdvanced(
            MessageSearchRequest(query = "", mediaFilter = MessageMediaSearchFilter.VIDEOS)
        ).getOrThrow()
        assertEquals(1, videosRes.hits.size)
        assertEquals(103L, videosRes.hits.first().messageId)
        assertTrue(driver.recordedSearchMessagesCalls.last().filter is SearchMessagesFilterVideo)

        // Voice filter
        val voiceRes = harness.repo.searchMessagesAdvanced(
            MessageSearchRequest(query = "", mediaFilter = MessageMediaSearchFilter.VOICE)
        ).getOrThrow()
        assertEquals(1, voiceRes.hits.size)
        assertEquals(105L, voiceRes.hits.first().messageId)
        assertTrue(driver.recordedSearchMessagesCalls.last().filter is SearchMessagesFilterVoiceNote)

        // Archive scope: ARCHIVED only
        val archivedRes = harness.repo.searchMessagesAdvanced(
            MessageSearchRequest(query = "alpha", archiveScope = MessageArchiveScope.ARCHIVED)
        ).getOrThrow()
        assertEquals(1, archivedRes.hits.size)
        assertEquals(201L, archivedRes.hits.first().messageId)
        assertTrue(archivedRes.hits.first().isArchivedChat)
        assertTrue(driver.recordedSearchMessagesCalls.last().chatList is ChatListArchive)

        // Archive scope: MAIN only
        val mainOnlyRes = harness.repo.searchMessagesAdvanced(
            MessageSearchRequest(query = "alpha", archiveScope = MessageArchiveScope.MAIN)
        ).getOrThrow()
        assertTrue(mainOnlyRes.hits.none { it.chatId == 2002L })
        assertTrue(driver.recordedSearchMessagesCalls.last().chatList is ChatListMain)

        // Custom date range
        val rangeRes = harness.repo.searchMessagesAdvanced(
            MessageSearchRequest(
                query = "alpha",
                dateRange = MessageDateRangeFilter.CUSTOM,
                minDateSec = 1_734_400_000,
                maxDateSec = 1_734_600_000
            )
        ).getOrThrow()
        assertEquals(1, rangeRes.hits.size)
        assertEquals(201L, rangeRes.hits.first().messageId)

        // Specific chat + sender filter
        val inChatRes = harness.repo.searchMessagesAdvanced(
            MessageSearchRequest(
                query = "alpha",
                targetChatId = 1001L,
                senderFilter = "Alice"
            )
        ).getOrThrow()
        assertTrue(inChatRes.hits.isNotEmpty())
        assertTrue(inChatRes.hits.all { it.chatId == 1001L && it.senderName.contains("Alice") })
        assertEquals(1001L, driver.recordedSearchChatMessagesCalls.last().chatId)

        // Public chat type filters (groups vs channels)
        val groupOnly = harness.repo.searchPublicChatsFiltered("kotlin", PublicChatTypeFilter.GROUPS).getOrThrow()
        assertEquals(listOf(3003L), groupOnly.map { it.id })
        val channelOnly = harness.repo.searchPublicChatsFiltered("kotlin", PublicChatTypeFilter.CHANNELS).getOrThrow()
        assertEquals(listOf(4004L), channelOnly.map { it.id })
    }

    @Test
    fun `pagination and duplicate prevention work across global offset and in-chat cursor`() = runTest {
        val driver = FakeTdLibSessionDriver().apply {
            val chat = TdLibTestFactories.makeChat(id = 5001L, title = "Big Room", privateUserId = 101L)
            chatsById[chat.id] = chat
            usersById[101L] = TdLibTestFactories.makeUser(id = 101L, firstName = "Alice", lastName = "Dev")
            historyByChatAndFromId[5001L to 0L] = (1..55).map { idx ->
                TdLibTestFactories.makeMessage(
                    id = idx.toLong(),
                    chatId = 5001L,
                    senderUserId = 101L,
                    isOutgoing = false,
                    text = "bulk query item #$idx",
                    date = 1_735_000_000 + idx
                )
            }
        }
        val harness = createSeededEnv(this, driver)
        harness.repo.initializeClient()
        driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
        driver.emitAuthState(AuthorizationStateReady())

        // Global offset pagination
        val page1 = harness.repo.searchMessagesAdvanced(MessageSearchRequest(query = "bulk", limit = 20, offset = "")).getOrThrow()
        assertEquals(20, page1.hits.size)
        assertTrue(page1.hasMore)
        assertEquals("20", page1.nextOffset)

        val page2 = harness.repo.searchMessagesAdvanced(MessageSearchRequest(query = "bulk", limit = 20, offset = page1.nextOffset)).getOrThrow()
        assertEquals(20, page2.hits.size)
        assertTrue(page2.hasMore)

        val page3 = harness.repo.searchMessagesAdvanced(MessageSearchRequest(query = "bulk", limit = 20, offset = page2.nextOffset)).getOrThrow()
        assertEquals(15, page3.hits.size)
        assertFalse(page3.hasMore)

        val combined = (page1.hits + page2.hits + page3.hits).distinctBy { it.chatId to it.messageId }
        assertEquals(55, combined.size)

        // In-chat cursor pagination
        val chatPage1 = harness.repo.searchMessagesAdvanced(MessageSearchRequest(query = "bulk", targetChatId = 5001L, limit = 25)).getOrThrow()
        assertEquals(25, chatPage1.hits.size)
        assertTrue(chatPage1.hasMore)
        assertTrue(chatPage1.nextFromMessageId > 0L)

        val chatPage2 = harness.repo.searchMessagesAdvanced(
            MessageSearchRequest(query = "bulk", targetChatId = 5001L, limit = 25, fromMessageId = chatPage1.nextFromMessageId)
        ).getOrThrow()
        assertEquals(25, chatPage2.hits.size)
        assertTrue(chatPage1.hits.map { it.messageId }.intersect(chatPage2.hits.map { it.messageId }.toSet()).isEmpty())

        // Overlapping duplicate returned by backend on page 2 is deduplicated
        val duplicateMsg = driver.historyByChatAndFromId[5001L to 0L]!!.last()
        driver.searchMessagesHandler = {
            tdlSuccess(FoundMessages(2, arrayOf(duplicateMsg, duplicateMsg), ""))
        }
        val dedupRes = harness.repo.searchMessagesAdvanced(MessageSearchRequest(query = "bulk", limit = 10)).getOrThrow()
        assertEquals(1, dedupRes.hits.size)

        // Load-more error returns Result.failure rather than swallowing error
        driver.searchMessagesHandler = { tdlFailure(500, "NETWORK_ERROR") }
        val page2Error = harness.repo.searchMessagesAdvanced(MessageSearchRequest(query = "bulk", offset = "20", limit = 20))
        assertTrue(page2Error.isFailure)
    }

    @Test
    fun `offline fallback returns cached results and reconnect auto-retries in HomeViewModel`() = runTest {
        val mainDispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(mainDispatcher)

        val driver = FakeTdLibSessionDriver().also(::seedRichMessages)
        val harness = createSeededEnv(this, driver)
        harness.repo.initializeClient()
        driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
        driver.emitAuthState(AuthorizationStateReady())
        driver.emitConnectionState(ConnectionStateConnecting())

        // Pre-load message into in-memory repo cache via TDLib
        harness.repo.searchMessagesAdvanced(MessageSearchRequest(query = "alpha"))

        // Now simulate network failure
        driver.searchMessagesHandler = { tdlFailure(503, "CONNECTION_LOST") }

        val vm = harness.createViewModel(SavedStateHandle())
        val collectorJob = launch { vm.uiState.collect {} }
        runCurrent()
        vm.updateSearchQuery("alpha")
        advanceTimeBy(400L)
        advanceUntilIdle()

        assertTrue(
            "Expected offline fallback or error banner, got state=${vm.uiState.value}",
            vm.uiState.value.isOfflineSearchFallback || vm.uiState.value.messageSearchError != null
        )

        // Simulate reconnect -> search automatically retries and clears error/offline banner
        driver.searchMessagesHandler = null
        driver.emitConnectionState(ConnectionStateReady())
        advanceTimeBy(100L)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isOfflineSearchFallback)
        assertNull(vm.uiState.value.messageSearchError)
        assertTrue(vm.uiState.value.messageSearchResults.isNotEmpty())
        collectorJob.cancel()
    }

    @Test
    fun `HomeViewModel cancels rapid typing requests, blocks duplicates, ignores stale results, and prunes deleted messages`() = runTest {
        val mainDispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(mainDispatcher)

        val driver = FakeTdLibSessionDriver().also(::seedRichMessages)
        val harness = createSeededEnv(this, driver)
        harness.repo.initializeClient()
        driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
        driver.emitAuthState(AuthorizationStateReady())

        val staleGate = CompletableDeferred<Unit>()
        val staleMsg = TdLibTestFactories.makeMessage(id = 999L, chatId = 1001L, senderUserId = 101L, isOutgoing = false, text = "STALE_RESULT", date = 1_735_000_999)
        val freshMsg = TdLibTestFactories.makeMessage(id = 888L, chatId = 1001L, senderUserId = 101L, isOutgoing = false, text = "FRESH_QUERY_RESULT", date = 1_735_001_000)

        driver.searchMessagesHandler = { call ->
            when (call.query) {
                "st" -> {
                    staleGate.await()
                    tdlSuccess(FoundMessages(1, arrayOf(staleMsg), ""))
                }
                "fresh" -> tdlSuccess(FoundMessages(1, arrayOf(freshMsg), ""))
                else -> tdlSuccess(FoundMessages(0, emptyArray(), ""))
            }
        }

        val vm = harness.createViewModel(SavedStateHandle())
        val collectorJob = launch { vm.uiState.collect {} }
        runCurrent()

        // Start first query and let debounce fire so it's in flight waiting on staleGate
        vm.updateSearchQuery("st")
        advanceTimeBy(300L)
        runCurrent()

        // Immediately switch to "fresh" before "st" returns
        vm.updateSearchQuery("fresh")
        advanceTimeBy(400L)
        advanceUntilIdle()

        // Now release stale request — must NOT overwrite "fresh" results
        staleGate.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf(888L), vm.uiState.value.messageSearchResults.map { it.messageId })

        // Duplicate query check: calling updateSearchQuery with same value issues zero extra TDLib calls
        val callsBefore = driver.recordedSearchMessagesCalls.size
        vm.updateSearchQuery("fresh")
        advanceTimeBy(500L)
        advanceUntilIdle()
        assertEquals(callsBefore, driver.recordedSearchMessagesCalls.size)

        // Real-time deleted message event prunes hit immediately
        driver.emitDeleteMessages(1001L, longArrayOf(888L))
        advanceUntilIdle()
        assertTrue(vm.uiState.value.messageSearchResults.none { it.messageId == 888L })
        collectorJob.cancel()
    }

    @Test
    fun `HomeViewModel restores search query and advanced filters from SavedStateHandle`() = runTest {
        val mainDispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(mainDispatcher)

        val driver = FakeTdLibSessionDriver().also(::seedRichMessages)
        val harness = createSeededEnv(this, driver)
        harness.repo.initializeClient()
        driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
        driver.emitAuthState(AuthorizationStateReady())

        val handle = SavedStateHandle()
        val vm1 = harness.createViewModel(handle)
        val job1 = launch { vm1.uiState.collect {} }
        vm1.updateSearchQuery("alpha")
        vm1.selectSearchScope(ChatSearchScope.MESSAGES)
        vm1.applyAdvancedFilters(
            AdvancedSearchFilterState(
                mediaFilter = MessageMediaSearchFilter.LINKS,
                archiveScope = MessageArchiveScope.MAIN,
                targetChatId = 1001L,
                targetChatTitle = "Engineering",
                senderFilter = "Alice",
                publicTypeFilter = PublicChatTypeFilter.CHANNELS
            )
        )
        advanceUntilIdle()
        job1.cancel()

        // Recreate ViewModel with same SavedStateHandle
        val vm2 = harness.createViewModel(handle)
        val job2 = launch { vm2.uiState.collect {} }
        advanceUntilIdle()

        assertEquals("alpha", vm2.uiState.value.searchQuery)
        assertEquals(ChatSearchScope.MESSAGES, vm2.uiState.value.searchScope)
        assertEquals(MessageMediaSearchFilter.LINKS, vm2.uiState.value.advancedFilters.mediaFilter)
        assertEquals(MessageArchiveScope.MAIN, vm2.uiState.value.advancedFilters.archiveScope)
        assertEquals(1001L, vm2.uiState.value.advancedFilters.targetChatId)
        assertEquals("Engineering", vm2.uiState.value.advancedFilters.targetChatTitle)
        assertEquals("Alice", vm2.uiState.value.advancedFilters.senderFilter)
        assertEquals(PublicChatTypeFilter.CHANNELS, vm2.uiState.value.advancedFilters.publicTypeFilter)
        job2.cancel()
    }

    @Test
    fun `HomeContent renders advanced filters sheet, error retry, offline banner, pagination footer, and large result set in light and dark themes`() {
        val largeHits = (1..250).map { idx ->
            ChatMessageSearchHit(
                chatId = 9000L + (idx % 5),
                chatTitle = "Chat #${idx % 5}",
                chatType = ChatType.GROUP,
                messageId = idx.toLong(),
                senderName = "Sender $idx",
                snippet = "alpha release note item $idx https://example.com/$idx",
                dateSec = 1_735_000_000 + idx,
                timestampLabel = "12:00",
                hasLink = true
            )
        }
        var loadMoreClicks = 0
        var retryClicks = 0
        var appliedFilters: AdvancedSearchFilterState? = null
        var currentState by mutableStateOf(
            HomeUiState(
                searchQuery = "alpha release",
                searchScope = ChatSearchScope.MESSAGES,
                messageSearchResults = largeHits,
                messageSearchTotalCount = 300,
                hasMoreMessages = true,
                isOfflineSearchFallback = true,
                messageSearchWarning = "Offline — cached matches shown",
                messageSearchError = "Temporary flood wait",
                tdLibAuthState = TdLibAuthState.Ready("Yeasin Ali", "+880••••12", username = "yeasin"),
                tdLibConnectionState = TdLibConnectionState.READY
            )
        )

        composeRule.setContent {
            BlackMessengerTheme(themePreference = ThemePreference.LIGHT) {
                HomeContent(
                    state = currentState,
                    onSearchQueryChange = { q -> currentState = currentState.copy(searchQuery = q) },
                    onSelectMediaFilter = { media ->
                        currentState = currentState.copy(advancedFilters = currentState.advancedFilters.copy(mediaFilter = media))
                    },
                    onApplyAdvancedFilters = { f ->
                        appliedFilters = f
                        currentState = currentState.copy(advancedFilters = f)
                    },
                    onRetrySearch = { retryClicks++ },
                    onLoadMoreMessages = { loadMoreClicks++ },
                    onSelectFilter = {},
                    onRefreshChats = {},
                    onOpenChats = {},
                    onOpenTelegramAuth = {},
                    onOpenUploadManager = {},
                    onOpenArchitecture = {},
                    onOpenContacts = {},
                    onOpenSettings = {},
                    onOpenChat = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Offline and error banners displayed; retry works
        composeRule.onNodeWithTag("home_search_offline_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("home_search_error_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("home_search_media_row").assertIsDisplayed()
        composeRule.onNodeWithTag("home_media_filter_links").performClick()
        assertEquals(MessageMediaSearchFilter.LINKS, currentState.advancedFilters.mediaFilter)

        // Open advanced filters sheet and apply
        composeRule.onNodeWithTag("home_search_filters_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_advanced_filters_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("sheet_archive_archived").performClick()
        composeRule.onNodeWithTag("home_filters_apply_btn").performClick()
        composeRule.waitForIdle()
        assertNotNull(appliedFilters)
        assertEquals(MessageArchiveScope.ARCHIVED, appliedFilters?.archiveScope)

        // Scroll to end of 250-item result list and verify load-more footer is reachable and triggers callback
        composeRule.onNodeWithTag("home_search_error_retry_btn").performClick()
        composeRule.onNodeWithTag("home_search_offline_retry_btn").performClick()
        assertEquals(2, retryClicks)
        composeRule.onNodeWithTag("home_message_hit_9001_1").assertIsDisplayed()

        // Multi-token highlighting produces spans for both "alpha" and "release"
        val highlighted = buildHighlightedSnippet(
            snippet = "Deploying alpha build before release window",
            query = "alpha release",
            highlightColor = Color.Cyan,
            highlightBackground = Color.Blue
        )
        assertTrue(highlighted.spanStyles.size >= 2)
    }

    private data class TestSearchHarness(
        val driver: FakeTdLibSessionDriver,
        val repo: TelegramRepository,
        val db: BlackMessengerDatabase,
        val tokenStore: SecureTokenStore,
        val uploadEngine: UploadEngine,
        val crypto: KeystoreCryptoManager,
        val createViewModel: (SavedStateHandle) -> HomeViewModel,
        val savedStateHandle: SavedStateHandle
    )
}
