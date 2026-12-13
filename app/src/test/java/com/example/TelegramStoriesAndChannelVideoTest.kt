package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.core.model.ThemePreference
import com.example.core.security.InMemoryMultiAccountStore
import com.example.tdlib.ActiveCallUi
import com.example.tdlib.ProfileStoryMediaKind
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibChatStoryCircleUi
import com.example.tdlib.TdLibConnectionState
import com.example.tdlib.TdLibProfileStoryUi
import com.example.tdlib.TelegramCallPhase
import com.example.tdlib.TelegramRepository
import com.example.ui.calls.ActiveCallOverlay
import com.example.ui.home.HomeContent
import com.example.ui.home.HomeUiState
import com.example.ui.theme.BlackMessengerTheme
import dev.g000sha256.tdl.dto.AuthorizationStateReady
import dev.g000sha256.tdl.dto.AuthorizationStateWaitTdlibParameters
import dev.g000sha256.tdl.dto.Call
import dev.g000sha256.tdl.dto.CallStateError
import dev.g000sha256.tdl.dto.CallStateReady
import dev.g000sha256.tdl.dto.Error as TdlError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TelegramStoriesAndChannelVideoTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `TelegramRepository populates activeStoryCircles downloads story videos and deletes removed stories`() = runTest {
        val driver = FakeTdLibSessionDriver().apply {
            val chat = TdLibTestFactories.makeChat(id = 7001L, title = "Tariq Hasan", privateUserId = 701L)
            chatsById[chat.id] = chat
            usersById[701L] = TdLibTestFactories.makeUser(id = 701L, firstName = "Tariq", lastName = "Hasan")

            val storyVideoFile = TdLibTestFactories.makeFile(
                id = 301,
                size = 64_000L,
                localPath = "/tmp/tariq_story.mp4",
                isDownloadingCompleted = true,
                downloadedSize = 64_000L
            )
            val story = TdLibTestFactories.makeVideoStory(
                id = 12,
                posterChatId = 7001L,
                videoFile = storyVideoFile,
                durationSec = 18.0,
                caption = "Dhaka skyline"
            )
            storiesByKey[7001L to 12] = story
            activeStoriesByChat[7001L] = TdLibTestFactories.makeChatActiveStories(
                chatId = 7001L,
                storyIds = listOf(12),
                maxReadStoryId = 10
            )
        }

        val env = FakeTdLibEnvironmentProvider()
        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = TelegramRepository.createForTest(
            environment = env,
            driverFactory = FakeTdLibSessionDriverFactory { driver },
            encryptionKeyProvider = keyProvider,
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope,
            accountStore = InMemoryMultiAccountStore(keyProvider)
        )

        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
        driver.emitAuthState(AuthorizationStateReady())

        val circles = repo.activeStoryCircles.value
        assertEquals(1, circles.size)
        val circle = circles.single()
        assertEquals(7001L, circle.chatId)
        assertEquals("Tariq Hasan", circle.title)
        assertTrue(circle.hasUnread)
        assertEquals(1, circle.stories.size)
        val storyItem = circle.stories.single()
        assertEquals(ProfileStoryMediaKind.VIDEO, storyItem.mediaKind)
        assertEquals(301, storyItem.videoFileId)
        assertEquals("/tmp/tariq_story.mp4", storyItem.videoLocalPath)
        assertEquals(18, storyItem.durationSec)

        repo.openStoryViewer(7001L, 12)
        assertEquals(listOf(7001L to 12), driver.openedStories)
        repo.closeStoryViewer(7001L, 12)
        assertEquals(listOf(7001L to 12), driver.closedStories)

        driver.emitStoryDeletedUpdate(7001L, 12)
        assertTrue(repo.activeStoryCircles.value.isEmpty())

        scope.cancel()
    }

    @Test
    fun `loadAuthorizedChannelVideos maps streaming support and protected content flags and ensureFileDownloadAt requests offset`() = runTest {
        val driver = FakeTdLibSessionDriver().apply {
            val channel = TdLibTestFactories.makeChat(
                id = -100999L,
                title = "Protected Cinema"
            )
            chatsById[channel.id] = channel
            val vidFile = TdLibTestFactories.makeFile(
                id = 505,
                size = 20_000_000L,
                localPath = "",
                isDownloadingActive = false,
                isDownloadingCompleted = false,
                downloadedSize = 0L
            )
            videoMessagesByChat[channel.id] = listOf(
                TdLibTestFactories.makeVideoMessage(
                    id = 888L,
                    chatId = channel.id,
                    file = vidFile,
                    fileName = "protected_trailer.mp4",
                    durationSec = 140,
                    supportsStreaming = true,
                    canBeSaved = false,
                    caption = "Protected Trailer"
                )
            )
        }

        val env = FakeTdLibEnvironmentProvider()
        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = TelegramRepository.createForTest(
            environment = env,
            driverFactory = FakeTdLibSessionDriverFactory { driver },
            encryptionKeyProvider = keyProvider,
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope,
            accountStore = InMemoryMultiAccountStore(keyProvider)
        )

        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
        driver.emitAuthState(AuthorizationStateReady())

        val result = repo.loadAuthorizedChannelVideos(chatIdFilter = -100999L)
        assertTrue(result.isSuccess)
        val videos = result.getOrThrow()
        assertEquals(1, videos.size)
        val item = videos.single()
        assertEquals("protected_trailer.mp4", item.fileName)
        assertTrue(item.supportsStreaming)
        assertTrue(item.isProtectedContent)
        assertEquals(505, item.fileId)

        val streamStatus = repo.ensureFileDownloadAt(fileId = 505, offset = 4096L, priority = 32)
        assertNotNull(streamStatus)
        assertTrue(driver.downloadOffsetsRequested.contains(505 to 4096L))

        scope.cancel()
    }

    @Test
    fun `HomeContent renders active story circle and opens TelegramStoryViewerDialog with openStory callback`() {
        val opened = mutableListOf<Pair<Long, Int>>()
        val circle = TdLibChatStoryCircleUi(
            chatId = 7001L,
            title = "Tariq Hasan",
            hasUnread = true,
            latestStoryId = 12,
            stories = listOf(
                TdLibProfileStoryUi(
                    storyId = 12,
                    chatId = 7001L,
                    mediaKind = ProfileStoryMediaKind.PHOTO,
                    previewLocalPath = null,
                    durationSec = 5,
                    caption = "Hello Story World"
                )
            )
        )

        composeRule.setContent {
            BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                HomeContent(
                    state = HomeUiState(
                        tdLibAuthState = TdLibAuthState.Ready("Yeasin Ali", "+880••••12", username = "yeasin"),
                        tdLibConnectionState = TdLibConnectionState.READY,
                        activeStoryCircles = listOf(circle)
                    ),
                    onSearchQueryChange = {},
                    onSelectFilter = {},
                    onRefreshChats = {},
                    onOpenChats = {},
                    onOpenTelegramAuth = {},
                    onOpenUploadManager = {},
                    onOpenArchitecture = {},
                    onOpenContacts = {},
                    onOpenSettings = {},
                    onOpenChat = {},
                    onStoryOpened = { cid, sid -> opened.add(cid to sid) }
                )
            }
        }

        composeRule.onNodeWithTag("home_stories_row").assertIsDisplayed()
        composeRule.onNodeWithTag("story_circle_7001").performClick()
        composeRule.onNodeWithTag("telegram_story_viewer_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Hello Story World").assertIsDisplayed()
        assertEquals(listOf(7001L to 12), opened)
    }

    @Test
    fun `ActiveCallOverlay shows C++ transport badge and reconnecting banner when VoIP glitches`() {
        composeRule.setContent {
            BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                ActiveCallOverlay(
                    call = ActiveCallUi(
                        callId = 321,
                        peerUserId = 808L,
                        peerName = "Nadia Karim",
                        isOutgoing = true,
                        isVideo = true,
                        phase = TelegramCallPhase.ACTIVE,
                        isReconnecting = true,
                        nativeTransportInfo = "NTgCalls 3.0.5 · C++ WebRTC",
                        emojis = listOf("🔥", "🎧", "🛡", "⚡"),
                        connectedAtEpochMs = System.currentTimeMillis() - 10_000L
                    ),
                    onAccept = {},
                    onEndOrDecline = {},
                    onToggleMute = {},
                    onToggleSpeaker = {},
                    onToggleCamera = {},
                    onSwitchCamera = {},
                    onAttachVideoSinks = { _, _ -> },
                    onSubmitRating = { _, _, _ -> },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("call_native_transport_badge").assertTextContains("NTgCalls 3.0.5", substring = true)
        composeRule.onNodeWithTag("call_status_timer").assertTextContains("Reconnecting C++ media...")
    }
}
