package com.example.ui.chats

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.MarkChatRead
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.BannerTone
import com.example.core.designsystem.BlackMastheadBar
import com.example.core.designsystem.BlackSignalCard
import com.example.core.designsystem.IntegrationBanner
import com.example.core.designsystem.SectionHeader
import com.example.core.designsystem.animateChatListItem
import com.example.core.model.ChatSummary
import com.example.core.model.ChatType
import com.example.core.model.ThemePreference
import com.example.ui.home.ChatFeedFilter
import com.example.ui.theme.BlackMessengerTheme
import com.example.ui.theme.LocalBlackExtendedColors

@Composable
fun ChatListScreen(
    title: String = "Chats",
    subtitleOverride: String? = null,
    showBackButton: Boolean = true,
    showMenuButton: Boolean = false,
    hasFloatingBottomBar: Boolean = false,
    onOpenDrawer: () -> Unit = {},
    onBack: () -> Unit = {},
    onOpenChat: (ChatSummary) -> Unit,
    onOpenAuth: () -> Unit,
    onOpenUploads: () -> Unit,
    onOpenContacts: () -> Unit,
    viewModel: ChatListViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    ChatListContent(
        state = state,
        title = title,
        subtitleOverride = subtitleOverride,
        showBackButton = showBackButton,
        showMenuButton = showMenuButton,
        hasFloatingBottomBar = hasFloatingBottomBar,
        onOpenDrawer = onOpenDrawer,
        onBack = onBack,
        onOpenChat = onOpenChat,
        onOpenAuth = onOpenAuth,
        onOpenUploads = onOpenUploads,
        onOpenContacts = onOpenContacts,
        onSearchQueryChange = viewModel::updateSearchQuery,
        onSelectFilter = viewModel::selectFilter,
        onRefreshChats = viewModel::refreshChats,
        onTogglePin = viewModel::toggleChatPinned,
        onToggleArchive = viewModel::toggleChatArchived,
        onToggleMute = viewModel::toggleChatMuted,
        onToggleMarkUnread = viewModel::toggleChatMarkedUnread,
        onLeaveChat = viewModel::leaveChat,
        onDismissError = viewModel::dismissError
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatListContent(
    state: ChatListUiState,
    title: String = "Chats",
    subtitleOverride: String? = null,
    showBackButton: Boolean = true,
    showMenuButton: Boolean = false,
    hasFloatingBottomBar: Boolean = false,
    onOpenDrawer: () -> Unit = {},
    onBack: () -> Unit = {},
    onOpenChat: (ChatSummary) -> Unit,
    onOpenAuth: () -> Unit,
    onOpenUploads: () -> Unit,
    onOpenContacts: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (ChatFeedFilter) -> Unit,
    onRefreshChats: () -> Unit,
    onTogglePin: (ChatSummary) -> Unit = {},
    onToggleArchive: (ChatSummary) -> Unit = {},
    onToggleMute: (ChatSummary) -> Unit = {},
    onToggleMarkUnread: (ChatSummary) -> Unit = {},
    onLeaveChat: (ChatSummary) -> Unit = {},
    onDismissError: () -> Unit = {}
) {
    val ext = LocalBlackExtendedColors.current
    val accent = ext.cyanAccent
    var isSearchActive by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var selectedChatForActions by remember { mutableStateOf<ChatSummary?>(null) }
    var leaveConfirmChat by remember { mutableStateOf<ChatSummary?>(null) }

    BackHandler(enabled = isSearchActive) {
        isSearchActive = false
        onSearchQueryChange("")
    }

    Scaffold(
        containerColor = ext.voidBackground,
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                BlackMastheadBar(
                    title = title,
                    subtitle = subtitleOverride ?: if (state.isConnected) null else state.accountTitle,
                    showMenu = showMenuButton,
                    onMenuClick = onOpenDrawer,
                    showBack = showBackButton,
                    onBack = onBack,
                    backTestTag = "chatlist_back_btn",
                    isSearchActive = isSearchActive,
                    searchQuery = state.searchQuery,
                    searchPlaceholder = "Search chats or @username...",
                    searchTestTag = "chat_search_input",
                    onSearchQueryChange = onSearchQueryChange,
                    onCloseSearch = {
                        isSearchActive = false
                        onSearchQueryChange("")
                    },
                    actions = {
                        IconButton(
                            onClick = { isSearchActive = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("chatlist_search_btn")
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = "Search chats", tint = MaterialTheme.colorScheme.onSurface)
                        }
                        IconButton(
                            onClick = onRefreshChats,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("refresh_chats_btn")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh chats", tint = MaterialTheme.colorScheme.onSurface)
                        }
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("chatlist_more_btn")
                            ) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "More options", tint = MaterialTheme.colorScheme.onSurface)
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(if (state.isConnected) "Telegram Account" else "Sign In to Telegram") },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenAuth()
                                    },
                                    modifier = Modifier.testTag("chatlist_auth_btn")
                                )
                                DropdownMenuItem(
                                    text = { Text("Transfer Queue (${state.activeUploadCount} active)") },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenUploads()
                                    },
                                    modifier = Modifier.testTag("chatlist_uploads_btn")
                                )
                                DropdownMenuItem(
                                    text = { Text("Contacts") },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenContacts()
                                    }
                                )
                            }
                        }
                    }
                )

                // Telegram Underlined Folder Strip
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ext.topBarSurface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ChatFeedFilter.entries.forEach { filter ->
                            val selected = state.selectedFilter == filter
                            Column(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { onSelectFilter(filter) }
                                    .padding(horizontal = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (selected) accent else ext.subtleText,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .width(36.dp)
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                        .background(if (selected) accent else Color.Transparent)
                                )
                            }
                        }
                    }
                    HorizontalDivider(thickness = 0.6.dp, color = ext.divider)
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (!state.isConnected) onOpenAuth() else onOpenContacts()
                },
                shape = CircleShape,
                containerColor = accent,
                contentColor = if (ext.isDark) Color(0xFF061018) else Color.White,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = if (hasFloatingBottomBar) 76.dp else 0.dp)
                    .testTag("chatlist_new_fab")
            ) {
                Icon(Icons.Filled.Edit, contentDescription = "New message")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(ext.voidBackground),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp),
                contentPadding = PaddingValues(bottom = if (hasFloatingBottomBar) 128.dp else 92.dp)
            ) {
                if (!state.isConnected) {
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenAuth() }
                                .testTag("account_card_action_btn"),
                            color = accent.copy(alpha = if (ext.isDark) 0.12f else 0.10f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Sign in to Telegram",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = accent,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = state.connectionSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.subtleText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text("SIGN IN", style = MaterialTheme.typography.labelLarge, color = accent, fontWeight = FontWeight.Bold)
                            }
                        }
                        HorizontalDivider(thickness = 0.6.dp, color = ext.divider)
                    }
                }

                if (state.statusError != null) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                            IntegrationBanner(
                                title = "Sync Error",
                                body = state.statusError,
                                tone = BannerTone.WARNING,
                                onDismiss = onDismissError
                            )
                        }
                    }
                }

                if (state.chats.isEmpty()) {
                    item(key = "chatlist_empty_state") {
                        Column(
                            modifier = animateChatListItem(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 28.dp, vertical = 56.dp)
                            ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Forum, contentDescription = null, tint = accent, modifier = Modifier.size(34.dp))
                            }
                            Text(
                                text = "No chats in this folder",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Sign in with your Telegram phone number or message a contact to start a conversation.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.subtleText
                            )
                            Button(
                                onClick = if (state.isConnected) onOpenContacts else onOpenAuth,
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("empty_state_auth_btn"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accent,
                                    contentColor = if (ext.isDark) Color(0xFF061018) else Color.White
                                )
                            ) {
                                Text(if (state.isConnected) "Open Contacts" else "Sign In with Telegram")
                            }
                        }
                    }
                } else {
                    items(state.chats, key = { it.id }) { chat ->
                        BlackSignalCard(
                            chat = chat,
                            showTypeTag = false,
                            onClick = { onOpenChat(chat) },
                            onLongClick = { selectedChatForActions = chat },
                            onActionsClick = { selectedChatForActions = chat },
                            actionsTestTag = "chatlist_actions_btn_${chat.id}",
                            modifier = animateChatListItem(Modifier.testTag("chat_item_${chat.id}"))
                        )
                    }
                }

                if (state.isSearchingPublic || state.publicResults.isNotEmpty()) {
                    item(key = "chatlist_public_header") {
                        Box(
                            modifier = animateChatListItem(
                                Modifier
                                    .fillMaxWidth()
                                    .background(ext.elevatedSurface.copy(alpha = 0.5f))
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        ) {
                            SectionHeader(
                                title = "Global Search",
                                subtitle = if (state.isSearchingPublic) "Searching Telegram..." else "${state.publicResults.size} matches"
                            )
                        }
                    }
                    items(state.publicResults, key = { "public_${it.id}" }) { chat ->
                        BlackSignalCard(
                            chat = chat,
                            showTypeTag = true,
                            onClick = { onOpenChat(chat) },
                            modifier = animateChatListItem(Modifier.testTag("chat_public_item_${chat.id}"))
                        )
                    }
                }
            }
        }
    }

    selectedChatForActions?.let { target ->
        ModalBottomSheet(
            onDismissRequest = { selectedChatForActions = null },
            containerColor = ext.cardSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp)
            ) {
                Text(
                    text = target.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                HorizontalDivider(thickness = 0.6.dp, color = ext.divider)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clickable {
                            onTogglePin(target)
                            selectedChatForActions = null
                        }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.PushPin, contentDescription = null, tint = accent)
                    Text(if (target.isPinned) "Unpin" else "Pin to Top")
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clickable {
                            onToggleMarkUnread(target)
                            selectedChatForActions = null
                        }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (target.unreadCount > 0) Icons.Filled.MarkChatRead else Icons.Filled.MarkChatUnread,
                        contentDescription = null,
                        tint = ext.telegramAccent
                    )
                    Text(if (target.unreadCount > 0) "Mark as Read" else "Mark as Unread")
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clickable {
                            onToggleMute(target)
                            selectedChatForActions = null
                        }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = null, tint = ext.subtleText)
                    Text(if (target.isMuted) "Unmute Notifications" else "Mute Notifications")
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clickable {
                            onToggleArchive(target)
                            selectedChatForActions = null
                        }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Public, contentDescription = null, tint = ext.subtleText)
                    Text(if (target.isArchived) "Unarchive Chat" else "Archive Chat")
                }
                if (target.chatType == ChatType.GROUP || target.chatType == ChatType.CHANNEL) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clickable {
                                selectedChatForActions = null
                                leaveConfirmChat = target
                            }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = ext.danger)
                        Text("Leave ${target.chatType.label}", color = ext.danger)
                    }
                }
            }
        }
    }

    leaveConfirmChat?.let { target ->
        AlertDialog(
            onDismissRequest = { leaveConfirmChat = null },
            containerColor = ext.elevatedSurface,
            title = { Text("Leave ${target.chatType.label}?") },
            text = {
                Text("Are you sure you want to leave \"${target.title}\"?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        leaveConfirmChat = null
                        onLeaveChat(target)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.danger, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_leave_chat_btn")
                ) {
                    Text("Leave")
                }
            },
            dismissButton = {
                TextButton(onClick = { leaveConfirmChat = null }) {
                    Text("Cancel", color = ext.subtleText)
                }
            }
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun TelegramChatListDarkPreview() {
    BlackMessengerTheme(themePreference = ThemePreference.DARK) {
        ChatListContent(
            state = ChatListUiState(
                chats = emptyList(),
                isConnected = false,
                connectionSummary = "TDLib MTProto requires phone + OTP + 2FA authentication.",
                accountTitle = "Signed Out"
            ),
            onOpenChat = {},
            onOpenAuth = {},
            onOpenUploads = {},
            onOpenContacts = {},
            onSearchQueryChange = {},
            onSelectFilter = {},
            onRefreshChats = {}
        )
    }
}
