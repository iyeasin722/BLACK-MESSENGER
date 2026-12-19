package com.example.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.BlackMonogramTile
import com.example.core.designsystem.ChatListMotion
import com.example.core.model.AttachmentKind
import com.example.core.model.ChatSummary
import com.example.core.model.ChatType
import com.example.tdlib.ChatMessageSearchHit
import com.example.tdlib.MessageArchiveScope
import com.example.tdlib.MessageDateRangeFilter
import com.example.tdlib.MessageMediaSearchFilter
import com.example.tdlib.PublicChatTypeFilter
import com.example.ui.theme.LocalBlackExtendedColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
internal fun HomeSearchFilterBar(
    query: String,
    selectedScope: ChatSearchScope,
    advancedFilters: AdvancedSearchFilterState = AdvancedSearchFilterState(),
    chatsCount: Int,
    messagesCount: Int,
    publicCount: Int,
    isSearching: Boolean,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onSelectScope: (ChatSearchScope) -> Unit,
    onSelectMediaFilter: (MessageMediaSearchFilter) -> Unit = {},
    onClearArchiveScope: () -> Unit = {},
    onClearTargetChat: () -> Unit = {},
    onClearSenderFilter: () -> Unit = {},
    onClearDateRange: () -> Unit = {},
    onClearPublicType: () -> Unit = {},
    onOpenFilters: () -> Unit = {},
    focusRequester: FocusRequester = remember { FocusRequester() }
) {
    val ext = LocalBlackExtendedColors.current
    val focusManager = LocalFocusManager.current
    var isFocused by remember { mutableStateOf(false) }
    val showSearchRows = query.isNotBlank() || advancedFilters.hasMessageFilters
    val active = isFocused || showSearchRows
    val activeFilterCount = advancedFilters.activeFilterCount

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ext.topBarSurface)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .border(
                    width = if (active) 1.2.dp else 0.8.dp,
                    color = if (active) ext.cyanAccent.copy(alpha = 0.85f) else ext.divider,
                    shape = RoundedCornerShape(24.dp)
                ),
            shape = RoundedCornerShape(24.dp),
            color = ext.cardSurface
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 14.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = if (active) ext.cyanAccent else ext.subtleText,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.home_search_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.subtleText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(ext.cyanAccent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .onFocusChanged { isFocused = it.isFocused }
                            .testTag("home_search_input")
                    )
                }
                AnimatedVisibility(
                    visible = isSearching,
                    enter = ChatListMotion.actionIconEnter,
                    exit = ChatListMotion.actionIconExit
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .size(16.dp),
                        strokeWidth = 2.dp,
                        color = ext.cyanAccent
                    )
                }
                AnimatedVisibility(
                    visible = showSearchRows,
                    enter = ChatListMotion.actionIconEnter,
                    exit = ChatListMotion.actionIconExit
                ) {
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_search_clear_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.home_search_clear_desc),
                            tint = ext.subtleText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onOpenFilters,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("home_search_filters_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = stringResource(R.string.home_search_filters_desc),
                            tint = if (activeFilterCount > 0) ext.cyanAccent else ext.subtleText,
                            modifier = Modifier.size(20.dp)
                        )
                        if (activeFilterCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(ext.cyanAccent),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = activeFilterCount.coerceAtMost(9).toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (ext.isDark) Color(0xFF061018) else Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showSearchRows,
            enter = ChatListMotion.chipRowEnter,
            exit = ChatListMotion.chipRowExit
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val totalCount = chatsCount + messagesCount + publicCount
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("home_search_scope_row"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChatSearchScope.entries.forEach { scope ->
                        val selected = selectedScope == scope
                        val count = when (scope) {
                            ChatSearchScope.ALL -> totalCount
                            ChatSearchScope.CHATS -> chatsCount
                            ChatSearchScope.MESSAGES -> messagesCount
                            ChatSearchScope.PUBLIC -> publicCount
                        }
                        SearchFilterPill(
                            label = scope.label,
                            count = count,
                            selected = selected,
                            onClick = { onSelectScope(scope) },
                            testTag = "home_search_scope_${scope.name.lowercase()}"
                        )
                    }
                }

                // Quick media filter row for Telegram-style filtering (Links, Files, Photos, Videos, Voice)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("home_search_media_row"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MessageMediaSearchFilter.entries.forEach { media ->
                        val selected = advancedFilters.mediaFilter == media
                        SearchCompactChip(
                            label = media.label,
                            leadingIcon = media.icon(),
                            selected = selected,
                            onClick = { onSelectMediaFilter(media) },
                            testTag = "home_media_filter_${media.name.lowercase()}"
                        )
                    }
                }

                // Removable summary chips for non-media active advanced filters
                val hasSummaryChips = advancedFilters.archiveScope != MessageArchiveScope.ALL ||
                    advancedFilters.targetChatId != null ||
                    advancedFilters.senderFilter.isNotBlank() ||
                    advancedFilters.dateRange != MessageDateRangeFilter.ANY ||
                    advancedFilters.publicTypeFilter != PublicChatTypeFilter.ALL

                if (hasSummaryChips) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .testTag("home_active_filters_row"),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (advancedFilters.archiveScope != MessageArchiveScope.ALL) {
                            RemovableFilterChip(
                                label = advancedFilters.archiveScope.label,
                                onRemove = onClearArchiveScope,
                                testTag = "home_active_filter_archive"
                            )
                        }
                        if (advancedFilters.targetChatId != null) {
                            RemovableFilterChip(
                                label = "Chat: ${advancedFilters.targetChatTitle ?: "#${advancedFilters.targetChatId}"}",
                                onRemove = onClearTargetChat,
                                testTag = "home_active_filter_chat"
                            )
                        }
                        if (advancedFilters.senderFilter.isNotBlank()) {
                            RemovableFilterChip(
                                label = "From: ${advancedFilters.senderFilter.trim()}",
                                onRemove = onClearSenderFilter,
                                testTag = "home_active_filter_sender"
                            )
                        }
                        if (advancedFilters.dateRange != MessageDateRangeFilter.ANY) {
                            RemovableFilterChip(
                                label = formatDateRangeLabel(advancedFilters),
                                onRemove = onClearDateRange,
                                testTag = "home_active_filter_date"
                            )
                        }
                        if (advancedFilters.publicTypeFilter != PublicChatTypeFilter.ALL) {
                            RemovableFilterChip(
                                label = "Global: ${advancedFilters.publicTypeFilter.label}",
                                onRemove = onClearPublicType,
                                testTag = "home_active_filter_public"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchFilterPill(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val ext = LocalBlackExtendedColors.current
    val labelColor = if (selected) {
        if (ext.isDark) Color(0xFF061018) else Color.White
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) ext.cyanAccent else ext.cardSurface,
        border = BorderStroke(
            width = 0.8.dp,
            color = if (selected) ext.cyanAccent else ext.divider
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = labelColor,
                maxLines = 1
            )
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (selected) labelColor.copy(alpha = 0.85f) else ext.subtleText,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SearchCompactChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    leadingIcon: ImageVector? = null
) {
    val ext = LocalBlackExtendedColors.current
    val contentColor = if (selected) {
        ext.cyanAccent
    } else {
        ext.subtleText
    }
    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) ext.cyanAccent.copy(alpha = 0.16f) else ext.elevatedSurface.copy(alpha = 0.6f),
        border = BorderStroke(
            width = 0.8.dp,
            color = if (selected) ext.cyanAccent.copy(alpha = 0.7f) else ext.divider
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) ext.cyanAccent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RemovableFilterChip(
    label: String,
    onRemove: () -> Unit,
    testTag: String
) {
    val ext = LocalBlackExtendedColors.current
    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onRemove)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = ext.cyanAccent.copy(alpha = 0.12f),
        border = BorderStroke(0.8.dp, ext.cyanAccent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = ext.cyanAccent,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Remove $label filter",
                tint = ext.cyanAccent,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AdvancedSearchFiltersSheet(
    current: AdvancedSearchFilterState,
    availableChats: List<ChatSummary>,
    onApply: (AdvancedSearchFilterState) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draft by remember(current) { mutableStateOf(current) }
    var showChatPicker by remember { mutableStateOf(false) }
    var showMinDatePicker by remember { mutableStateOf(false) }
    var showMaxDatePicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ext.cardSurface,
        modifier = Modifier.testTag("home_advanced_filters_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.home_search_filters_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(
                    onClick = {
                        draft = AdvancedSearchFilterState()
                        onReset()
                        onDismiss()
                    },
                    modifier = Modifier.testTag("home_filters_reset_btn")
                ) {
                    Text(
                        text = stringResource(R.string.home_search_filters_reset),
                        color = ext.cyanAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            HorizontalDivider(thickness = 0.6.dp, color = ext.divider)

            FilterSectionLabel(stringResource(R.string.home_search_filter_media))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MessageMediaSearchFilter.entries.forEach { media ->
                    SearchCompactChip(
                        label = media.label,
                        leadingIcon = media.icon(),
                        selected = draft.mediaFilter == media,
                        onClick = { draft = draft.copy(mediaFilter = media) },
                        testTag = "sheet_media_${media.name.lowercase()}"
                    )
                }
            }

            FilterSectionLabel(stringResource(R.string.home_search_filter_date))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MessageDateRangeFilter.entries.forEach { range ->
                    SearchCompactChip(
                        label = range.label,
                        leadingIcon = if (range == MessageDateRangeFilter.CUSTOM) Icons.Filled.CalendarMonth else null,
                        selected = draft.dateRange == range,
                        onClick = {
                            draft = draft.copy(
                                dateRange = range,
                                customMinDateSec = if (range == MessageDateRangeFilter.CUSTOM) draft.customMinDateSec else 0,
                                customMaxDateSec = if (range == MessageDateRangeFilter.CUSTOM) draft.customMaxDateSec else 0
                            )
                        },
                        testTag = "sheet_date_${range.name.lowercase()}"
                    )
                }
            }

            if (draft.dateRange == MessageDateRangeFilter.CUSTOM) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showMinDatePicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("sheet_date_from_btn")
                    ) {
                        Text(
                            text = if (draft.customMinDateSec > 0) {
                                "${stringResource(R.string.home_search_filter_date_from)}: ${formatShortDate(draft.customMinDateSec)}"
                            } else {
                                "${stringResource(R.string.home_search_filter_date_from)}: ${stringResource(R.string.home_search_filter_date_pick)}"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    OutlinedButton(
                        onClick = { showMaxDatePicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("sheet_date_to_btn")
                    ) {
                        Text(
                            text = if (draft.customMaxDateSec > 0) {
                                "${stringResource(R.string.home_search_filter_date_to)}: ${formatShortDate(draft.customMaxDateSec)}"
                            } else {
                                "${stringResource(R.string.home_search_filter_date_to)}: ${stringResource(R.string.home_search_filter_date_pick)}"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            FilterSectionLabel(stringResource(R.string.home_search_filter_scope))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MessageArchiveScope.entries.forEach { scope ->
                    SearchCompactChip(
                        label = scope.label,
                        leadingIcon = if (scope == MessageArchiveScope.ARCHIVED) Icons.Filled.Archive else null,
                        selected = draft.archiveScope == scope,
                        onClick = { draft = draft.copy(archiveScope = scope) },
                        testTag = "sheet_archive_${scope.name.lowercase()}"
                    )
                }
            }

            FilterSectionLabel(stringResource(R.string.home_search_filter_public_type))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PublicChatTypeFilter.entries.forEach { typeFilter ->
                    SearchCompactChip(
                        label = typeFilter.label,
                        selected = draft.publicTypeFilter == typeFilter,
                        onClick = { draft = draft.copy(publicTypeFilter = typeFilter) },
                        testTag = "sheet_public_${typeFilter.name.lowercase()}"
                    )
                }
            }

            FilterSectionLabel(stringResource(R.string.home_search_filter_chat))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showChatPicker = true }
                    .testTag("sheet_pick_chat_btn"),
                shape = RoundedCornerShape(12.dp),
                color = ext.elevatedSurface,
                border = BorderStroke(0.8.dp, if (draft.targetChatId != null) ext.cyanAccent else ext.divider)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = draft.targetChatTitle ?: stringResource(R.string.home_search_filter_all_chats),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (draft.targetChatId != null) ext.cyanAccent else MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (draft.targetChatId != null) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (draft.targetChatId != null) {
                        IconButton(
                            onClick = { draft = draft.copy(targetChatId = null, targetChatTitle = null) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear selected chat",
                                tint = ext.subtleText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Choose chat",
                            tint = ext.subtleText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            FilterSectionLabel(stringResource(R.string.home_search_filter_sender))
            OutlinedTextField(
                value = draft.senderFilter,
                onValueChange = { draft = draft.copy(senderFilter = it) },
                placeholder = { Text(stringResource(R.string.home_search_filter_sender_placeholder)) },
                singleLine = true,
                trailingIcon = {
                    if (draft.senderFilter.isNotEmpty()) {
                        IconButton(
                            onClick = { draft = draft.copy(senderFilter = "") },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear sender filter",
                                tint = ext.subtleText
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_search_sender_input")
            )

            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = {
                    onApply(draft)
                    onDismiss()
                },
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ext.cyanAccent,
                    contentColor = if (ext.isDark) Color(0xFF061018) else Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("home_filters_apply_btn")
            ) {
                Text(
                    text = stringResource(R.string.home_search_filters_apply),
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showChatPicker) {
        SearchChatPickerSheet(
            chats = availableChats,
            selectedChatId = draft.targetChatId,
            onSelect = { chat ->
                draft = draft.copy(
                    targetChatId = chat?.id?.toLongOrNull(),
                    targetChatTitle = chat?.title
                )
                showChatPicker = false
            },
            onDismiss = { showChatPicker = false }
        )
    }

    if (showMinDatePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = if (draft.customMinDateSec > 0) draft.customMinDateSec * 1000L else null
        )
        DatePickerDialog(
            onDismissRequest = { showMinDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val millis = state.selectedDateMillis
                    if (millis != null) {
                        draft = draft.copy(
                            dateRange = MessageDateRangeFilter.CUSTOM,
                            customMinDateSec = (millis / 1000L).toInt()
                        )
                    }
                    showMinDatePicker = false
                }) { Text("OK", color = ext.cyanAccent) }
            },
            dismissButton = {
                TextButton(onClick = { showMinDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (showMaxDatePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = if (draft.customMaxDateSec > 0) draft.customMaxDateSec * 1000L else null
        )
        DatePickerDialog(
            onDismissRequest = { showMaxDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val millis = state.selectedDateMillis
                    if (millis != null) {
                        // End of selected UTC day so messages on that date are included
                        val endOfDaySec = (millis / 1000L).toInt() + 86_399
                        draft = draft.copy(
                            dateRange = MessageDateRangeFilter.CUSTOM,
                            customMaxDateSec = endOfDaySec
                        )
                    }
                    showMaxDatePicker = false
                }) { Text("OK", color = ext.cyanAccent) }
            },
            dismissButton = {
                TextButton(onClick = { showMaxDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchChatPickerSheet(
    chats: List<ChatSummary>,
    selectedChatId: Long?,
    onSelect: (ChatSummary?) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    var filterQuery by remember { mutableStateOf("") }
    val filtered = remember(chats, filterQuery) {
        val q = filterQuery.trim()
        if (q.isEmpty()) chats
        else chats.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.handleOrSubtitle.contains(q, ignoreCase = true)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ext.cardSurface,
        modifier = Modifier.testTag("home_chat_picker_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.home_search_filter_chat),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            OutlinedTextField(
                value = filterQuery,
                onValueChange = { filterQuery = it },
                placeholder = { Text(stringResource(R.string.home_search_pick_chat_placeholder)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
            ) {
                item(key = "all_chats") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clickable { onSelect(null) }
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.home_search_filter_all_chats),
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (selectedChatId == null) ext.cyanAccent else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (selectedChatId == null) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                }
                items(filtered, key = { it.id }) { chat ->
                    val isSelected = chat.id.toLongOrNull() == selectedChatId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clickable { onSelect(chat) }
                            .padding(vertical = 10.dp, horizontal = 8.dp)
                            .testTag("chat_picker_item_${chat.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BlackMonogramTile(
                            name = chat.title,
                            sizeDp = 38,
                            photoPath = chat.photoPath
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = chat.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) ext.cyanAccent else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (chat.isArchived || chat.handleOrSubtitle.isNotBlank()) {
                                Text(
                                    text = if (chat.isArchived) "${stringResource(R.string.home_search_archived_badge)} · ${chat.handleOrSubtitle}" else chat.handleOrSubtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.subtleText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SearchStatusBanner(
    message: String,
    isOffline: Boolean,
    onRetry: (() -> Unit)? = null,
    retryTestTag: String = "home_search_retry_btn",
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current
    val accent = if (isOffline) ext.warning else ext.danger
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = if (ext.isDark) 0.14f else 0.10f),
        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (isOffline) Icons.Filled.CloudOff else Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isOffline) {
                        stringResource(R.string.home_search_offline_title)
                    } else {
                        stringResource(R.string.home_search_error_title)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onRetry != null) {
                TextButton(
                    onClick = onRetry,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag(retryTestTag)
                ) {
                    Text(
                        text = stringResource(R.string.home_search_retry),
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
internal fun MessageSearchPaginationFooter(
    isLoadingMore: Boolean,
    hasMore: Boolean,
    paginationError: String?,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        when {
            isLoadingMore -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = ext.cyanAccent
                    )
                    Text(
                        text = stringResource(R.string.home_search_loading_more),
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.subtleText
                    )
                }
            }
            paginationError != null -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = paginationError,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.danger,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    OutlinedButton(
                        onClick = onLoadMore,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_search_load_more_retry_btn")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = ext.cyanAccent)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.home_search_retry), color = ext.cyanAccent)
                    }
                }
            }
            hasMore -> {
                OutlinedButton(
                    onClick = onLoadMore,
                    border = BorderStroke(0.9.dp, ext.cyanAccent.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("home_search_load_more_btn")
                ) {
                    Text(
                        text = stringResource(R.string.home_search_load_more),
                        color = ext.cyanAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
internal fun MessageSearchHitRow(
    hit: ChatMessageSearchHit,
    query: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current
    val highlighted = remember(hit.snippet, query, ext.cyanAccent) {
        buildHighlightedSnippet(
            snippet = hit.snippet,
            query = query,
            highlightColor = ext.cyanAccent,
            highlightBackground = ext.cyanAccent.copy(alpha = 0.14f)
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BlackMonogramTile(
            name = hit.chatTitle,
            sizeDp = 46,
            photoPath = hit.chatAvatarPath
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = hit.chatTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (hit.isArchivedChat) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Filled.Archive,
                        contentDescription = stringResource(R.string.home_search_archived_badge),
                        tint = ext.subtleText,
                        modifier = Modifier.size(13.dp)
                    )
                }
                if (hit.hasLink) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Filled.Link,
                        contentDescription = "Contains link",
                        tint = ext.cyanAccent,
                        modifier = Modifier.size(14.dp)
                    )
                }
                hit.mediaKind?.toIcon()?.let { icon ->
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = icon,
                        contentDescription = hit.mediaKind.name,
                        tint = ext.subtleText,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = hit.timestampLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.subtleText,
                    maxLines = 1
                )
            }
            val senderPrefix = when {
                hit.isOutgoing -> "You: "
                hit.chatType == ChatType.GROUP || hit.chatType == ChatType.CHANNEL -> {
                    hit.senderName.takeIf { it.isNotBlank() && it != hit.chatTitle }?.let { "$it: " }.orEmpty()
                }
                else -> ""
            }
            Text(
                text = buildAnnotatedString {
                    if (senderPrefix.isNotEmpty()) {
                        pushStyle(SpanStyle(fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)))
                        append(senderPrefix)
                        pop()
                    }
                    append(highlighted)
                },
                style = MaterialTheme.typography.bodySmall,
                color = ext.subtleText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FilterSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface
    )
}

internal fun buildHighlightedSnippet(
    snippet: String,
    query: String,
    highlightColor: Color,
    highlightBackground: Color
): AnnotatedString {
    val tokens = query.trim()
        .split(Regex("\\s+"))
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
        .sortedByDescending { it.length }

    if (tokens.isEmpty() || snippet.isEmpty()) return AnnotatedString(snippet)

    val firstMatch = tokens
        .mapNotNull { token -> snippet.indexOf(token, ignoreCase = true).takeIf { it >= 0 } }
        .minOrNull() ?: -1

    val displayText = if (firstMatch > 48) {
        "…" + snippet.substring((firstMatch - 24).coerceAtLeast(0))
    } else {
        snippet
    }

    return buildAnnotatedString {
        append(displayText)
        val lower = displayText.lowercase()
        val matched = BooleanArray(displayText.length)
        for (token in tokens) {
            val lowerToken = token.lowercase()
            var cursor = 0
            while (cursor < lower.length) {
                val idx = lower.indexOf(lowerToken, startIndex = cursor)
                if (idx < 0) break
                val end = (idx + lowerToken.length).coerceAtMost(displayText.length)
                var overlaps = false
                for (i in idx until end) {
                    if (matched[i]) {
                        overlaps = true
                        break
                    }
                }
                if (!overlaps) {
                    for (i in idx until end) matched[i] = true
                    addStyle(
                        style = SpanStyle(
                            fontWeight = FontWeight.Bold,
                            color = highlightColor,
                            background = highlightBackground
                        ),
                        start = idx,
                        end = end
                    )
                }
                cursor = end
            }
        }
    }
}

private fun MessageMediaSearchFilter.icon(): ImageVector? = when (this) {
    MessageMediaSearchFilter.ALL -> null
    MessageMediaSearchFilter.LINKS -> Icons.Filled.Link
    MessageMediaSearchFilter.DOCUMENTS -> Icons.Filled.AttachFile
    MessageMediaSearchFilter.PHOTOS -> Icons.Filled.Image
    MessageMediaSearchFilter.VIDEOS -> Icons.Filled.Videocam
    MessageMediaSearchFilter.VOICE -> Icons.Filled.Mic
}

private fun AttachmentKind.toIcon(): ImageVector = when (this) {
    AttachmentKind.IMAGE -> Icons.Filled.Image
    AttachmentKind.VIDEO -> Icons.Filled.Videocam
    AttachmentKind.VOICE -> Icons.Filled.Mic
    AttachmentKind.DOCUMENT, AttachmentKind.AUDIO -> Icons.Filled.AttachFile
}

private fun formatDateRangeLabel(filters: AdvancedSearchFilterState): String = when (filters.dateRange) {
    MessageDateRangeFilter.CUSTOM -> {
        val from = if (filters.customMinDateSec > 0) formatShortDate(filters.customMinDateSec) else "…"
        val to = if (filters.customMaxDateSec > 0) formatShortDate(filters.customMaxDateSec) else "…"
        "$from – $to"
    }
    else -> filters.dateRange.label
}

private fun formatShortDate(epochSec: Int): String {
    val sdf = SimpleDateFormat("MMM d, yy", Locale.getDefault()).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return sdf.format(Date(epochSec.toLong() * 1000L))
}
