package com.example.ui.chats

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.core.designsystem.SignalPulseDot
import com.example.core.model.ChatSummary
import com.example.core.model.ChatType
import com.example.core.model.SystemMode
import com.example.core.model.ThemePreference
import com.example.ui.theme.BlackMessengerTheme
import com.example.ui.theme.LocalBlackExtendedColors

@Composable
fun ChatListScreen(
    mode: SystemMode,
    onBack: () -> Unit = {},
    onOpenChat: (ChatSummary) -> Unit,
    onOpenAuth: () -> Unit,
    onOpenUploads: () -> Unit,
    onOpenContacts: () -> Unit,
    viewModel: ChatListViewModel = hiltViewModel()
) {
    val flow = remember(mode) { viewModel.uiStateFor(mode) }
    val state by flow.collectAsStateWithLifecycle()

    ChatListContent(
        state = state,
        onBack = onBack,
        onOpenChat = onOpenChat,
        onOpenAuth = onOpenAuth,
        onOpenUploads = onOpenUploads,
        onOpenContacts = onOpenContacts,
        onSearchQueryChange = viewModel::updateSearchQuery,
        onSelectFilter = viewModel::selectFilter,
        onToggleDemoChats = viewModel::toggleDemoChats,
        onRefreshChats = { viewModel.refreshChats(mode) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatListContent(
    state: ChatListUiState,
    onBack: () -> Unit = {},
    onOpenChat: (ChatSummary) -> Unit,
    onOpenAuth: () -> Unit,
    onOpenUploads: () -> Unit,
    onOpenContacts: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (ChatType?) -> Unit,
    onToggleDemoChats: (Boolean) -> Unit,
    onRefreshChats: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val mode = state.mode
    val engineAccent = if (mode == SystemMode.TELEGRAM) ext.telegramAccent else ext.cyanAccent
    var isSearchActive by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showBlackComposeSheet by remember { mutableStateOf(false) }
    var pendingEntryTitle by remember { mutableStateOf<String?>(null) }

    val filterOptions: List<Pair<String, ChatType?>> = listOf(
        "All" to null,
        "Private" to ChatType.PRIVATE,
        "Groups" to ChatType.GROUP,
        "Channels" to ChatType.CHANNEL
    )

    Scaffold(
        containerColor = ext.voidBackground,
        topBar = {
            BlackMastheadBar(
                title = if (mode == SystemMode.TELEGRAM) "TELEGRAM ENGINE" else "BLACK ENGINE",
                subtitle = state.accountTitle.uppercase(),
                showBack = true,
                onBack = onBack,
                backTestTag = "chatlist_back_btn",
                isSearchActive = isSearchActive,
                searchQuery = state.searchQuery,
                searchPlaceholder = "Search ${mode.displayName} chats...",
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
                        Icon(Icons.Filled.Search, contentDescription = "Search chats", tint = engineAccent)
                    }
                    IconButton(
                        onClick = onRefreshChats,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("refresh_chats_btn")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh chats", tint = ext.subtleText)
                    }
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("chatlist_more_btn")
                        ) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "More options", tint = ext.subtleText)
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (state.isConnected) "Manage Account" else "Sign In / Setup") },
                                onClick = {
                                    menuExpanded = false
                                    onOpenAuth()
                                },
                                modifier = Modifier.testTag("chatlist_auth_btn")
                            )
                            DropdownMenuItem(
                                text = { Text("BLACK Transfer (${state.activeUploadCount} active)") },
                                onClick = {
                                    menuExpanded = false
                                    onOpenUploads()
                                },
                                modifier = Modifier.testTag("chatlist_uploads_btn")
                            )
                            DropdownMenuItem(
                                text = { Text("BLACK Connect") },
                                onClick = {
                                    menuExpanded = false
                                    onOpenContacts()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (state.showDemoChats) "Hide Demo Previews" else "Show Demo Previews") },
                                onClick = {
                                    menuExpanded = false
                                    onToggleDemoChats(!state.showDemoChats)
                                },
                                modifier = Modifier.testTag("preview_layout_switch")
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    if (mode == SystemMode.BLACK) {
                        showBlackComposeSheet = true
                    } else if (!state.isConnected) {
                        onOpenAuth()
                    } else {
                        onOpenContacts()
                    }
                },
                shape = RoundedCornerShape(18.dp),
                containerColor = engineAccent,
                contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White,
                modifier = Modifier.testTag("chatlist_new_fab"),
                icon = { Icon(Icons.Filled.Add, contentDescription = "New message") },
                text = { Text("New ${mode.displayName}", fontWeight = FontWeight.Bold) }
            )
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Filter Capsule Rail
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        filterOptions.forEach { (label, type) ->
                            val selected = state.selectedFilter == type
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .minimumInteractiveComponentSize()
                                    .clickable { onSelectFilter(type) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) engineAccent.copy(alpha = 0.16f) else ext.cardSurface,
                                border = BorderStroke(1.dp, if (selected) engineAccent else ext.cardBorder)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) engineAccent else ext.subtleText,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                if (!state.isConnected) {
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.large)
                                .clickable { onOpenAuth() },
                            shape = MaterialTheme.shapes.large,
                            color = ext.cardSurface,
                            border = BorderStroke(1.dp, engineAccent.copy(alpha = 0.42f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    SignalPulseDot(color = engineAccent, isActive = false)
                                    Column {
                                        Text(
                                            text = if (mode == SystemMode.TELEGRAM) "Telegram TDLib Auth Required" else "BLACK Server Auth Required",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = engineAccent
                                        )
                                        Text(
                                            text = state.connectionSummary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ext.subtleText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = onOpenAuth,
                                    modifier = Modifier.testTag("account_card_action_btn")
                                ) {
                                    Text("Authenticate", color = engineAccent)
                                }
                            }
                        }
                    }
                }

                if (state.statusError != null) {
                    item {
                        IntegrationBanner(
                            title = "Sync Error",
                            body = state.statusError,
                            tone = BannerTone.WARNING
                        )
                    }
                }

                if (state.chats.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = ext.cardSurface,
                            border = BorderStroke(1.dp, ext.cardBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Forum,
                                    contentDescription = null,
                                    tint = engineAccent,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = "No ${mode.displayName} transmissions",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (mode == SystemMode.TELEGRAM) {
                                        "Sign in with your Telegram phone + OTP (and TELEGRAM_API_ID / TELEGRAM_API_HASH in Secrets) to load real MTProto chats."
                                    } else {
                                        "Connect the BLACK Node.js backend and sign in with your BLACK account, or enable Demo Previews from the menu."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.subtleText
                                )
                                Button(
                                    onClick = onOpenAuth,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("empty_state_auth_btn"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = engineAccent,
                                        contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White
                                    )
                                ) {
                                    Text(if (mode == SystemMode.TELEGRAM) "Open TDLib Login" else "Sign In / Register")
                                }
                            }
                        }
                    }
                } else {
                    items(state.chats, key = { it.id }) { chat ->
                        BlackSignalCard(
                            chat = chat,
                            showEngineTag = false,
                            onClick = { onOpenChat(chat) },
                            modifier = Modifier.testTag("chat_item_${chat.id}")
                        )
                    }
                }
            }
        }
    }

    if (showBlackComposeSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBlackComposeSheet = false },
            containerColor = ext.elevatedSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "CREATE BLACK SIGNAL",
                    style = MaterialTheme.typography.labelLarge,
                    color = ext.cyanAccent,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )
                ComposeSheetRow(
                    icon = Icons.Filled.AddComment,
                    label = "New Direct Chat",
                    testTag = "black_new_chat_chip",
                    onClick = {
                        showBlackComposeSheet = false
                        pendingEntryTitle = "New BLACK Conversation"
                    }
                )
                ComposeSheetRow(
                    icon = Icons.Outlined.Group,
                    label = "New Group Space",
                    testTag = "black_new_group_chip",
                    onClick = {
                        showBlackComposeSheet = false
                        pendingEntryTitle = "Create BLACK Group"
                    }
                )
                ComposeSheetRow(
                    icon = Icons.Outlined.Campaign,
                    label = "New Broadcast Channel",
                    testTag = "black_new_channel_chip",
                    onClick = {
                        showBlackComposeSheet = false
                        pendingEntryTitle = "Create BLACK Channel"
                    }
                )
                ComposeSheetRow(
                    icon = Icons.Filled.Contacts,
                    label = "Browse BLACK Connect",
                    testTag = "black_contacts_chip",
                    onClick = {
                        showBlackComposeSheet = false
                        onOpenContacts()
                    }
                )
            }
        }
    }

    pendingEntryTitle?.let { dialogTitle ->
        AlertDialog(
            onDismissRequest = { pendingEntryTitle = null },
            containerColor = ext.elevatedSurface,
            title = { Text(dialogTitle) },
            text = {
                Text(
                    if (state.isConnected) {
                        "Backend conversation creation endpoint is ready once the BLACK Node.js server is active, or you can inspect a demo thread now."
                    } else {
                        "Sign in to your BLACK Mode account to create persistent server chats, groups, or channels—or preview BLACK CONVERSATIONS with labeled demo data."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingEntryTitle = null
                        onOpenAuth()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.cyanAccent,
                        contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White
                    )
                ) {
                    Text(if (state.isConnected) "Account Status" else "Sign In")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        val preview = ChatListViewModel.sampleDemoChats(SystemMode.BLACK).first()
                        pendingEntryTitle = null
                        onOpenChat(preview)
                    }
                ) {
                    Text("Inspect Demo Chat", color = ext.cyanAccent)
                }
            }
        )
    }
}

@Composable
private fun ComposeSheetRow(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .clickable { onClick() },
        shape = MaterialTheme.shapes.large,
        color = ext.cardSurface,
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = label, tint = ext.cyanAccent, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(16.dp))
            Text(label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun TelegramChatListDarkPreview() {
    BlackMessengerTheme(themePreference = ThemePreference.DARK) {
        ChatListContent(
            state = ChatListUiState(
                mode = SystemMode.TELEGRAM,
                chats = ChatListViewModel.sampleDemoChats(SystemMode.TELEGRAM),
                isConnected = false,
                connectionSummary = "TDLib MTProto requires phone + OTP + 2FA authentication.",
                accountTitle = "connecting..."
            ),
            onOpenChat = {},
            onOpenAuth = {},
            onOpenUploads = {},
            onOpenContacts = {},
            onSearchQueryChange = {},
            onSelectFilter = {},
            onToggleDemoChats = {},
            onRefreshChats = {}
        )
    }
}
