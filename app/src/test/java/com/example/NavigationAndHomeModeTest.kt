package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.core.model.ChatSummary
import com.example.core.model.ChatType
import com.example.core.model.ThemePreference
import com.example.navigation.AuthNavigationPolicy
import com.example.navigation.BlackRoute
import com.example.navigation.ContactsRoute
import com.example.navigation.DrawerUiState
import com.example.navigation.HomeRoute
import com.example.navigation.MAIN_SECTION_ROUTES
import com.example.navigation.SettingsRoute
import com.example.navigation.TelegramFloatingBottomNavBar
import com.example.navigation.TelegramRoute
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibConnectionState
import com.example.ui.black.BlackHubContent
import com.example.ui.home.HomeContent
import com.example.ui.home.HomeUiState
import com.example.ui.home.HomeWorkspaceMode
import com.example.ui.theme.BlackMessengerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class NavigationAndHomeModeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `main navigation graph exposes all 5 sections and protects each behind Telegram auth`() {
        val expected = listOf(
            HomeRoute::class,
            TelegramRoute::class,
            BlackRoute::class,
            ContactsRoute::class,
            SettingsRoute::class
        )
        assertEquals(expected, MAIN_SECTION_ROUTES)
        expected.forEach { route ->
            assertFalse("Section $route must require Telegram auth", AuthNavigationPolicy.isPublicAuthRoute(route))
        }
    }

    @Test
    fun `bottom navigation bar displays all 5 sections and dispatches selection callbacks`() {
        val tapped = mutableListOf<String>()

        composeRule.setContent {
            BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                TelegramFloatingBottomNavBar(
                    isHomeSelected = true,
                    isTelegramSelected = false,
                    isBlackSelected = false,
                    isContactsSelected = false,
                    isSettingsSelected = false,
                    unreadCount = 7,
                    activeUploads = 1,
                    onSelectHome = { tapped.add("home") },
                    onSelectTelegram = { tapped.add("telegram") },
                    onSelectBlack = { tapped.add("black") },
                    onSelectContacts = { tapped.add("contacts") },
                    onSelectSettings = { tapped.add("settings") }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("bottom_nav_home").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("bottom_nav_telegram").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("7").assertIsDisplayed()
        composeRule.onNodeWithTag("bottom_nav_black").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("bottom_nav_contacts").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("bottom_nav_settings").assertIsDisplayed().performClick()

        assertEquals(listOf("home", "telegram", "black", "contacts", "settings"), tapped)
    }

    @Test
    fun `HomeContent renders mode selectors and spotlight cards and dispatches mode changes`() {
        val selectedModes = mutableListOf<HomeWorkspaceMode>()

        composeRule.setContent {
            BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                HomeContent(
                    state = HomeUiState(
                        selectedMode = HomeWorkspaceMode.ALL,
                        totalUnreadCount = 4,
                        secretChatCount = 2,
                        tdLibAuthState = TdLibAuthState.Ready("Yeasin Ali", "+880••••12", username = "yeasin"),
                        tdLibConnectionState = TdLibConnectionState.READY
                    ),
                    onSelectWorkspaceMode = { selectedModes.add(it) },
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

        composeRule.onNodeWithTag("home_mode_all").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("home_mode_telegram").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("home_mode_black").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("home_card_telegram_mode").assertIsDisplayed()
        composeRule.onNodeWithTag("home_card_black_mode").assertIsDisplayed()

        assertEquals(
            listOf(HomeWorkspaceMode.ALL, HomeWorkspaceMode.TELEGRAM, HomeWorkspaceMode.BLACK),
            selectedModes
        )
    }

    @Test
    fun `HomeContent in BLACK mode shows workspace console, secret chats, and working actions`() {
        val events = mutableListOf<String>()
        val secretChat = ChatSummary(
            id = "9001",
            title = "Vault Peer",
            chatType = ChatType.SECRET,
            handleOrSubtitle = "Secret Chat",
            lastMessagePreview = "Encrypted note",
            timestampLabel = "Now",
            unreadCount = 1,
            isSecret = true
        )

        composeRule.setContent {
            BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                HomeContent(
                    state = HomeUiState(
                        selectedMode = HomeWorkspaceMode.BLACK,
                        secretChats = listOf(secretChat),
                        secretChatCount = 1,
                        tdLibAuthState = TdLibAuthState.Ready("Yeasin Ali", "+880••••12"),
                        tdLibConnectionState = TdLibConnectionState.READY
                    ),
                    onOpenBlackSection = { events.add("open_black") },
                    onOpenVideoPlayer = { events.add("video") },
                    onOpenCalls = { events.add("calls") },
                    onSearchQueryChange = {},
                    onSelectFilter = {},
                    onRefreshChats = {},
                    onOpenChats = {},
                    onOpenTelegramAuth = {},
                    onOpenUploadManager = {},
                    onOpenArchitecture = {},
                    onOpenContacts = {},
                    onOpenSettings = {},
                    onOpenChat = { events.add("chat_${it.id}") }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_black_open_workspace_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("home_black_action_video").performScrollTo().performClick()
        composeRule.onNodeWithTag("home_black_action_calls").performScrollTo().performClick()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("home_secret_chat_9001"))
        composeRule.onNodeWithText("Vault Peer").assertIsDisplayed().performClick()

        assertEquals(listOf("open_black", "video", "calls", "chat_9001"), events)
    }

    @Test
    fun `BlackHubContent renders real telemetry and triggers navigation callbacks`() {
        val events = mutableListOf<String>()

        composeRule.setContent {
            BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                BlackHubContent(
                    state = DrawerUiState(
                        displayName = "Yeasin Ali",
                        secondaryLine = "+880••••12 · @yeasin",
                        telegramStatus = "Connected",
                        isTelegramReady = true,
                        activeUploads = 3,
                        totalUnreadCount = 12
                    ),
                    onOpenProfile = { events.add("profile") },
                    onOpenSecretContacts = { events.add("secret") },
                    onOpenVideoPlayer = { events.add("video") },
                    onOpenCalls = { events.add("calls") },
                    onOpenUploadManager = { events.add("uploads") },
                    onOpenCloudSync = { events.add("cloud") }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("black_hero_profile_card").performClick()
        composeRule.onNodeWithTag("black_tile_secret_chats").performScrollTo().performClick()
        composeRule.onNodeWithTag("black_tile_video_player").performScrollTo().performClick()
        composeRule.onNodeWithTag("black_tile_calls").performScrollTo().performClick()
        composeRule.onNodeWithTag("black_tile_uploads").performScrollTo().performClick()
        composeRule.onNodeWithTag("black_tile_cloud_sync").performScrollTo().performClick()

        assertEquals(listOf("profile", "secret", "video", "calls", "uploads", "cloud"), events)
    }
}
