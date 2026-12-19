package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.core.model.ChatSummary
import com.example.core.model.ChatType
import com.example.core.model.ThemePreference
import com.example.core.security.InMemoryMultiAccountStore
import com.example.tdlib.ChatMessageSearchHit
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibConnectionState
import com.example.tdlib.TelegramRepository
import com.example.ui.home.ChatSearchScope
import com.example.ui.home.HomeContent
import com.example.ui.home.HomeUiState
import com.example.ui.theme.BlackMessengerTheme
import dev.g000sha256.tdl.dto.AuthorizationStateReady
import dev.g000sha256.tdl.dto.AuthorizationStateWaitTdlibParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class HomeSearchFilterBarTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `TelegramRepository searchMessagesAcrossChats returns matches across multiple chats sorted by date`() = runTest {
        val driver = FakeTdLibSessionDriver().apply {
            val alice = TdLibTestFactories.makeChat(id = 1001L, title = "Alice", privateUserId = 101L)
            val bobGroup = TdLibTestFactories.makeChat(id = 2002L, title = "Design Team", privateUserId = 102L)
            chatsById[alice.id] = alice
            chatsById[bobGroup.id] = bobGroup
            usersById[101L] = TdLibTestFactories.makeUser(id = 101L, firstName = "Alice", lastName = "Roy")
            usersById[102L] = TdLibTestFactories.makeUser(id = 102L, firstName = "Design", lastName = "Team")

            historyByChatAndFromId[1001L to 0L] = listOf(
                TdLibTestFactories.makeMessage(
                    id = 11L,
                    chatId = 1001L,
                    senderUserId = 101L,
                    isOutgoing = false,
                    text = "Launch checklist is ready for review",
                    date = 1_700_000_100
                ),
                TdLibTestFactories.makeMessage(
                    id = 12L,
                    chatId = 1001L,
                    senderUserId = 101L,
                    isOutgoing = false,
                    text = "Unrelated note",
                    date = 1_700_000_120
                )
            )
            historyByChatAndFromId[2002L to 0L] = listOf(
                TdLibTestFactories.makeMessage(
                    id = 21L,
                    chatId = 2002L,
                    senderUserId = 101L,
                    isOutgoing = false,
                    text = "Final launch banner uploaded",
                    date = 1_700_000_500
                )
            )
        }

        val keyProvider = FakeTdLibEncryptionKeyProvider()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        val repo = TelegramRepository.createForTest(
            environment = FakeTdLibEnvironmentProvider(),
            driverFactory = FakeTdLibSessionDriverFactory { driver },
            encryptionKeyProvider = keyProvider,
            mediaStaging = FakeTelegramMediaStaging(),
            scope = scope,
            accountStore = InMemoryMultiAccountStore(keyProvider)
        )

        repo.initializeClient()
        driver.emitAuthState(AuthorizationStateWaitTdlibParameters())
        driver.emitAuthState(AuthorizationStateReady())

        val blankResult = repo.searchMessagesAcrossChats("   ")
        assertTrue(blankResult.isSuccess)
        assertTrue(blankResult.getOrThrow().isEmpty())

        val result = repo.searchMessagesAcrossChats("launch")
        assertTrue(result.isSuccess)
        val hits = result.getOrThrow()
        assertEquals(2, hits.size)
        assertEquals(2002L, hits[0].chatId)
        assertEquals(21L, hits[0].messageId)
        assertEquals("Design Team", hits[0].chatTitle)
        assertEquals(1001L, hits[1].chatId)
        assertEquals(11L, hits[1].messageId)
        assertEquals("Alice", hits[1].chatTitle)

        scope.cancel()
    }

    @Test
    fun `HomeContent renders persistent search bar, scope filter chips, and opens clicked message hit`() {
        val chat = ChatSummary(
            id = "1001",
            title = "Alice Roy",
            handleOrSubtitle = "@alice",
            chatType = ChatType.PRIVATE,
            lastMessagePreview = "See you soon",
            timestampLabel = "10:15"
        )
        val messageHit = ChatMessageSearchHit(
            chatId = 2002L,
            chatTitle = "Release Room",
            chatType = ChatType.GROUP,
            messageId = 88L,
            senderName = "Tariq",
            snippet = "APK launch build passed verification",
            dateSec = 1_700_000_500,
            timestampLabel = "10:20"
        )
        var currentState by mutableStateOf(
            HomeUiState(
                recentChats = listOf(chat),
                messageSearchResults = listOf(messageHit),
                tdLibAuthState = TdLibAuthState.Ready("Yeasin Ali", "+880••••12", username = "yeasin"),
                tdLibConnectionState = TdLibConnectionState.READY
            )
        )
        val openedHits = mutableListOf<Long>()

        composeRule.setContent {
            BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                HomeContent(
                    state = currentState,
                    onSearchQueryChange = { q -> currentState = currentState.copy(searchQuery = q) },
                    onSelectSearchScope = { s -> currentState = currentState.copy(searchScope = s) },
                    onOpenMessageHit = { hit -> openedHits.add(hit.messageId) },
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

        composeRule.onNodeWithTag("home_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("home_search_input").performTextInput("launch")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_search_scope_row").assertIsDisplayed()
        composeRule.onNodeWithTag("home_recent_chat_1001").assertIsDisplayed()
        composeRule.onNodeWithTag("home_message_hit_2002_88").assertIsDisplayed()

        composeRule.onNodeWithTag("home_search_scope_messages").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_recent_chat_1001").assertDoesNotExist()
        composeRule.onNodeWithTag("home_message_hit_2002_88").assertIsDisplayed().performClick()
        assertEquals(listOf(88L), openedHits)

        composeRule.onNodeWithTag("home_search_clear_btn").performClick()
        composeRule.waitForIdle()
        assertEquals("", currentState.searchQuery)
        composeRule.onNodeWithTag("home_search_scope_row").assertDoesNotExist()
        composeRule.onNodeWithText("Alice Roy").assertIsDisplayed()
    }

    @Test
    fun `HomeContent shows empty state when search has no results and clear button resets query`() {
        var currentState by mutableStateOf(
            HomeUiState(
                searchQuery = "nonexistent_term_xyz",
                searchScope = ChatSearchScope.ALL,
                recentChats = emptyList(),
                messageSearchResults = emptyList(),
                publicSearchResults = emptyList(),
                tdLibAuthState = TdLibAuthState.Ready("Yeasin Ali", "+880••••12", username = "yeasin"),
                tdLibConnectionState = TdLibConnectionState.READY
            )
        )

        composeRule.setContent {
            BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                HomeContent(
                    state = currentState,
                    onSearchQueryChange = { q -> currentState = currentState.copy(searchQuery = q) },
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

        composeRule.onNodeWithText("No results found").assertIsDisplayed()
        composeRule.onNodeWithTag("home_empty_clear_search_btn").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals("", currentState.searchQuery)
    }

    @Test
    fun `HomeContent animates chat list enter, reorder, and exit cleanly`() {
        val chatA = ChatSummary(
            id = "3001",
            title = "Alpha Chat",
            handleOrSubtitle = "@alpha",
            chatType = ChatType.PRIVATE,
            lastMessagePreview = "First message",
            timestampLabel = "09:00"
        )
        val chatB = ChatSummary(
            id = "3002",
            title = "Beta Group",
            handleOrSubtitle = "@beta",
            chatType = ChatType.GROUP,
            lastMessagePreview = "Second message",
            timestampLabel = "09:05"
        )
        var currentState by mutableStateOf(
            HomeUiState(
                recentChats = listOf(chatA),
                tdLibAuthState = TdLibAuthState.Ready("Yeasin Ali", "+880••••12", username = "yeasin"),
                tdLibConnectionState = TdLibConnectionState.READY
            )
        )

        composeRule.setContent {
            BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                HomeContent(
                    state = currentState,
                    onSearchQueryChange = {},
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
        composeRule.onNodeWithTag("home_recent_chat_3001").assertIsDisplayed()

        // Enter new chat above existing chat (triggers fade-in + placement animation)
        composeRule.runOnIdle {
            currentState = currentState.copy(recentChats = listOf(chatB, chatA))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_recent_chat_3002").assertIsDisplayed()
        composeRule.onNodeWithTag("home_recent_chat_3001").assertIsDisplayed()

        // Exit first chat (triggers fade-out + placement animation)
        composeRule.runOnIdle {
            currentState = currentState.copy(recentChats = listOf(chatA))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_recent_chat_3002").assertDoesNotExist()
        composeRule.onNodeWithTag("home_recent_chat_3001").assertIsDisplayed()
    }
}
