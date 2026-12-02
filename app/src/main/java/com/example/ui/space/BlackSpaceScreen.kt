package com.example.ui.space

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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.core.designsystem.BlackMastheadBar
import com.example.core.designsystem.BlackSignalCard
import com.example.core.designsystem.SectionHeader
import com.example.core.designsystem.SignalPulseDot
import com.example.core.model.ChatSummary
import com.example.core.model.SystemMode
import com.example.core.model.ThemePreference
import com.example.ui.chats.ChatListViewModel
import com.example.ui.theme.BlackMessengerTheme
import com.example.ui.theme.LocalBlackExtendedColors

@Composable
fun BlackSpaceScreen(
    onOpenChat: (ChatSummary) -> Unit,
    onOpenTelegramConsole: () -> Unit,
    onOpenBlackConsole: () -> Unit,
    viewModel: BlackSpaceViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    BlackSpaceContent(
        state = state,
        onSearchQueryChange = viewModel::updateSearchQuery,
        onSelectTypeFilter = viewModel::selectTypeFilter,
        onSelectModeFilter = viewModel::selectModeFilter,
        onToggleDemoSpaces = viewModel::toggleDemoSpaces,
        onOpenChat = onOpenChat,
        onOpenTelegramConsole = onOpenTelegramConsole,
        onOpenBlackConsole = onOpenBlackConsole
    )
}

@Composable
fun BlackSpaceContent(
    state: BlackSpaceUiState,
    onSearchQueryChange: (String) -> Unit,
    onSelectTypeFilter: (SpaceTypeFilter) -> Unit,
    onSelectModeFilter: (SystemMode?) -> Unit,
    onToggleDemoSpaces: (Boolean) -> Unit,
    onOpenChat: (ChatSummary) -> Unit,
    onOpenTelegramConsole: () -> Unit,
    onOpenBlackConsole: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    var isSearchActive by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = ext.voidBackground,
        topBar = {
            BlackMastheadBar(
                title = "BLACK SPACE",
                subtitle = "${state.groupCount} GROUPS · ${state.channelCount} CHANNELS",
                isSearchActive = isSearchActive,
                searchQuery = state.searchQuery,
                searchPlaceholder = "Search spaces, groups or channels...",
                searchTestTag = "space_search_input",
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
                            .testTag("space_search_btn")
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = "Search spaces", tint = ext.cyanAccent)
                    }
                    IconButton(
                        onClick = { onToggleDemoSpaces(!state.showDemoSpaces) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("space_demo_toggle_btn")
                    ) {
                        Icon(
                            imageVector = if (state.showDemoSpaces) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                            contentDescription = if (state.showDemoSpaces) "Hide demo spaces" else "Show demo spaces",
                            tint = if (state.showDemoSpaces) ext.cyanAccent else ext.subtleText
                        )
                    }
                }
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Dedicated Dual Engine Community Consoles
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EngineSpaceConsoleCard(
                            title = "BLACK CONSOLE",
                            status = state.blackUsername?.let { "@$it · ${if (state.blackWsConnected) "WSS LIVE" else "REST"}" }
                                ?: "Sign in / Create space",
                            icon = Icons.Filled.Hub,
                            accent = ext.cyanAccent,
                            isActive = state.blackWsConnected,
                            onClick = onOpenBlackConsole,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("space_black_console_btn")
                        )
                        EngineSpaceConsoleCard(
                            title = "TDLIB CONSOLE",
                            status = state.telegramStatusLabel,
                            icon = Icons.AutoMirrored.Filled.Send,
                            accent = ext.telegramAccent,
                            isActive = state.isTelegramReady,
                            onClick = onOpenTelegramConsole,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("space_telegram_console_btn")
                        )
                    }
                }

                // Filter Capsules
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SpaceTypeFilter.entries.forEach { filter ->
                                val selected = state.typeFilter == filter
                                SpacePill(
                                    label = filter.label,
                                    selected = selected,
                                    accent = ext.cyanAccent,
                                    onClick = { onSelectTypeFilter(filter) },
                                    modifier = Modifier.testTag("space_type_${filter.name.lowercase()}")
                                )
                            }
                            SpacePill(
                                label = "BLACK Only",
                                selected = state.modeFilter == SystemMode.BLACK,
                                accent = ext.cyanAccent,
                                onClick = {
                                    onSelectModeFilter(
                                        if (state.modeFilter == SystemMode.BLACK) null else SystemMode.BLACK
                                    )
                                }
                            )
                            SpacePill(
                                label = "TDLib Only",
                                selected = state.modeFilter == SystemMode.TELEGRAM,
                                accent = ext.telegramAccent,
                                onClick = {
                                    onSelectModeFilter(
                                        if (state.modeFilter == SystemMode.TELEGRAM) null else SystemMode.TELEGRAM
                                    )
                                }
                            )
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "Communities & Broadcasts",
                        subtitle = "${state.spaces.size} active nodes"
                    )
                }

                if (state.spaces.isEmpty()) {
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
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Filled.Group, contentDescription = null, tint = ext.cyanAccent)
                                    Icon(Icons.Filled.Campaign, contentDescription = null, tint = ext.telegramAccent)
                                }
                                Text(
                                    text = "No matching spaces",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Adjust filters, enable demo previews, or open the BLACK / TDLib consoles above to load live groups and channels.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.subtleText
                                )
                            }
                        }
                    }
                } else {
                    items(state.spaces, key = { "${it.mode.name}_${it.id}" }) { space ->
                        BlackSignalCard(
                            chat = space,
                            showEngineTag = true,
                            onClick = { onOpenChat(space) },
                            modifier = Modifier.testTag("space_card_${space.id}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EngineSpaceConsoleCard(
    title: String,
    status: String,
    icon: ImageVector,
    accent: Color,
    isActive: Boolean,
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
        border = BorderStroke(1.dp, accent.copy(alpha = 0.36f))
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
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(18.dp))
                }
                SignalPulseDot(color = accent, isActive = isActive)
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
private fun SpacePill(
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
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) accent else ext.subtleText,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun BlackSpaceDarkPreview() {
    BlackMessengerTheme(themePreference = ThemePreference.DARK) {
        BlackSpaceContent(
            state = BlackSpaceUiState(
                spaces = ChatListViewModel.sampleDemoChats(SystemMode.BLACK) +
                    ChatListViewModel.sampleDemoChats(SystemMode.TELEGRAM),
                groupCount = 2,
                channelCount = 2,
                blackUsername = "yeasin_ali",
                blackWsConnected = true
            ),
            onSearchQueryChange = {},
            onSelectTypeFilter = {},
            onSelectModeFilter = {},
            onToggleDemoSpaces = {},
            onOpenChat = {},
            onOpenTelegramConsole = {},
            onOpenBlackConsole = {}
        )
    }
}
