package com.example.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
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
import com.example.core.designsystem.BlackSignalCard
import com.example.core.designsystem.IntegrationBanner
import com.example.core.designsystem.SectionHeader
import com.example.core.designsystem.SignalPulseDot
import com.example.core.model.ChatSummary
import com.example.core.model.SystemMode
import com.example.core.model.ThemePreference
import com.example.tdlib.TdLibAuthState
import com.example.ui.theme.BlackMessengerTheme
import com.example.ui.theme.LocalBlackExtendedColors

@Composable
fun HomeScreen(
    onOpenTelegramChats: () -> Unit,
    onOpenBlackChats: () -> Unit,
    onOpenTelegramAuth: () -> Unit,
    onOpenBlackAuth: () -> Unit,
    onOpenUploadManager: () -> Unit,
    onOpenArchitecture: () -> Unit,
    onOpenContacts: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProfile: () -> Unit = {},
    onOpenCalls: () -> Unit = {},
    onOpenChat: (ChatSummary) -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    HomeContent(
        state = state,
        onSelectActiveMode = viewModel::selectActiveMode,
        onSearchQueryChange = viewModel::updateSearchQuery,
        onToggleDemoChats = viewModel::toggleDemoChats,
        onOpenTelegramChats = onOpenTelegramChats,
        onOpenBlackChats = onOpenBlackChats,
        onOpenTelegramAuth = onOpenTelegramAuth,
        onOpenBlackAuth = onOpenBlackAuth,
        onOpenUploadManager = onOpenUploadManager,
        onOpenArchitecture = onOpenArchitecture,
        onOpenContacts = onOpenContacts,
        onOpenSettings = onOpenSettings,
        onOpenProfile = onOpenProfile,
        onOpenCalls = onOpenCalls,
        onOpenChat = onOpenChat
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeContent(
    state: HomeUiState,
    onSelectActiveMode: (SystemMode) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleDemoChats: (Boolean) -> Unit,
    onOpenTelegramChats: () -> Unit,
    onOpenBlackChats: () -> Unit,
    onOpenTelegramAuth: () -> Unit,
    onOpenBlackAuth: () -> Unit,
    onOpenUploadManager: () -> Unit,
    onOpenArchitecture: () -> Unit,
    onOpenContacts: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProfile: () -> Unit = {},
    onOpenCalls: () -> Unit = {},
    onOpenChat: (ChatSummary) -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    var showNewChatSheet by remember { mutableStateOf(false) }
    var isSearchActive by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var selectedFilterIndex by remember { mutableIntStateOf(0) } // 0=All, 1=Telegram, 2=BLACK, 3=Unread

    val totalPendingUploads = state.activeUploadCount + state.queuedUploadCount
    val visibleChats = remember(state.recentChats, selectedFilterIndex) {
        when (selectedFilterIndex) {
            1 -> state.recentChats.filter { it.mode == SystemMode.TELEGRAM }
            2 -> state.recentChats.filter { it.mode == SystemMode.BLACK }
            3 -> state.recentChats.filter { it.unreadCount > 0 }
            else -> state.recentChats
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.voidBackground)
    ) {
        val isCompactScreen = maxWidth < 600.dp

        Scaffold(
            containerColor = ext.voidBackground,
            topBar = {
                BlackMastheadBar(
                    title = stringResource(R.string.app_name),
                    subtitle = if (!state.isNetworkOnline) {
                        "OFFLINE · RECOVERY ARMED"
                    } else {
                        "${state.userProfile.displayName.uppercase()} · DUAL ENGINE"
                    },
                    isSearchActive = isSearchActive,
                    searchQuery = state.searchQuery,
                    searchPlaceholder = "Search BLACK & TDLib signals...",
                    searchTestTag = "home_search_input",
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
                                .testTag("home_search_toggle_btn")
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = "Search signals", tint = ext.cyanAccent)
                        }
                        if (totalPendingUploads > 0) {
                            IconButton(
                                onClick = onOpenUploadManager,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("home_top_uploads_btn")
                            ) {
                                BadgedBox(
                                    badge = {
                                        Badge(containerColor = ext.cyanAccent, contentColor = Color(0xFF05070A)) {
                                            Text(totalPendingUploads.toString())
                                        }
                                    }
                                ) {
                                    Icon(Icons.Filled.CloudUpload, contentDescription = "BLACK Transfer", tint = ext.cyanAccent)
                                }
                            }
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("home_settings_btn")
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = "BLACK Settings", tint = ext.subtleText)
                        }
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .size(34.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .border(1.dp, ext.cyanAccent.copy(alpha = 0.6f), RoundedCornerShape(11.dp))
                                .testTag("home_profile_avatar_btn")
                                .clickable { onOpenProfile() }
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_avatar_yeasin),
                                contentDescription = "Open BLACK Profile",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("home_overflow_menu_btn")
                            ) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "More options", tint = ext.subtleText)
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Telegram TDLib Login") },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenTelegramAuth()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("BLACK Mode Account") },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenBlackAuth()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("BLACK Transfer Queue") },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenUploadManager()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("BLACK Voice & Video Calls") },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenCalls()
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
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = { showNewChatSheet = true },
                    shape = RoundedCornerShape(18.dp),
                    containerColor = ext.cyanAccent,
                    contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
                    modifier = Modifier
                        .then(if (isCompactScreen) Modifier.navigationBarsPadding().padding(bottom = 78.dp) else Modifier)
                        .testTag("home_new_chat_fab"),
                    icon = { Icon(Icons.Filled.Add, contentDescription = "New Signal") },
                    text = { Text("New Signal", fontWeight = FontWeight.Bold) }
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
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = if (isCompactScreen) 156.dp else 88.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Dual-Engine Telemetry Modules
                    item {
                        val tgReady = state.tdLibAuthState is TdLibAuthState.Ready
                        val blkReady = state.blackUsername != null
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HomeEngineTile(
                                title = "BLACK ENGINE",
                                status = state.blackUsername?.let { "@$it · ${if (state.blackWsConnected) "WSS LIVE" else "REST"}" }
                                    ?: "Tap to sign in",
                                icon = Icons.Filled.Hub,
                                accent = ext.cyanAccent,
                                isLive = blkReady,
                                onClick = if (blkReady) onOpenBlackChats else onOpenBlackAuth,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag(if (blkReady) "open_black_chats_card" else "open_black_auth_btn")
                            )
                            HomeEngineTile(
                                title = "TELEGRAM TDLIB",
                                status = if (tgReady) state.tdLibConnectionState.label else "Auth via OTP",
                                icon = Icons.AutoMirrored.Filled.Send,
                                accent = ext.telegramAccent,
                                isLive = tgReady,
                                onClick = if (tgReady) onOpenTelegramChats else onOpenTelegramAuth,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag(if (tgReady) "open_telegram_chats_card" else "open_telegram_auth_btn")
                            )
                        }
                    }

                    // Signal Filter & Demo Toggle Rail
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val filters = listOf(
                                Triple(0, "All Signals", "mode_switch_all"),
                                Triple(1, "Telegram", "mode_switch_telegram"),
                                Triple(2, "BLACK", "mode_switch_black"),
                                Triple(3, "Unread (${state.totalUnreadCount})", "mode_switch_unread")
                            )
                            filters.forEach { (idx, label, tag) ->
                                val selected = selectedFilterIndex == idx
                                val accent = if (idx == 1) ext.telegramAccent else ext.cyanAccent
                                HomeFilterCapsule(
                                    label = label,
                                    selected = selected,
                                    accent = accent,
                                    onClick = {
                                        selectedFilterIndex = idx
                                        when (idx) {
                                            1 -> onSelectActiveMode(SystemMode.TELEGRAM)
                                            2 -> onSelectActiveMode(SystemMode.BLACK)
                                        }
                                    },
                                    modifier = Modifier.testTag(tag)
                                )
                            }
                            HomeFilterCapsule(
                                label = if (state.showDemoChats) "Demo: ON" else "Demo: OFF",
                                selected = state.showDemoChats,
                                accent = ext.warning,
                                onClick = { onToggleDemoChats(!state.showDemoChats) },
                                modifier = Modifier.testTag("home_demo_switch")
                            )
                        }
                    }

                    if (state.showDemoChats) {
                        item {
                            IntegrationBanner(
                                title = "Sample Threads Visible",
                                body = "Cards tagged [DEMO] preview BLACK CONVERSATIONS offline. Toggle 'Demo' above or sign into either engine for live traffic.",
                                tone = BannerTone.INFO
                            )
                        }
                    }

                    item {
                        SectionHeader(
                            title = "Transmission Feed",
                            subtitle = "${visibleChats.size} active threads · ${state.totalUnreadCount} unread"
                        )
                    }

                    if (visibleChats.isEmpty()) {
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
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Forum,
                                        contentDescription = null,
                                        tint = ext.cyanAccent,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Text(
                                        text = "No transmissions yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (state.searchQuery.isNotBlank()) {
                                            "No signals match \"${state.searchQuery}\"."
                                        } else {
                                            "Use New Signal below or connect Telegram TDLib / BLACK Mode above."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.subtleText
                                    )
                                }
                            }
                        }
                    } else {
                        items(visibleChats, key = { "${it.mode.name}_${it.id}" }) { chat ->
                            BlackSignalCard(
                                chat = chat,
                                showEngineTag = selectedFilterIndex == 0 || selectedFilterIndex == 3,
                                onClick = { onOpenChat(chat) },
                                modifier = Modifier.testTag("home_recent_chat_${chat.id}")
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewChatSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNewChatSheet = false },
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
                    text = "INITIATE SIGNAL",
                    style = MaterialTheme.typography.labelLarge,
                    color = ext.cyanAccent,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )
                NewSignalActionCard(
                    icon = Icons.Filled.Hub,
                    title = "BLACK Engine Console",
                    subtitle = state.blackUsername?.let { "Signed in as @$it" } ?: "Open BLACK chats, groups & channels",
                    accent = ext.cyanAccent,
                    onClick = {
                        showNewChatSheet = false
                        onOpenBlackChats()
                    },
                    testTag = "open_black_chats_btn"
                )
                NewSignalActionCard(
                    icon = Icons.AutoMirrored.Filled.Send,
                    title = "Telegram TDLib Console",
                    subtitle = if (state.tdLibAuthState is TdLibAuthState.Ready) "Connected via MTProto" else "Open Telegram chats or sign in",
                    accent = ext.telegramAccent,
                    onClick = {
                        showNewChatSheet = false
                        onOpenTelegramChats()
                    },
                    testTag = "open_telegram_chats_btn"
                )
                NewSignalActionCard(
                    icon = Icons.Filled.Contacts,
                    title = "BLACK Connect Directory",
                    subtitle = "Browse Telegram, BLACK & local device contacts",
                    accent = ext.success,
                    onClick = {
                        showNewChatSheet = false
                        onOpenContacts()
                    },
                    testTag = "home_sheet_contacts_btn"
                )
                NewSignalActionCard(
                    icon = Icons.Filled.Call,
                    title = "BLACK Voice & Video Calls",
                    subtitle = "Dial BLACK peers via WebRTC & inspect call history",
                    accent = ext.cyanAccent,
                    onClick = {
                        showNewChatSheet = false
                        onOpenCalls()
                    },
                    testTag = "home_sheet_calls_btn"
                )
                NewSignalActionCard(
                    icon = Icons.Filled.Forum,
                    title = "Inspect Demo Conversation",
                    subtitle = "Preview original BLACK transmission blocks & composer",
                    accent = ext.warning,
                    onClick = {
                        showNewChatSheet = false
                        onOpenChat(HomeViewModel.demoRecentChats().first())
                    },
                    testTag = "home_sheet_demo_btn"
                )
            }
        }
    }
}

@Composable
private fun HomeEngineTile(
    title: String,
    status: String,
    icon: ImageVector,
    accent: Color,
    isLive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .clickable { onClick() },
        shape = MaterialTheme.shapes.large,
        color = ext.cardSurface,
        border = BorderStroke(1.dp, if (isLive) accent.copy(alpha = 0.45f) else ext.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(17.dp))
                }
                SignalPulseDot(color = if (isLive) ext.success else accent, isActive = isLive)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = status,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HomeFilterCapsule(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .minimumInteractiveComponentSize()
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent.copy(alpha = 0.16f) else ext.cardSurface,
        border = BorderStroke(1.dp, if (selected) accent else ext.cardBorder)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) accent else ext.subtleText,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun NewSignalActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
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
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.subtleText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenDarkPreview() {
    BlackMessengerTheme(themePreference = ThemePreference.DARK) {
        HomeContent(
            state = HomeUiState(
                activeMode = SystemMode.BLACK,
                recentChats = HomeViewModel.demoRecentChats(),
                totalUnreadCount = 7,
                blackUsername = "yeasin_ali",
                blackWsConnected = true
            ),
            onSelectActiveMode = {},
            onSearchQueryChange = {},
            onToggleDemoChats = {},
            onOpenTelegramChats = {},
            onOpenBlackChats = {},
            onOpenTelegramAuth = {},
            onOpenBlackAuth = {},
            onOpenUploadManager = {},
            onOpenArchitecture = {},
            onOpenContacts = {},
            onOpenSettings = {},
            onOpenChat = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenLightPreview() {
    BlackMessengerTheme(themePreference = ThemePreference.LIGHT) {
        HomeContent(
            state = HomeUiState(
                activeMode = SystemMode.TELEGRAM,
                recentChats = HomeViewModel.demoRecentChats(),
                totalUnreadCount = 7
            ),
            onSelectActiveMode = {},
            onSearchQueryChange = {},
            onToggleDemoChats = {},
            onOpenTelegramChats = {},
            onOpenBlackChats = {},
            onOpenTelegramAuth = {},
            onOpenBlackAuth = {},
            onOpenUploadManager = {},
            onOpenArchitecture = {},
            onOpenContacts = {},
            onOpenSettings = {},
            onOpenChat = {}
        )
    }
}
