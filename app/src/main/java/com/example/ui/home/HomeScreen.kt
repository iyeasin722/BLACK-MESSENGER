package com.example.ui.home

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkChatRead
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.designsystem.BannerTone
import com.example.core.designsystem.BlackMastheadBar
import com.example.core.designsystem.BlackMonogramTile
import com.example.core.designsystem.BlackSignalCard
import com.example.core.designsystem.IntegrationBanner
import com.example.core.designsystem.SectionHeader
import com.example.core.model.ChatSummary
import com.example.core.model.ChatType
import com.example.core.model.ThemePreference
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibChatFolderUi
import com.example.tdlib.TdLibChatStoryCircleUi
import com.example.tdlib.TdLibConnectionState
import com.example.ui.chatdetail.TelegramWebAppDialog
import com.example.ui.stories.TelegramStoryViewerDialog
import com.example.ui.theme.BlackMessengerTheme
import com.example.ui.theme.LocalBlackExtendedColors

@Composable
fun HomeScreen(
    hasFloatingBottomBar: Boolean = false,
    onOpenDrawer: () -> Unit = {},
    onOpenChats: () -> Unit,
    onOpenTelegramSection: () -> Unit = onOpenChats,
    onOpenBlackSection: () -> Unit = {},
    onOpenTelegramAuth: () -> Unit,
    onOpenUploadManager: () -> Unit,
    onOpenArchitecture: () -> Unit,
    onOpenContacts: () -> Unit,
    onOpenSecretContacts: () -> Unit = onOpenContacts,
    onOpenSettings: () -> Unit,
    onOpenProfile: () -> Unit = {},
    onOpenCalls: () -> Unit = {},
    onOpenVideoPlayer: () -> Unit = {},
    onOpenChat: (ChatSummary) -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    HomeContent(
        state = state,
        hasFloatingBottomBar = hasFloatingBottomBar,
        onOpenDrawer = onOpenDrawer,
        onSelectWorkspaceMode = viewModel::selectWorkspaceMode,
        onOpenTelegramSection = onOpenTelegramSection,
        onOpenBlackSection = onOpenBlackSection,
        onSearchQueryChange = viewModel::updateSearchQuery,
        onSelectFilter = viewModel::selectFilter,
        onSelectCloudFolder = viewModel::selectCloudFolder,
        onRefreshChats = viewModel::refreshChats,
        onTogglePin = viewModel::toggleChatPinned,
        onToggleArchive = viewModel::toggleChatArchived,
        onToggleMute = viewModel::toggleChatMuted,
        onToggleMarkUnread = viewModel::toggleChatMarkedUnread,
        onLeaveChat = viewModel::leaveChat,
        onOpenSavedMessages = { viewModel.openSavedMessages(onOpenChat) },
        onCreateGroupChat = { title -> viewModel.createGroupChat(title, onOpenChat) },
        onCreateChannel = { title, desc -> viewModel.createChannel(title, desc, onOpenChat) },
        onDismissBanner = viewModel::dismissBanner,
        onOpenChats = onOpenChats,
        onOpenTelegramAuth = onOpenTelegramAuth,
        onOpenUploadManager = onOpenUploadManager,
        onOpenArchitecture = onOpenArchitecture,
        onOpenContacts = onOpenContacts,
        onOpenSecretContacts = onOpenSecretContacts,
        onOpenSettings = onOpenSettings,
        onOpenCalls = onOpenCalls,
        onOpenVideoPlayer = onOpenVideoPlayer,
        onOpenChat = onOpenChat,
        onOpenTelegramLink = { raw -> viewModel.openTelegramTarget(raw, onOpenChat) },
        onSendWebAppData = viewModel::sendWebAppData,
        onCloseWebApp = viewModel::closeWebApp,
        onStoryOpened = viewModel::openStory,
        onStoryClosed = viewModel::closeStory,
        onOpenStoryChat = { cid -> viewModel.resolveChatForStory(cid, onOpenChat) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeContent(
    state: HomeUiState,
    hasFloatingBottomBar: Boolean = false,
    onOpenDrawer: () -> Unit = {},
    onSelectWorkspaceMode: (HomeWorkspaceMode) -> Unit = {},
    onOpenTelegramSection: () -> Unit = {},
    onOpenBlackSection: () -> Unit = {},
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (ChatFeedFilter) -> Unit,
    onSelectCloudFolder: (Int?) -> Unit = {},
    onRefreshChats: () -> Unit,
    onTogglePin: (ChatSummary) -> Unit = {},
    onToggleArchive: (ChatSummary) -> Unit = {},
    onToggleMute: (ChatSummary) -> Unit = {},
    onToggleMarkUnread: (ChatSummary) -> Unit = {},
    onLeaveChat: (ChatSummary) -> Unit = {},
    onOpenSavedMessages: () -> Unit = {},
    onCreateGroupChat: (String) -> Unit = {},
    onCreateChannel: (String, String) -> Unit = { _, _ -> },
    onDismissBanner: () -> Unit = {},
    onOpenChats: () -> Unit,
    onOpenTelegramAuth: () -> Unit,
    onOpenUploadManager: () -> Unit,
    onOpenArchitecture: () -> Unit,
    onOpenContacts: () -> Unit,
    onOpenSecretContacts: () -> Unit = onOpenContacts,
    onOpenSettings: () -> Unit,
    onOpenCalls: () -> Unit = {},
    onOpenVideoPlayer: () -> Unit = {},
    onOpenChat: (ChatSummary) -> Unit,
    onOpenTelegramLink: (String) -> Unit = {},
    onSendWebAppData: (String) -> Unit = {},
    onCloseWebApp: () -> Unit = {},
    onStoryOpened: (Long, Int) -> Unit = { _, _ -> },
    onStoryClosed: (Long, Int) -> Unit = { _, _ -> },
    onOpenStoryChat: (Long) -> Unit = {}
) {
    val ext = LocalBlackExtendedColors.current
    val context = LocalContext.current
    var showNewChatSheet by remember { mutableStateOf(false) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var showCreateChannelDialog by remember { mutableStateOf(false) }
    var showOpenLinkDialog by remember { mutableStateOf(false) }
    var isSearchActive by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var actionTargetChat by remember { mutableStateOf<ChatSummary?>(null) }
    var leaveConfirmChat by remember { mutableStateOf<ChatSummary?>(null) }
    var activeStoryCircleChatId by remember { mutableStateOf<Long?>(null) }

    BackHandler(enabled = isSearchActive) {
        isSearchActive = false
        onSearchQueryChange("")
    }

    val totalPendingUploads = state.activeUploadCount + state.queuedUploadCount
    val readyState = state.tdLibAuthState as? TdLibAuthState.Ready
    val tgReady = readyState != null

    val headerSubtitle = when {
        !state.isNetworkOnline -> "Waiting for network..."
        state.isRefreshing -> "Updating..."
        readyState == null -> "Tap to sign in to Telegram"
        state.tdLibConnectionState != TdLibConnectionState.READY -> "${state.tdLibConnectionState.label}..."
        else -> null
    }

    Scaffold(
        containerColor = ext.voidBackground,
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                BlackMastheadBar(
                    title = stringResource(R.string.app_name),
                    subtitle = headerSubtitle,
                    showMenu = true,
                    onMenuClick = onOpenDrawer,
                    isSearchActive = isSearchActive,
                    searchQuery = state.searchQuery,
                    searchPlaceholder = "Search",
                    searchTestTag = "home_search_input",
                    onSearchQueryChange = onSearchQueryChange,
                    onCloseSearch = {
                        isSearchActive = false
                        onSearchQueryChange("")
                    },
                    actions = {
                        if (totalPendingUploads > 0) {
                            IconButton(
                                onClick = onOpenUploadManager,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("home_top_uploads_btn")
                            ) {
                                BadgedBox(
                                    badge = {
                                        Badge(containerColor = ext.cyanAccent, contentColor = Color(0xFF061018)) {
                                            Text(totalPendingUploads.toString())
                                        }
                                    }
                                ) {
                                    Icon(Icons.Filled.CloudUpload, contentDescription = "Transfer Queue", tint = ext.cyanAccent)
                                }
                            }
                        }
                        IconButton(
                            onClick = { isSearchActive = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("home_search_toggle_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Search chats",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("home_overflow_menu_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = "More options",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Refresh Chats") },
                                    onClick = {
                                        menuExpanded = false
                                        onRefreshChats()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (tgReady) "Telegram Account" else "Sign In to Telegram") },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenTelegramAuth()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Settings") },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenSettings()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Transfer Queue") },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenUploadManager()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("BLACK VIDEO PLAYER") },
                                    leadingIcon = { Icon(Icons.Filled.Movie, contentDescription = null, tint = ext.cyanAccent) },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenVideoPlayer()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Architecture & Security") },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenArchitecture()
                                    }
                                )
                            }
                        }
                    }
                )

                HomeModeSelectorBar(
                    selectedMode = state.selectedMode,
                    unreadCount = state.totalUnreadCount,
                    secretChatCount = state.secretChatCount,
                    onSelectMode = onSelectWorkspaceMode
                )
                HorizontalDivider(thickness = 0.6.dp, color = ext.divider)
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNewChatSheet = true },
                shape = CircleShape,
                containerColor = ext.cyanAccent,
                contentColor = if (ext.isDark) Color(0xFF061018) else Color.White,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = if (hasFloatingBottomBar) 76.dp else 0.dp)
                    .testTag("home_new_chat_fab")
            ) {
                Icon(Icons.Filled.Edit, contentDescription = "New Message")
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
                contentPadding = PaddingValues(bottom = if (hasFloatingBottomBar) 128.dp else 96.dp)
            ) {
                if (!tgReady) {
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenTelegramAuth() }
                                .testTag("open_telegram_auth_btn"),
                            color = ext.cyanAccent.copy(alpha = if (ext.isDark) 0.12f else 0.10f)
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
                                        color = ext.cyanAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = when (val auth = state.tdLibAuthState) {
                                            is TdLibAuthState.EnvironmentIncomplete -> auth.detail
                                            is TdLibAuthState.WaitCode -> "Enter OTP code sent to ${auth.phoneNumberMasked}"
                                            is TdLibAuthState.WaitPassword -> "Enter your two-step verification password"
                                            else -> "Connect your phone number via TDLib MTProto"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.subtleText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "SIGN IN",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ext.cyanAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        HorizontalDivider(thickness = 0.6.dp, color = ext.divider)
                    }
                }

                if (state.actionBanner != null) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                            IntegrationBanner(
                                title = "Telegram Sync",
                                body = state.actionBanner,
                                tone = BannerTone.WARNING,
                                onDismiss = onDismissBanner
                            )
                        }
                    }
                }

                if (tgReady &&
                    state.activeStoryCircles.isNotEmpty() &&
                    state.searchQuery.isBlank() &&
                    state.selectedMode != HomeWorkspaceMode.BLACK
                ) {
                    item(key = "home_stories_rail") {
                        TelegramStoriesRail(
                            circles = state.activeStoryCircles,
                            onSelectCircle = { circle -> activeStoryCircleChatId = circle.chatId }
                        )
                        HorizontalDivider(thickness = 0.6.dp, color = ext.divider)
                    }
                }

                if (state.searchQuery.isBlank()) {
                    item(key = "home_dual_mode_spotlight") {
                        HomeDualModeSpotlightRow(
                            selectedMode = state.selectedMode,
                            unreadCount = state.totalUnreadCount,
                            activeUploadCount = totalPendingUploads,
                            secretChatCount = state.secretChatCount,
                            connectionLabel = state.tdLibConnectionState.label,
                            isTelegramReady = tgReady,
                            onSelectTelegramMode = { onSelectWorkspaceMode(HomeWorkspaceMode.TELEGRAM) },
                            onSelectBlackMode = { onSelectWorkspaceMode(HomeWorkspaceMode.BLACK) },
                            onOpenTelegramSection = onOpenTelegramSection,
                            onOpenBlackSection = onOpenBlackSection
                        )
                    }
                }

                val trimmedSearch = state.searchQuery.trim()
                val looksLikeTelegramLinkOrHandle = tgReady && trimmedSearch.length >= 4 && (
                    trimmedSearch.startsWith("@") ||
                        trimmedSearch.contains("t.me/", ignoreCase = true) ||
                        trimmedSearch.contains("telegram.me/", ignoreCase = true) ||
                        trimmedSearch.startsWith("tg://", ignoreCase = true) ||
                        trimmedSearch.startsWith("https://", ignoreCase = true)
                    )
                if (looksLikeTelegramLinkOrHandle) {
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onOpenTelegramLink(trimmedSearch) }
                                .testTag("home_open_direct_link_btn"),
                            shape = RoundedCornerShape(14.dp),
                            color = ext.cyanAccent.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, ext.cyanAccent.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.SmartToy, contentDescription = null, tint = ext.cyanAccent)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Open Bot / Telegram Link",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ext.cyanAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = trimmedSearch,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text("OPEN", style = MaterialTheme.typography.labelLarge, color = ext.cyanAccent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (state.selectedMode == HomeWorkspaceMode.BLACK) {
                    item(key = "home_black_console") {
                        HomeBlackModeConsole(
                            activeUploadCount = totalPendingUploads,
                            secretChatCount = state.secretChatCount,
                            onOpenBlackSection = onOpenBlackSection,
                            onOpenSecretContacts = onOpenSecretContacts,
                            onOpenVideoPlayer = onOpenVideoPlayer,
                            onOpenCalls = onOpenCalls,
                            onOpenSavedMessages = onOpenSavedMessages,
                            onOpenUploadManager = onOpenUploadManager,
                            onOpenArchitecture = onOpenArchitecture
                        )
                    }
                    if (state.secretChats.isEmpty()) {
                        item(key = "home_black_secret_empty") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "No secret chats yet",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Secret chats use device-only MTProto encryption and stay off Telegram cloud servers.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.subtleText
                                )
                                Button(
                                    onClick = onOpenSecretContacts,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ext.cyanAccent,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("home_black_start_secret_btn")
                                ) {
                                    Text("Start Secret Chat", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        items(state.secretChats, key = { "secret_${it.id}" }) { chat ->
                            BlackSignalCard(
                                chat = chat,
                                showTypeTag = true,
                                onClick = { onOpenChat(chat) },
                                onLongClick = { actionTargetChat = chat },
                                onActionsClick = { actionTargetChat = chat },
                                actionsTestTag = "home_secret_chat_actions_btn_${chat.id}",
                                modifier = Modifier.testTag("home_secret_chat_${chat.id}")
                            )
                        }
                    }
                } else {
                    if (state.selectedMode == HomeWorkspaceMode.TELEGRAM && state.searchQuery.isBlank()) {
                        item(key = "home_telegram_shortcut") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.telegram_mode_subtitle),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.telegramAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = onOpenTelegramSection,
                                    modifier = Modifier.testTag("home_open_telegram_section_btn")
                                ) {
                                    Text(
                                        text = stringResource(R.string.home_open_telegram_section),
                                        color = ext.telegramAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    item(key = "home_folder_tabs") {
                        TelegramFolderTabStrip(
                            selectedFilter = state.selectedFilter,
                            totalUnreadCount = state.totalUnreadCount,
                            cloudFolders = state.chatFolders,
                            selectedCloudFolderId = state.selectedFolderId,
                            onSelectFilter = onSelectFilter,
                            onSelectCloudFolder = onSelectCloudFolder
                        )
                    }

                    if (state.recentChats.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 28.dp, vertical = 48.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(CircleShape)
                                        .background(ext.cyanAccent.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Forum,
                                        contentDescription = null,
                                        tint = ext.cyanAccent,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                                Text(
                                    text = if (!tgReady) "Welcome to BLACK MESSENGER" else "No chats yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = when {
                                        !tgReady -> "Sign in with your Telegram phone number to load your chats, groups, and channels."
                                        state.searchQuery.isNotBlank() -> "No chats matching \"${state.searchQuery}\"."
                                        else -> "Tap the pencil button below to message a contact or start a secret chat."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.subtleText
                                )
                                Button(
                                    onClick = if (!tgReady) onOpenTelegramAuth else onOpenContacts,
                                    shape = RoundedCornerShape(20.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ext.cyanAccent,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                ) {
                                    Text(if (!tgReady) "Start Messaging" else "Browse Contacts", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        items(state.recentChats, key = { it.id }) { chat ->
                            BlackSignalCard(
                                chat = chat,
                                showTypeTag = false,
                                onClick = { onOpenChat(chat) },
                                onLongClick = { actionTargetChat = chat },
                                onActionsClick = { actionTargetChat = chat },
                                actionsTestTag = "home_chat_actions_btn_${chat.id}",
                                modifier = Modifier.testTag("home_recent_chat_${chat.id}")
                            )
                        }
                    }
                }

                if (state.isSearchingPublic || state.publicSearchResults.isNotEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ext.elevatedSurface.copy(alpha = 0.5f))
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            SectionHeader(
                                title = "Global Search",
                                subtitle = if (state.isSearchingPublic) "Searching Telegram..." else "${state.publicSearchResults.size} public chats"
                            )
                        }
                    }
                    items(state.publicSearchResults, key = { "public_${it.id}" }) { chat ->
                        BlackSignalCard(
                            chat = chat,
                            showTypeTag = true,
                            onClick = { onOpenChat(chat) },
                            modifier = Modifier.testTag("home_public_chat_${chat.id}")
                        )
                    }
                }
            }
        }
    }

    actionTargetChat?.let { target ->
        ModalBottomSheet(
            onDismissRequest = { actionTargetChat = null },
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
                TelegramSheetOptionRow(
                    icon = Icons.Filled.PushPin,
                    title = if (target.isPinned) "Unpin" else "Pin to Top",
                    tint = ext.cyanAccent,
                    testTag = "chat_action_pin",
                    onClick = {
                        onTogglePin(target)
                        actionTargetChat = null
                    }
                )
                TelegramSheetOptionRow(
                    icon = if (target.unreadCount > 0) Icons.Filled.MarkChatRead else Icons.Filled.MarkChatUnread,
                    title = if (target.unreadCount > 0) "Mark as Read" else "Mark as Unread",
                    tint = ext.telegramAccent,
                    testTag = "chat_action_unread",
                    onClick = {
                        onToggleMarkUnread(target)
                        actionTargetChat = null
                    }
                )
                TelegramSheetOptionRow(
                    icon = Icons.AutoMirrored.Filled.VolumeOff,
                    title = if (target.isMuted) "Unmute Notifications" else "Mute Notifications",
                    tint = ext.subtleText,
                    testTag = "chat_action_mute",
                    onClick = {
                        onToggleMute(target)
                        actionTargetChat = null
                    }
                )
                TelegramSheetOptionRow(
                    icon = Icons.Filled.Public,
                    title = if (target.isArchived) "Unarchive Chat" else "Archive Chat",
                    tint = ext.subtleText,
                    testTag = "chat_action_archive",
                    onClick = {
                        onToggleArchive(target)
                        actionTargetChat = null
                    }
                )
                if (target.chatType == ChatType.GROUP || target.chatType == ChatType.CHANNEL) {
                    TelegramSheetOptionRow(
                        icon = Icons.AutoMirrored.Filled.ExitToApp,
                        title = "Leave ${target.chatType.label}",
                        tint = ext.danger,
                        testTag = "chat_action_leave",
                        onClick = {
                            actionTargetChat = null
                            leaveConfirmChat = target
                        }
                    )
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

    if (showNewChatSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNewChatSheet = false },
            containerColor = ext.cardSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp)
            ) {
                Text(
                    text = "New Message",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                HorizontalDivider(thickness = 0.6.dp, color = ext.divider)
                TelegramSheetOptionRow(
                    icon = Icons.Filled.Bookmark,
                    title = "Saved Messages",
                    tint = ext.cyanAccent,
                    testTag = "home_sheet_saved_messages_btn",
                    onClick = {
                        showNewChatSheet = false
                        onOpenSavedMessages()
                    }
                )
                TelegramSheetOptionRow(
                    icon = Icons.Filled.Group,
                    title = "New Group",
                    tint = ext.telegramAccent,
                    testTag = "home_sheet_new_group_btn",
                    onClick = {
                        showNewChatSheet = false
                        if (tgReady) showCreateGroupDialog = true else onOpenTelegramAuth()
                    }
                )
                TelegramSheetOptionRow(
                    icon = Icons.Filled.Campaign,
                    title = "New Channel",
                    tint = ext.warning,
                    testTag = "home_sheet_new_channel_btn",
                    onClick = {
                        showNewChatSheet = false
                        if (tgReady) showCreateChannelDialog = true else onOpenTelegramAuth()
                    }
                )
                TelegramSheetOptionRow(
                    icon = Icons.Filled.Lock,
                    title = "New Secret Chat",
                    tint = ext.success,
                    testTag = "home_sheet_secret_btn",
                    onClick = {
                        showNewChatSheet = false
                        onOpenSecretContacts()
                    }
                )
                TelegramSheetOptionRow(
                    icon = Icons.Filled.Contacts,
                    title = "Select Contact",
                    tint = ext.cyanAccent,
                    testTag = "home_sheet_contacts_btn",
                    onClick = {
                        showNewChatSheet = false
                        onOpenContacts()
                    }
                )
                TelegramSheetOptionRow(
                    icon = Icons.Filled.Public,
                    title = "Search Public Channels & Bots",
                    tint = ext.telegramAccent,
                    testTag = "home_sheet_public_search_btn",
                    onClick = {
                        showNewChatSheet = false
                        isSearchActive = true
                    }
                )
                TelegramSheetOptionRow(
                    icon = Icons.Filled.Link,
                    title = "Open @Bot / t.me Link",
                    tint = ext.cyanAccent,
                    testTag = "home_sheet_open_link_btn",
                    onClick = {
                        showNewChatSheet = false
                        if (tgReady) showOpenLinkDialog = true else onOpenTelegramAuth()
                    }
                )
                TelegramSheetOptionRow(
                    icon = Icons.Filled.Forum,
                    title = "Browse All Folders",
                    tint = ext.subtleText,
                    testTag = "home_sheet_chats_btn",
                    onClick = {
                        showNewChatSheet = false
                        onOpenChats()
                    }
                )
                TelegramSheetOptionRow(
                    icon = Icons.Filled.Call,
                    title = "Calls & Dialer",
                    tint = ext.subtleText,
                    testTag = "home_sheet_calls_btn",
                    onClick = {
                        showNewChatSheet = false
                        onOpenCalls()
                    }
                )
            }
        }
    }

    if (showCreateGroupDialog) {
        var groupTitle by remember(showCreateGroupDialog) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateGroupDialog = false },
            containerColor = ext.elevatedSurface,
            title = { Text("New Telegram Group") },
            text = {
                OutlinedTextField(
                    value = groupTitle,
                    onValueChange = { groupTitle = it },
                    label = { Text("Group Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_group_title_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = groupTitle.trim()
                        if (clean.isNotEmpty()) {
                            showCreateGroupDialog = false
                            onCreateGroupChat(clean)
                        }
                    },
                    enabled = groupTitle.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.cyanAccent,
                        contentColor = if (ext.isDark) Color(0xFF061018) else Color.White
                    ),
                    modifier = Modifier.testTag("create_group_confirm_btn")
                ) {
                    Text("Create Group")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateGroupDialog = false }) {
                    Text("Cancel", color = ext.subtleText)
                }
            }
        )
    }

    if (showCreateChannelDialog) {
        var channelTitle by remember(showCreateChannelDialog) { mutableStateOf("") }
        var channelDesc by remember(showCreateChannelDialog) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateChannelDialog = false },
            containerColor = ext.elevatedSurface,
            title = { Text("New Telegram Channel") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = channelTitle,
                        onValueChange = { channelTitle = it },
                        label = { Text("Channel Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_channel_title_input")
                    )
                    OutlinedTextField(
                        value = channelDesc,
                        onValueChange = { channelDesc = it },
                        label = { Text("Description (Optional)") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = channelTitle.trim()
                        if (clean.isNotEmpty()) {
                            showCreateChannelDialog = false
                            onCreateChannel(clean, channelDesc.trim())
                        }
                    },
                    enabled = channelTitle.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.cyanAccent,
                        contentColor = if (ext.isDark) Color(0xFF061018) else Color.White
                    ),
                    modifier = Modifier.testTag("create_channel_confirm_btn")
                ) {
                    Text("Create Channel")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateChannelDialog = false }) {
                    Text("Cancel", color = ext.subtleText)
                }
            }
        )
    }

    if (showOpenLinkDialog) {
        var linkInput by remember(showOpenLinkDialog) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showOpenLinkDialog = false },
            containerColor = ext.elevatedSurface,
            title = { Text("Open Telegram Bot or Link") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter @bot_username, t.me/link?start=..., or a group/channel invite link.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.subtleText
                    )
                    OutlinedTextField(
                        value = linkInput,
                        onValueChange = { linkInput = it },
                        label = { Text("@username or https://t.me/...") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_link_dialog_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = linkInput.trim()
                        if (clean.isNotEmpty()) {
                            showOpenLinkDialog = false
                            onOpenTelegramLink(clean)
                        }
                    },
                    enabled = linkInput.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.cyanAccent,
                        contentColor = if (ext.isDark) Color(0xFF061018) else Color.White
                    ),
                    modifier = Modifier.testTag("open_link_dialog_confirm_btn")
                ) {
                    Text("Open")
                }
            },
            dismissButton = {
                TextButton(onClick = { showOpenLinkDialog = false }) {
                    Text("Cancel", color = ext.subtleText)
                }
            }
        )
    }

    state.activeWebApp?.let { launch ->
        TelegramWebAppDialog(
            launch = launch,
            onClose = onCloseWebApp,
            onOpenExternal = { externalUrl ->
                if (com.example.ui.chatdetail.isTelegramLinkUrl(externalUrl)) {
                    onCloseWebApp()
                    onOpenTelegramLink(externalUrl)
                } else {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(externalUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }.onFailure {
                        Toast.makeText(context, "No browser app found for $externalUrl", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onOpenTelegramLink = { tgUrl ->
                onCloseWebApp()
                onOpenTelegramLink(tgUrl)
            },
            onSendWebAppData = onSendWebAppData
        )
    }

    val openedStoryCircle = activeStoryCircleChatId?.let { cid ->
        state.activeStoryCircles.firstOrNull { it.chatId == cid }
    }
    if (openedStoryCircle != null) {
        TelegramStoryViewerDialog(
            circle = openedStoryCircle,
            onStoryOpened = onStoryOpened,
            onStoryClosed = onStoryClosed,
            onOpenChat = onOpenStoryChat,
            onDismiss = { activeStoryCircleChatId = null }
        )
    }
}

@Composable
private fun TelegramStoriesRail(
    circles: List<TdLibChatStoryCircleUi>,
    onSelectCircle: (TdLibChatStoryCircleUi) -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ext.topBarSurface.copy(alpha = 0.55f))
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.stories_section_title),
            style = MaterialTheme.typography.labelMedium,
            color = ext.cyanAccent,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("home_stories_row"),
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(circles, key = { it.chatId }) { circle ->
                Column(
                    modifier = Modifier
                        .width(68.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectCircle(circle) }
                        .testTag("story_circle_${circle.chatId}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val ringBrush = if (circle.hasUnread) {
                        Brush.linearGradient(listOf(ext.cyanAccent, Color(0xFF10B981)))
                    } else {
                        Brush.linearGradient(listOf(ext.subtleText.copy(alpha = 0.45f), ext.subtleText.copy(alpha = 0.45f)))
                    }
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .border(width = 2.2.dp, brush = ringBrush, shape = CircleShape)
                            .padding(3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BlackMonogramTile(
                            name = circle.title,
                            sizeDp = 50,
                            photoPath = circle.avatarPath
                        )
                    }
                    Text(
                        text = circle.title,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (circle.hasUnread) MaterialTheme.colorScheme.onSurface else ext.subtleText,
                        fontWeight = if (circle.hasUnread) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun TelegramFolderTabStrip(
    selectedFilter: ChatFeedFilter,
    totalUnreadCount: Int,
    cloudFolders: List<TdLibChatFolderUi>,
    selectedCloudFolderId: Int?,
    onSelectFilter: (ChatFeedFilter) -> Unit,
    onSelectCloudFolder: (Int?) -> Unit
) {
    val ext = LocalBlackExtendedColors.current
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
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            ChatFeedFilter.entries.forEach { filter ->
                val selected = selectedCloudFolderId == null && selectedFilter == filter
                Column(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("home_filter_${filter.name.lowercase()}")
                        .clickable { onSelectFilter(filter) }
                        .padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (selected) ext.cyanAccent else ext.subtleText,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                        if (filter == ChatFeedFilter.UNREAD && totalUnreadCount > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) ext.cyanAccent else ext.subtleText.copy(alpha = 0.4f))
                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = totalUnreadCount.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (ext.isDark && selected) Color(0xFF061018) else Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                            .background(if (selected) ext.cyanAccent else Color.Transparent)
                    )
                }
            }

            cloudFolders.forEach { folder ->
                val selected = selectedCloudFolderId == folder.id
                Column(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("home_cloud_folder_${folder.id}")
                        .clickable { onSelectCloudFolder(folder.id) }
                        .padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = folder.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (selected) ext.cyanAccent else ext.subtleText,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(36.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                            .background(if (selected) ext.cyanAccent else Color.Transparent)
                    )
                }
            }
        }
        HorizontalDivider(thickness = 0.6.dp, color = ext.divider)
    }
}

@Composable
private fun TelegramSheetOptionRow(
    icon: ImageVector,
    title: String,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .clickable { onClick() }
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = title, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenDarkPreview() {
    BlackMessengerTheme(themePreference = ThemePreference.DARK) {
        HomeContent(
            state = HomeUiState(
                tdLibAuthState = TdLibAuthState.Ready("Yeasin Ali", "+880••••12", username = "yeasin_ali"),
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
            onOpenChat = {}
        )
    }
}
