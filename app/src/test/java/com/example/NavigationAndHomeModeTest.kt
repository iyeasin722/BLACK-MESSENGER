package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.core.model.ChatSummary
import com.example.core.model.ChatType
import com.example.core.model.ThemePreference
import com.example.navigation.AuthNavigationPolicy
import com.example.navigation.ContactsRoute
import com.example.navigation.HomeRoute
import com.example.navigation.MAIN_SECTION_ROUTES
import com.example.navigation.SettingsRoute
import com.example.navigation.TelegramFloatingBottomNavBar
import com.example.navigation.TelegramRoute
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibConnectionState
import com.example.ui.home.HomeContent
import com.example.ui.home.HomeUiState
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
    fun `main navigation graph exposes 3 unified sections and protects each behind Telegram auth`() {
        val expected = listOf(
            HomeRoute::class,
            ContactsRoute::class,
            SettingsRoute::class
        )
        assertEquals(expected, MAIN_SECTION_ROUTES)
        expected.forEach { route ->
            assertFalse("Section $route must require Telegram auth", AuthNavigationPolicy.isPublicAuthRoute(route))
        }
    }

    @Test
    fun `bottom navigation bar displays 3 unified sections with unread badge on Chats`() {
        val tapped = mutableListOf<String>()

        composeRule.setContent {
            BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                TelegramFloatingBottomNavBar(
                    isHomeSelected = true,
                    isContactsSelected = false,
                    isSettingsSelected = false,
                    unreadCount = 7,
                    onSelectHome = { tapped.add("chats") },
                    onSelectContacts = { tapped.add("contacts") },
                    onSelectSettings = { tapped.add("settings") }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("bottom_nav_home").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("7").assertIsDisplayed()
        composeRule.onNodeWithTag("bottom_nav_telegram").assertDoesNotExist()
        composeRule.onNodeWithTag("bottom_nav_black").assertDoesNotExist()
        composeRule.onNodeWithTag("bottom_nav_contacts").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("bottom_nav_settings").assertIsDisplayed().performClick()

        assertEquals(listOf("chats", "contacts", "settings"), tapped)
    }

    @Test
    fun `HomeContent renders unified chat feed without BLACK mode switcher or console`() {
        val openedChats = mutableListOf<String>()
        val chat = ChatSummary(
            id = "9001",
            title = "Yeasin Chat",
            chatType = ChatType.PRIVATE,
            handleOrSubtitle = "@yeasin",
            lastMessagePreview = "Hello from Telegram",
            timestampLabel = "Now",
            unreadCount = 1
        )

        composeRule.setContent {
            BlackMessengerTheme(themePreference = ThemePreference.DARK) {
                HomeContent(
                    state = HomeUiState(
                        recentChats = listOf(chat),
                        totalUnreadCount = 1,
                        tdLibAuthState = TdLibAuthState.Ready("Yeasin Ali", "+880••••12", username = "yeasin"),
                        tdLibConnectionState = TdLibConnectionState.READY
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
                    onOpenChat = { openedChats.add(it.id) }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_mode_selector_bar").assertDoesNotExist()
        composeRule.onNodeWithTag("home_dual_mode_cards").assertDoesNotExist()
        composeRule.onNodeWithTag("home_black_mode_console").assertDoesNotExist()
        composeRule.onNodeWithText("Yeasin Chat").assertIsDisplayed().performClick()

        assertEquals(listOf("9001"), openedChats)
    }
}
