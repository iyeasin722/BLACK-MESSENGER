package com.example.ui.chatdetail

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.BannerTone
import com.example.core.designsystem.BlackMastheadBar
import com.example.core.designsystem.BlackMonogramTile
import com.example.core.designsystem.IntegrationBanner
import com.example.core.model.AttachmentKind
import com.example.core.model.ChatMessage
import com.example.core.model.ChatType
import com.example.core.model.ThemePreference
import com.example.tdlib.TdLibAdminAction
import com.example.ui.theme.BlackMessengerTheme
import com.example.ui.theme.LocalBlackExtendedColors
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

@Composable
fun ChatDetailScreen(
    chatId: String,
    title: String,
    onBack: () -> Unit,
    onOpenUploadManager: () -> Unit,
    onOpenTelegramAuth: () -> Unit,
    viewModel: ChatDetailViewModel = hiltViewModel()
) {
    LaunchedEffect(chatId, title) {
        viewModel.loadChat(chatId, title)
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var micDeniedBanner by remember { mutableStateOf<String?>(null) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micDeniedBanner = null
            viewModel.startVoiceRecording()
        } else {
            micDeniedBanner = "Microphone permission is required to record Telegram voice messages."
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.enqueueAttachment(uri)
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.enqueueAttachment(uri)
    }

    ChatDetailContent(
        state = state.copy(feedbackBanner = micDeniedBanner ?: state.feedbackBanner),
        onBack = onBack,
        onOpenUploadManager = onOpenUploadManager,
        onOpenTelegramAuth = onOpenTelegramAuth,
        onComposerChange = viewModel::updateComposer,
        onSendMessage = viewModel::sendMessage,
        onPickMedia = {
            photoPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
            )
        },
        onPickDocument = { documentPicker.launch(arrayOf("*/*")) },
        onSelectReply = viewModel::selectReplyTarget,
        onStartEdit = viewModel::startEditMessage,
        onCancelEdit = viewModel::cancelEditMessage,
        onDeleteMessage = { msg -> viewModel.deleteMessage(msg, true) },
        onTogglePinMessage = viewModel::togglePinMessage,
        onToggleReaction = viewModel::toggleReaction,
        onRequestForward = viewModel::requestForward,
        onConfirmForward = viewModel::forwardMessageToChat,
        onDismissForward = { viewModel.requestForward(null) },
        onToggleSearch = viewModel::toggleInChatSearch,
        onSearchQueryChange = viewModel::updateInChatSearchQuery,
        onDownloadAttachment = viewModel::downloadAttachment,
        onCancelTransfer = viewModel::cancelAttachmentTransfer,
        onLoadOlderMessages = viewModel::loadOlderMessages,
        onMicToggle = {
            if (state.isRecordingVoice) {
                viewModel.stopAndSendVoiceRecording()
            } else {
                val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                if (ok) {
                    micDeniedBanner = null
                    viewModel.startVoiceRecording()
                } else {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        },
        onCancelVoiceRecording = viewModel::cancelVoiceRecording,
        onToggleAudioPlayback = viewModel::toggleAudioPlayback,
        onToggleMuteChat = viewModel::toggleMuteChat,
        onCloseSecretChat = viewModel::closeSecretChat,
        onLeaveChat = { viewModel.leaveCurrentChat(onBack) },
        onBlockPeer = viewModel::blockPeerUser,
        onOpenGroupInfo = viewModel::openGroupInfoSheet,
        onDismissGroupInfo = viewModel::dismissGroupInfoSheet,
        onUpdateGroupInfo = viewModel::updateGroupInfo,
        onApplyAdminAction = viewModel::applyMemberAdminAction,
        onDismissFeedback = {
            micDeniedBanner = null
            viewModel.dismissFeedbackBanner()
        },
        onRetryLoad = viewModel::retryLoad
    )
}

@Composable
fun ChatDetailContent(
    state: ChatDetailUiState,
    onBack: () -> Unit,
    onOpenUploadManager: () -> Unit,
    onOpenTelegramAuth: () -> Unit = {},
    onComposerChange: (String) -> Unit,
    onSendMessage: () -> Unit,
    onPickMedia: () -> Unit,
    onPickDocument: () -> Unit,
    onSelectReply: (ChatMessage?) -> Unit,
    onStartEdit: (ChatMessage) -> Unit = {},
    onCancelEdit: () -> Unit = {},
    onDeleteMessage: (ChatMessage) -> Unit = {},
    onTogglePinMessage: (ChatMessage) -> Unit = {},
    onToggleReaction: (ChatMessage, String) -> Unit = { _, _ -> },
    onRequestForward: (ChatMessage) -> Unit = {},
    onConfirmForward: (Long) -> Unit = {},
    onDismissForward: () -> Unit = {},
    onToggleSearch: (Boolean) -> Unit = {},
    onSearchQueryChange: (String) -> Unit = {},
    onDownloadAttachment: (ChatMessage) -> Unit = {},
    onCancelTransfer: (ChatMessage) -> Unit = {},
    onLoadOlderMessages: () -> Unit = {},
    onMicToggle: () -> Unit = {},
    onCancelVoiceRecording: () -> Unit = {},
    onToggleAudioPlayback: (ChatMessage) -> Unit = {},
    onToggleMuteChat: () -> Unit = {},
    onCloseSecretChat: () -> Unit = {},
    onLeaveChat: () -> Unit = {},
    onBlockPeer: () -> Unit = {},
    onOpenGroupInfo: () -> Unit = {},
    onDismissGroupInfo: () -> Unit = {},
    onUpdateGroupInfo: (String, String) -> Unit = { _, _ -> },
    onApplyAdminAction: (Long, TdLibAdminAction) -> Unit = { _, _ -> },
    onDismissFeedback: () -> Unit = {},
    onRetryLoad: () -> Unit = {}
) {
    val ext = LocalBlackExtendedColors.current
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val chatMeta = state.chatMeta
    val accent = if (chatMeta?.isSecret == true) ext.success else ext.cyanAccent
    var menuExpanded by remember { mutableStateOf(false) }
    var activeMediaMessageId by remember { mutableStateOf<String?>(null) }
    var pendingDestructiveAction by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = state.isInChatSearchActive) {
        onToggleSearch(false)
    }

    val displayedMessages = if (state.isInChatSearchActive && state.inChatSearchQuery.trim().length >= 2) {
        state.inChatSearchResults
    } else {
        state.messages
    }
    val activeMediaMessage = activeMediaMessageId?.let { id ->
        state.messages.firstOrNull { it.id == id }
    }
    val headerOffset = if (state.canLoadOlder && !state.isInChatSearchActive) 1 else 0
    val showScrollToBottom by remember {
        derivedStateOf { listState.canScrollForward }
    }

    var hasScrolledInitial by remember(state.chatId) { mutableStateOf(false) }
    LaunchedEffect(state.chatId, displayedMessages.size) {
        if (displayedMessages.isNotEmpty()) {
            val lastIndex = (displayedMessages.size - 1 + headerOffset).coerceAtLeast(0)
            if (!hasScrolledInitial) {
                listState.scrollToItem(lastIndex)
                hasScrolledInitial = true
            } else if (!listState.canScrollForward) {
                listState.animateScrollToItem(lastIndex)
            }
        }
    }

    fun scrollToNumericMessage(targetId: Long) {
        val idx = displayedMessages.indexOfFirst { it.numericId == targetId }
        if (idx >= 0) {
            coroutineScope.launch {
                listState.animateScrollToItem(idx + headerOffset)
            }
        } else {
            Toast.makeText(context, "Load older messages to jump to this message.", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        containerColor = ext.chatCanvas,
        topBar = {
            if (state.isInChatSearchActive) {
                BlackMastheadBar(
                    title = state.title,
                    showBack = true,
                    onBack = { onToggleSearch(false) },
                    isSearchActive = true,
                    searchQuery = state.inChatSearchQuery,
                    searchPlaceholder = "Search inside ${state.title}...",
                    searchTestTag = "in_chat_search_input",
                    onSearchQueryChange = onSearchQueryChange,
                    onCloseSearch = { onToggleSearch(false) }
                )
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = ext.topBarSurface
                ) {
                    Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("chat_detail_back_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(enabled = chatMeta?.chatType == ChatType.GROUP || chatMeta?.chatType == ChatType.CHANNEL) {
                                        onOpenGroupInfo()
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BlackMonogramTile(
                                    name = state.title,
                                    sizeDp = 40,
                                    photoPath = chatMeta?.photoPath,
                                    isSecret = chatMeta?.isSecret == true
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = state.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = when {
                                            chatMeta?.isSecret == true -> "End-to-End Encrypted"
                                            chatMeta?.subtitle?.isNotBlank() == true -> chatMeta.subtitle
                                            else -> state.tdLibConnectionState.label
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (chatMeta?.isSecret == true) ext.success else ext.subtleText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onToggleSearch(true) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("chat_detail_search_btn")
                            ) {
                                Icon(Icons.Filled.Search, contentDescription = "Search messages", tint = accent)
                            }
                            IconButton(
                                onClick = onOpenUploadManager,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("chat_detail_uploads_btn")
                            ) {
                                Icon(Icons.Filled.CloudUpload, contentDescription = "Transfer queue", tint = accent)
                            }
                            Box {
                                IconButton(
                                    onClick = { menuExpanded = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("chat_moderation_menu_btn")
                                ) {
                                    Icon(Icons.Filled.MoreVert, contentDescription = "Chat options", tint = ext.subtleText)
                                }
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false }
                                ) {
                                    if (chatMeta?.privateUserId != null &&
                                        (!state.peerPhoneNumber.isNullOrBlank() || !state.peerUsername.isNullOrBlank())
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Call Contact") },
                                            leadingIcon = { Icon(Icons.Outlined.Call, contentDescription = null, tint = accent) },
                                            onClick = {
                                                menuExpanded = false
                                                val digits = state.peerPhoneNumber?.filter { it.isDigit() }.orEmpty()
                                                val username = state.peerUsername?.trim()?.removePrefix("@").orEmpty()
                                                val intent = when {
                                                    digits.isNotEmpty() -> Intent(Intent.ACTION_DIAL, Uri.parse("tel:+$digits"))
                                                    username.isNotEmpty() -> Intent(Intent.ACTION_VIEW, Uri.parse("tg://resolve?domain=$username"))
                                                    else -> null
                                                }
                                                if (intent != null) {
                                                    runCatching {
                                                        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                                    }.onFailure {
                                                        Toast.makeText(
                                                            context,
                                                            "No calling or Telegram app found to place call.",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                }
                                            }
                                        )
                                    }
                                    if (chatMeta?.chatType == ChatType.GROUP || chatMeta?.chatType == ChatType.CHANNEL) {
                                        DropdownMenuItem(
                                            text = { Text("Group / Channel Info & Admins") },
                                            leadingIcon = { Icon(Icons.Filled.Group, contentDescription = null) },
                                            onClick = {
                                                menuExpanded = false
                                                onOpenGroupInfo()
                                            }
                                        )
                                    }
                                    if (chatMeta != null) {
                                        DropdownMenuItem(
                                            text = { Text(if (chatMeta.isMuted) "Unmute Notifications" else "Mute Notifications") },
                                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = null) },
                                            onClick = {
                                                menuExpanded = false
                                                onToggleMuteChat()
                                            }
                                        )
                                    }
                                    if (chatMeta?.isSecret == true) {
                                        DropdownMenuItem(
                                            text = { Text("Close Secret Chat", color = ext.danger) },
                                            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = ext.danger) },
                                            onClick = {
                                                menuExpanded = false
                                                pendingDestructiveAction = "close_secret"
                                            }
                                        )
                                    }
                                    if (chatMeta?.chatType == ChatType.GROUP || chatMeta?.chatType == ChatType.CHANNEL) {
                                        DropdownMenuItem(
                                            text = { Text("Leave ${chatMeta.chatType.label}", color = ext.danger) },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.AutoMirrored.Filled.ExitToApp,
                                                    contentDescription = null,
                                                    tint = ext.danger
                                                )
                                            },
                                            onClick = {
                                                menuExpanded = false
                                                pendingDestructiveAction = "leave_chat"
                                            }
                                        )
                                    }
                                    if (chatMeta?.privateUserId != null) {
                                        DropdownMenuItem(
                                            text = { Text("Block User on Telegram", color = ext.danger) },
                                            leadingIcon = { Icon(Icons.Filled.Block, contentDescription = null, tint = ext.danger) },
                                            onClick = {
                                                menuExpanded = false
                                                pendingDestructiveAction = "block_user"
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider(thickness = 1.dp, color = ext.divider)
                    }
                }
            }
        }
    ) { innerPadding ->
        val patternColor = if (ext.isDark) Color.White.copy(alpha = 0.03f) else Color(0xFF517DA2).copy(alpha = 0.07f)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(ext.chatCanvas)
                .drawBehind {
                    val step = 36.dp.toPx()
                    var y = step / 2f
                    var row = 0
                    while (y < size.height) {
                        var x = if (row % 2 == 0) step / 2f else step
                        while (x < size.width) {
                            drawCircle(color = patternColor, radius = 2.dp.toPx(), center = Offset(x, y))
                            x += step
                        }
                        y += step
                        row++
                    }
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (state.pinnedMessage != null) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            state.pinnedMessage.numericId?.let { scrollToNumericMessage(it) }
                        },
                    color = ext.topBarSurface
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(2.5.dp)
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(accent)
                            )
                            Icon(Icons.Filled.PushPin, contentDescription = "Pinned", tint = accent, modifier = Modifier.size(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Pinned Message", style = MaterialTheme.typography.labelMedium, color = accent, fontWeight = FontWeight.Bold)
                                Text(
                                    text = state.pinnedMessage.text.ifBlank { state.pinnedMessage.attachmentName ?: "Pinned media" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.subtleText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onTogglePinMessage(state.pinnedMessage) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("unpin_pinned_banner_btn")
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Unpin message", tint = ext.subtleText, modifier = Modifier.size(18.dp))
                            }
                        }
                        HorizontalDivider(thickness = 0.6.dp, color = ext.divider)
                    }
                }
            }

            if (state.feedbackBanner != null) {
                Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    IntegrationBanner(
                        title = "Telegram Notice",
                        body = state.feedbackBanner,
                        tone = BannerTone.INFO,
                        onDismiss = onDismissFeedback
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 800.dp)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                when (val loadState = state.loadState) {
                    ChatDetailLoadState.Loading -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.testTag("chat_loading_state")
                        ) {
                            CircularProgressIndicator(color = accent)
                            Text("Syncing Telegram history...", style = MaterialTheme.typography.bodySmall, color = ext.subtleText)
                        }
                    }

                    ChatDetailLoadState.Empty -> {
                        Surface(
                            modifier = Modifier
                                .padding(24.dp)
                                .testTag("chat_empty_state"),
                            shape = MaterialTheme.shapes.large,
                            color = ext.cardSurface,
                            border = BorderStroke(1.dp, ext.cardBorder)
                        ) {
                            Column(
                                modifier = Modifier.widthIn(max = 320.dp).padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.Forum, contentDescription = "Empty thread", tint = accent, modifier = Modifier.size(40.dp))
                                Text("No messages yet", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (!state.isTelegramReady) {
                                        "Sign in with your Telegram account to read and send messages."
                                    } else {
                                        "Send a message, photo, file, or voice note below."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.subtleText
                                )
                                if (!state.isTelegramReady) {
                                    Button(
                                        onClick = onOpenTelegramAuth,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = accent,
                                            contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White
                                        )
                                    ) {
                                        Text("Sign In to Telegram")
                                    }
                                }
                            }
                        }
                    }

                    is ChatDetailLoadState.Error -> {
                        Surface(
                            modifier = Modifier.padding(24.dp).testTag("chat_error_state"),
                            shape = MaterialTheme.shapes.large,
                            color = ext.cardSurface,
                            border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier.widthIn(max = 320.dp).padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.ErrorOutline, contentDescription = "Error", tint = ext.danger, modifier = Modifier.size(40.dp))
                                Text("Unable to Load Chat", style = MaterialTheme.typography.titleMedium)
                                Text(loadState.message, style = MaterialTheme.typography.bodySmall, color = ext.subtleText)
                                OutlinedButton(onClick = onRetryLoad) { Text("Retry") }
                            }
                        }
                    }

                    ChatDetailLoadState.Content -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (state.canLoadOlder && !state.isInChatSearchActive) {
                                item(key = "load_older_header") {
                                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        TextButton(
                                            onClick = onLoadOlderMessages,
                                            enabled = !state.isLoadingOlder,
                                            modifier = Modifier.testTag("load_older_messages_btn")
                                        ) {
                                            if (state.isLoadingOlder) {
                                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                                Spacer(modifier = Modifier.width(8.dp))
                                            }
                                            Text("Load Older Messages", color = accent)
                                        }
                                    }
                                }
                            }

                            items(displayedMessages, key = { it.id }) { message ->
                                val isPlaying = !message.localFilePath.isNullOrBlank() &&
                                    state.playbackState.isPlaying &&
                                    state.playbackState.activePath == message.localFilePath

                                MessageBubble(
                                    message = message,
                                    accent = accent,
                                    isPlayingAudio = isPlaying,
                                    onToggleAudio = { onToggleAudioPlayback(message) },
                                    onOpenMedia = {
                                        when (message.attachmentKind) {
                                            AttachmentKind.DOCUMENT -> {
                                                val local = message.localFilePath?.let { File(it) }?.takeIf { it.exists() }
                                                if (local != null) {
                                                    openLocalDocumentFile(
                                                        context = context,
                                                        file = local,
                                                        mimeType = message.attachmentMimeType ?: "application/octet-stream"
                                                    )
                                                } else if (message.tdFileId != null) {
                                                    onDownloadAttachment(message)
                                                    Toast.makeText(context, "Downloading document from Telegram...", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                            AttachmentKind.IMAGE, AttachmentKind.VIDEO -> {
                                                val localExists = !message.localFilePath.isNullOrBlank() && File(message.localFilePath).exists()
                                                if (!localExists && message.tdFileId != null && !message.isUploading) {
                                                    onDownloadAttachment(message)
                                                }
                                                activeMediaMessageId = message.id
                                            }
                                            AttachmentKind.AUDIO, AttachmentKind.VOICE -> {
                                                onToggleAudioPlayback(message)
                                            }
                                            null -> Unit
                                        }
                                    },
                                    onJumpToMessage = { replyId -> scrollToNumericMessage(replyId) },
                                    onCopyText = { textToCopy ->
                                        clipboardManager.setText(AnnotatedString(textToCopy))
                                        Toast.makeText(context, "Message copied", Toast.LENGTH_SHORT).show()
                                    },
                                    onReply = { onSelectReply(message) },
                                    onForward = { onRequestForward(message) },
                                    onEdit = if (message.isOutgoing && message.text.isNotBlank()) {
                                        { onStartEdit(message) }
                                    } else null,
                                    onDelete = { onDeleteMessage(message) },
                                    onTogglePin = { onTogglePinMessage(message) },
                                    onToggleReaction = { emoji -> onToggleReaction(message, emoji) },
                                    onDownloadAttachment = { onDownloadAttachment(message) },
                                    onCancelTransfer = { onCancelTransfer(message) }
                                )
                            }
                        }

                        if (showScrollToBottom) {
                            SmallFloatingActionButton(
                                onClick = {
                                    val lastIndex = (displayedMessages.size - 1 + headerOffset).coerceAtLeast(0)
                                    coroutineScope.launch {
                                        listState.animateScrollToItem(lastIndex)
                                    }
                                },
                                shape = CircleShape,
                                containerColor = ext.cardSurface,
                                contentColor = accent,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 14.dp, bottom = 14.dp)
                                    .testTag("scroll_to_bottom_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = "Scroll to latest messages"
                                )
                            }
                        }
                    }
                }
            }

            val canCompose = chatMeta == null || !chatMeta.isChannel || chatMeta.canPostMessages
            if (!canCompose) {
                Surface(
                    modifier = Modifier
                        .widthIn(max = 800.dp)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(12.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = ext.cardSurface,
                    border = BorderStroke(1.dp, ext.cardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Broadcast Channel · Read Only",
                            style = MaterialTheme.typography.labelLarge,
                            color = ext.subtleText
                        )
                        TextButton(onClick = onToggleMuteChat) {
                            Text(if (chatMeta?.isMuted == true) "Unmute" else "Mute", color = accent)
                        }
                    }
                }
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = ext.topBarSurface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        HorizontalDivider(thickness = 0.6.dp, color = ext.divider)
                        Column(
                            modifier = Modifier
                                .widthIn(max = 800.dp)
                                .fillMaxWidth()
                        ) {
                            if (state.replyTarget != null || state.editingTarget != null) {
                                val isEditing = state.editingTarget != null
                                val targetMsg = state.editingTarget ?: state.replyTarget!!
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(modifier = Modifier.width(2.5.dp).height(28.dp).background(accent))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isEditing) "Edit Message" else "Reply to ${targetMsg.senderName}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = accent,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = targetMsg.text,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ext.subtleText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { if (isEditing) onCancelEdit() else onSelectReply(null) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = "Cancel", tint = ext.subtleText)
                                    }
                                }
                                HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                            }

                            if (state.isRecordingVoice) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(ext.danger))
                                    val mins = state.recordingSeconds / 60
                                    val secs = state.recordingSeconds % 60
                                    Text(
                                        text = "Recording voice · ${String.format(Locale.US, "%d:%02d", mins, secs)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = onCancelVoiceRecording) {
                                        Text("Discard", color = ext.danger)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                            .clickable { onMicToggle() },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.Send,
                                            contentDescription = "Send voice",
                                            tint = if (ext.isDark) Color(0xFF061018) else Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = onPickMedia,
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("pick_media_btn")
                                ) {
                                    Icon(Icons.Filled.Image, contentDescription = "Pick image or video", tint = ext.subtleText)
                                }
                                IconButton(
                                    onClick = onPickDocument,
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("pick_document_btn")
                                ) {
                                    Icon(Icons.Filled.AttachFile, contentDescription = "Attach file", tint = ext.subtleText)
                                }
                                Box(
                                    modifier = Modifier.weight(1f).padding(vertical = 8.dp, horizontal = 4.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    BasicTextField(
                                        value = state.composerText,
                                        onValueChange = onComposerChange,
                                        maxLines = 4,
                                        textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
                                        cursorBrush = SolidColor(accent),
                                        modifier = Modifier.fillMaxWidth().testTag("chat_composer_input"),
                                        decorationBox = { innerTextField ->
                                            if (state.composerText.isEmpty()) {
                                                Text(
                                                    text = if (state.editingTarget != null) "Edit message..." else "Message",
                                                    color = ext.subtleText,
                                                    fontSize = 16.sp
                                                )
                                            }
                                            innerTextField()
                                        }
                                    )
                                }
                                val showSendAction = state.composerText.isNotBlank() || state.editingTarget != null
                                if (showSendAction) {
                                    Box(
                                        modifier = Modifier
                                            .padding(end = 4.dp)
                                            .minimumInteractiveComponentSize()
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                            .clickable { onSendMessage() }
                                            .testTag("send_message_btn"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = "Send message",
                                            tint = if (ext.isDark) Color(0xFF061018) else Color.White,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                } else {
                                    IconButton(
                                        onClick = onMicToggle,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("voice_message_btn")
                                    ) {
                                        Icon(
                                            imageVector = if (state.isRecordingVoice) Icons.Filled.Stop else Icons.Filled.Mic,
                                            contentDescription = if (state.isRecordingVoice) "Stop & send voice note" else "Record voice note",
                                            tint = if (state.isRecordingVoice) ext.danger else accent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (activeMediaMessage != null) {
        MediaViewerDialog(
            message = activeMediaMessage,
            onDismiss = { activeMediaMessageId = null },
            onRequestDownload = onDownloadAttachment
        )
    }

    if (state.forwardSourceMessage != null) {
        ForwardMessageDialog(
            targets = state.forwardTargetChats,
            onSelectTarget = onConfirmForward,
            onDismiss = onDismissForward
        )
    }

    if (state.showGroupInfoSheet) {
        GroupInfoBottomSheet(
            groupInfo = state.groupInfo,
            isLoading = state.isLoadingGroupInfo,
            onDismiss = onDismissGroupInfo,
            onUpdateInfo = onUpdateGroupInfo,
            onAdminAction = onApplyAdminAction
        )
    }

    pendingDestructiveAction?.let { action ->
        val (confirmTitle, confirmMessage, confirmLabel) = when (action) {
            "close_secret" -> Triple(
                "Close Secret Chat?",
                "This will permanently close the end-to-end encrypted Secret Chat with ${state.title}.",
                "Close Secret Chat"
            )
            "block_user" -> Triple(
                "Block ${state.title}?",
                "Blocked users cannot send you messages or see your online status.",
                "Block User"
            )
            else -> Triple(
                "Leave ${chatMeta?.chatType?.label ?: "Chat"}?",
                "Are you sure you want to leave \"${state.title}\"?",
                "Leave"
            )
        }
        AlertDialog(
            onDismissRequest = { pendingDestructiveAction = null },
            containerColor = ext.elevatedSurface,
            title = { Text(confirmTitle) },
            text = { Text(confirmMessage) },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDestructiveAction = null
                        when (action) {
                            "close_secret" -> onCloseSecretChat()
                            "block_user" -> onBlockPeer()
                            else -> onLeaveChat()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.danger, contentColor = Color.White),
                    modifier = Modifier.testTag("chat_confirm_destructive_btn")
                ) {
                    Text(confirmLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDestructiveAction = null }) {
                    Text("Cancel", color = ext.subtleText)
                }
            }
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ChatDetailDarkPreview() {
    BlackMessengerTheme(themePreference = ThemePreference.DARK) {
        ChatDetailContent(
            state = ChatDetailUiState(
                chatId = "1001",
                title = "Yeasin XYZ Engineering",
                loadState = ChatDetailLoadState.Empty
            ),
            onBack = {},
            onOpenUploadManager = {},
            onComposerChange = {},
            onSendMessage = {},
            onPickMedia = {},
            onPickDocument = {},
            onSelectReply = {}
        )
    }
}
