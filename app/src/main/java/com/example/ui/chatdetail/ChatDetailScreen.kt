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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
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
import com.example.core.model.BotReplyButtonUi
import com.example.core.model.ChatMessage
import com.example.core.model.ChatSummary
import com.example.core.model.ChatType
import com.example.core.model.MessageInlineButtonUi
import com.example.core.model.ThemePreference
import com.example.tdlib.TdLibAdminAction
import com.example.tdlib.TdLibAnimationUi
import com.example.tdlib.TdLibStickerItem
import com.example.tdlib.formatAutoDeleteDuration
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
    onOpenChat: (ChatSummary) -> Unit = {},
    onOpenInVideoPlayer: (ChatMessage, String) -> Unit = { _, _ -> },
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

    var pendingCallRequest by remember { mutableStateOf<Pair<Long?, Boolean>?>(null) }

    val callPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val audioOk = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val req = pendingCallRequest
        pendingCallRequest = null
        if (!audioOk) {
            micDeniedBanner = "Microphone permission is required for Telegram voice & video calls."
        } else if (req != null) {
            val cameraOk = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            val effectiveIsVideo = req.second && cameraOk
            if (req.second && !cameraOk) {
                micDeniedBanner = "Camera permission denied — starting Telegram voice-only call."
            } else {
                micDeniedBanner = null
            }
            viewModel.startVoiceOrVideoCall(isVideo = effectiveIsVideo, userIdOverride = req.first)
        }
    }

    fun launchTelegramCall(userIdOverride: Long?, isVideo: Boolean) {
        val needed = buildList {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.RECORD_AUDIO)
            }
            if (isVideo && ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.CAMERA)
            }
        }
        if (needed.isEmpty()) {
            viewModel.startVoiceOrVideoCall(isVideo = isVideo, userIdOverride = userIdOverride)
        } else {
            pendingCallRequest = userIdOverride to isVideo
            callPermissionsLauncher.launch(needed.toTypedArray())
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
        onRequestForward = { msg ->
            if (msg.hasProtectedContent) {
                micDeniedBanner = "Forwarding is blocked by Telegram protected content settings."
            } else {
                viewModel.requestForward(msg)
            }
        },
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
        onBlockPeer = viewModel::toggleBlockPeer,
        onOpenGroupInfo = viewModel::openGroupInfoSheet,
        onDismissGroupInfo = viewModel::dismissGroupInfoSheet,
        onUpdateGroupInfo = viewModel::updateGroupInfo,
        onApplyAdminAction = viewModel::applyMemberAdminAction,
        onOpenPeerProfile = { uid -> viewModel.openPeerProfile(uid) },
        onDismissPeerProfile = viewModel::dismissPeerProfile,
        onAddPeerContact = viewModel::addPeerAsContact,
        onRemovePeerContact = viewModel::removePeerFromContacts,
        onDismissPeerContactBanner = viewModel::dismissPeerContactBanner,
        onStartPeerSecretChat = { viewModel.startSecretChatWithPeer(onOpenChat) },
        onDismissFeedback = {
            micDeniedBanner = null
            viewModel.dismissFeedbackBanner()
        },
        onRetryLoad = viewModel::retryLoad,
        onStartBot = { viewModel.startBot() },
        onSendBotCommand = viewModel::sendBotCommand,
        onInlineButtonClick = { msg, btn, copyAction ->
            viewModel.pressInlineButton(msg, btn, onOpenChat, copyAction)
        },
        onReplyKeyboardClick = viewModel::pressReplyButton,
        onToggleReplyKeyboardHidden = viewModel::toggleReplyKeyboardHidden,
        onLaunchBotMenuWebApp = viewModel::launchBotMenuWebApp,
        onCloseWebApp = viewModel::closeWebApp,
        onSendWebAppData = viewModel::sendWebAppData,
        onOpenPeerMiniApp = viewModel::openPeerMainMiniApp,
        onRestartPeerBot = viewModel::restartBotFromProfile,
        onAddBotToGroup = viewModel::addPeerBotToGroup,
        onDismissCallbackAlert = viewModel::dismissCallbackAlert,
        onVotePoll = viewModel::votePoll,
        onTranslateMessage = viewModel::translateMessage,
        onSelectTranslationLang = viewModel::setTranslationTargetLang,
        onLinkClick = { raw -> viewModel.handleClickedLink(raw, onOpenChat) },
        onToggleGhostRead = viewModel::toggleGhostRead,
        onMarkChatReadNow = viewModel::markChatReadNow,
        onClearGhostEvents = viewModel::clearGhostEvents,
        onScheduleMessage = viewModel::sendScheduledMessage,
        onCreatePoll = viewModel::createPoll,
        onSendMessageSilent = viewModel::sendMessageSilent,
        onSetAutoDeleteTimer = viewModel::setAutoDeleteTimer,
        onLoadStickersAndGifs = viewModel::loadStickersAndGifs,
        onSendSticker = viewModel::sendSticker,
        onSendSavedAnimation = viewModel::sendSavedAnimation,
        onStartVoiceCall = { uid -> launchTelegramCall(uid, isVideo = false) },
        onStartVideoCall = { uid -> launchTelegramCall(uid, isVideo = true) },
        onOpenInVideoPlayer = { msg -> onOpenInVideoPlayer(msg, state.title) }
    )
}

@OptIn(ExperimentalFoundationApi::class)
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
    onOpenPeerProfile: (Long?) -> Unit = {},
    onDismissPeerProfile: () -> Unit = {},
    onAddPeerContact: (String, String) -> Unit = { _, _ -> },
    onRemovePeerContact: () -> Unit = {},
    onDismissPeerContactBanner: () -> Unit = {},
    onStartPeerSecretChat: () -> Unit = {},
    onDismissFeedback: () -> Unit = {},
    onRetryLoad: () -> Unit = {},
    onStartBot: () -> Unit = {},
    onSendBotCommand: (String) -> Unit = {},
    onInlineButtonClick: (ChatMessage, MessageInlineButtonUi, (String) -> Unit) -> Unit = { _, _, _ -> },
    onReplyKeyboardClick: (BotReplyButtonUi) -> Unit = {},
    onToggleReplyKeyboardHidden: (Boolean) -> Unit = {},
    onLaunchBotMenuWebApp: () -> Unit = {},
    onCloseWebApp: () -> Unit = {},
    onSendWebAppData: (String) -> Unit = {},
    onOpenPeerMiniApp: () -> Unit = {},
    onRestartPeerBot: () -> Unit = {},
    onAddBotToGroup: (Long) -> Unit = {},
    onDismissCallbackAlert: () -> Unit = {},
    onVotePoll: (ChatMessage, Int) -> Unit = { _, _ -> },
    onTranslateMessage: (ChatMessage) -> Unit = {},
    onSelectTranslationLang: (String) -> Unit = {},
    onLinkClick: (String) -> Unit = {},
    onToggleGhostRead: (Boolean) -> Unit = {},
    onMarkChatReadNow: () -> Unit = {},
    onClearGhostEvents: () -> Unit = {},
    onScheduleMessage: (Int) -> Unit = {},
    onCreatePoll: (String, List<String>, Boolean, Boolean) -> Unit = { _, _, _, _ -> },
    onSendMessageSilent: () -> Unit = {},
    onSetAutoDeleteTimer: (Int) -> Unit = {},
    onLoadStickersAndGifs: () -> Unit = {},
    onSendSticker: (TdLibStickerItem) -> Unit = {},
    onSendSavedAnimation: (TdLibAnimationUi) -> Unit = {},
    onStartVoiceCall: (Long?) -> Unit = {},
    onStartVideoCall: (Long?) -> Unit = {},
    onOpenInVideoPlayer: (ChatMessage) -> Unit = {}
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
    var showBotCommandsSheet by remember { mutableStateOf(false) }
    var showPowerToolsSheet by remember { mutableStateOf(false) }
    var showCreatePollDialog by remember { mutableStateOf(false) }
    var showAddContactDialog by remember { mutableStateOf(false) }
    var showAutoDeleteDialog by remember { mutableStateOf(false) }
    var showStickersGifsSheet by remember { mutableStateOf(false) }
    var sendOptionsExpanded by remember { mutableStateOf(false) }
    val isBotChat = chatMeta?.isBot == true || chatMeta?.chatType == ChatType.BOT || state.botInfo != null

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
                            val isGroupOrChannel = chatMeta?.chatType == ChatType.GROUP || chatMeta?.chatType == ChatType.CHANNEL
                            val canOpenHeaderProfile = isGroupOrChannel || chatMeta?.privateUserId != null
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("chat_header_profile_btn")
                                    .clickable(enabled = canOpenHeaderProfile) {
                                        if (isGroupOrChannel) {
                                            onOpenGroupInfo()
                                        } else {
                                            chatMeta?.privateUserId?.let { onOpenPeerProfile(it) }
                                        }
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
                                    val typingLabel = chatMeta?.typingStatusLabel
                                    val autoDeleteSuffix = if ((chatMeta?.messageAutoDeleteTimeSec ?: 0) > 0) {
                                        " · Auto-delete ${formatAutoDeleteDuration(chatMeta!!.messageAutoDeleteTimeSec)}"
                                    } else ""
                                    val subtitleText = when {
                                        !typingLabel.isNullOrBlank() -> typingLabel
                                        chatMeta?.isSecret == true -> "End-to-End Encrypted$autoDeleteSuffix"
                                        chatMeta?.subtitle?.isNotBlank() == true -> "${chatMeta.subtitle}$autoDeleteSuffix"
                                        else -> "${state.tdLibConnectionState.label}$autoDeleteSuffix"
                                    }
                                    Text(
                                        text = subtitleText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = when {
                                            !typingLabel.isNullOrBlank() -> accent
                                            chatMeta?.isSecret == true -> ext.success
                                            else -> ext.subtleText
                                        },
                                        fontWeight = if (!typingLabel.isNullOrBlank()) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("chat_detail_subtitle")
                                    )
                                }
                            }
                            if (chatMeta?.privateUserId != null && !isBotChat) {
                                IconButton(
                                    onClick = { onStartVoiceCall(chatMeta.privateUserId) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("chat_header_voice_call_btn")
                                ) {
                                    Icon(Icons.Filled.Call, contentDescription = "Telegram voice call", tint = accent)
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
                                onClick = { showPowerToolsSheet = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("chat_power_tools_btn")
                            ) {
                                val powerCount = state.ghostEvents.size
                                BadgedBox(
                                    badge = {
                                        if (state.ghostReadEnabled || powerCount > 0) {
                                            Badge(
                                                containerColor = if (state.ghostReadEnabled) ext.warning else accent,
                                                contentColor = Color(0xFF061018)
                                            ) {
                                                Text(if (powerCount > 0) powerCount.toString() else "G")
                                            }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = "BLACK+ Power Tools", tint = accent)
                                }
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
                                    DropdownMenuItem(
                                        text = { Text("BLACK+ Power Tools") },
                                        leadingIcon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = accent) },
                                        onClick = {
                                            menuExpanded = false
                                            showPowerToolsSheet = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Create Poll") },
                                        leadingIcon = { Icon(Icons.Filled.Poll, contentDescription = null, tint = accent) },
                                        onClick = {
                                            menuExpanded = false
                                            showCreatePollDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Transfer Queue") },
                                        leadingIcon = { Icon(Icons.Filled.CloudUpload, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            onOpenUploadManager()
                                        },
                                        modifier = Modifier.testTag("chat_detail_uploads_btn")
                                    )
                                    if (isBotChat) {
                                        DropdownMenuItem(
                                            text = { Text("Bot Commands & Mini App") },
                                            leadingIcon = { Icon(Icons.Filled.SmartToy, contentDescription = null, tint = accent) },
                                            onClick = {
                                                menuExpanded = false
                                                showBotCommandsSheet = true
                                            }
                                        )
                                    }
                                    if (chatMeta?.privateUserId != null && !isBotChat) {
                                        DropdownMenuItem(
                                            text = { Text("Telegram Voice Call") },
                                            leadingIcon = { Icon(Icons.Outlined.Call, contentDescription = null, tint = accent) },
                                            onClick = {
                                                menuExpanded = false
                                                onStartVoiceCall(chatMeta.privateUserId)
                                            },
                                            modifier = Modifier.testTag("chat_menu_voice_call_btn")
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Telegram Video Call") },
                                            leadingIcon = { Icon(Icons.Filled.Videocam, contentDescription = null, tint = ext.telegramAccent) },
                                            onClick = {
                                                menuExpanded = false
                                                onStartVideoCall(chatMeta.privateUserId)
                                            },
                                            modifier = Modifier.testTag("chat_menu_video_call_btn")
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
                                            text = {
                                                val timerSuffix = if (chatMeta.messageAutoDeleteTimeSec > 0) {
                                                    " (${formatAutoDeleteDuration(chatMeta.messageAutoDeleteTimeSec)})"
                                                } else ""
                                                Text("Auto-Delete Messages$timerSuffix")
                                            },
                                            leadingIcon = { Icon(Icons.Filled.Timer, contentDescription = null, tint = accent) },
                                            onClick = {
                                                menuExpanded = false
                                                showAutoDeleteDialog = true
                                            },
                                            modifier = Modifier.testTag("chat_auto_delete_btn")
                                        )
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
                                            text = { Text("View Profile") },
                                            leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null, tint = accent) },
                                            onClick = {
                                                menuExpanded = false
                                                onOpenPeerProfile(chatMeta.privateUserId)
                                            }
                                        )
                                        if (!isBotChat) {
                                            if (!state.isPeerContact) {
                                                DropdownMenuItem(
                                                    text = { Text("Add to Contacts") },
                                                    leadingIcon = { Icon(Icons.Outlined.PersonAdd, contentDescription = null, tint = ext.success) },
                                                    onClick = {
                                                        menuExpanded = false
                                                        showAddContactDialog = true
                                                    }
                                                )
                                            } else {
                                                DropdownMenuItem(
                                                    text = { Text("Remove from Contacts", color = ext.danger) },
                                                    leadingIcon = { Icon(Icons.Filled.PersonRemove, contentDescription = null, tint = ext.danger) },
                                                    onClick = {
                                                        menuExpanded = false
                                                        pendingDestructiveAction = "remove_contact"
                                                    }
                                                )
                                            }
                                        }
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = if (state.isPeerBlocked) "Unblock User on Telegram" else "Block User on Telegram",
                                                    color = ext.danger
                                                )
                                            },
                                            leadingIcon = { Icon(Icons.Filled.Block, contentDescription = null, tint = ext.danger) },
                                            onClick = {
                                                menuExpanded = false
                                                if (state.isPeerBlocked) {
                                                    onBlockPeer()
                                                } else {
                                                    pendingDestructiveAction = "block_user"
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider(thickness = 1.dp, color = ext.divider)
                        if (chatMeta?.privateUserId != null &&
                            !isBotChat &&
                            !state.isPeerContact &&
                            !state.isPeerContactBannerDismissed
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { showAddContactDialog = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("chat_add_contact_bar_btn")
                                ) {
                                    Icon(Icons.Outlined.PersonAdd, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add Contact", color = accent, fontWeight = FontWeight.SemiBold)
                                }
                                Box(modifier = Modifier.width(1.dp).height(20.dp).background(ext.divider))
                                TextButton(
                                    onClick = {
                                        if (state.isPeerBlocked) {
                                            onBlockPeer()
                                        } else {
                                            pendingDestructiveAction = "block_user"
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("chat_block_bar_btn")
                                ) {
                                    Icon(Icons.Filled.Block, contentDescription = null, tint = ext.danger, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (state.isPeerBlocked) "Unblock User" else "Block User",
                                        color = ext.danger,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                IconButton(
                                    onClick = onDismissPeerContactBanner,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("chat_dismiss_contact_bar_btn")
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Dismiss contact suggestion", tint = ext.subtleText, modifier = Modifier.size(18.dp))
                                }
                            }
                            HorizontalDivider(thickness = 0.6.dp, color = ext.divider)
                        }
                        if (isBotChat) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onStartBot() }
                                        .testTag("bot_bar_start_btn"),
                                    shape = RoundedCornerShape(10.dp),
                                    color = accent.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                                        Text("Start Bot", style = MaterialTheme.typography.labelMedium, color = accent, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { showBotCommandsSheet = true }
                                        .testTag("bot_bar_commands_btn"),
                                    shape = RoundedCornerShape(10.dp),
                                    color = ext.cardSurface,
                                    border = BorderStroke(1.dp, ext.cardBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Filled.MenuBook, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                                        Text(
                                            text = if (state.botInfo?.commands?.isNotEmpty() == true) {
                                                "Commands (${state.botInfo.commands.size})"
                                            } else "Commands",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                if (!state.botInfo?.menuButtonUrl.isNullOrBlank() || state.botInfo?.hasMainWebApp == true) {
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onLaunchBotMenuWebApp() }
                                            .testTag("bot_bar_webapp_btn"),
                                        shape = RoundedCornerShape(10.dp),
                                        color = ext.telegramAccent.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, ext.telegramAccent.copy(alpha = 0.4f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Filled.Apps, contentDescription = null, tint = ext.telegramAccent, modifier = Modifier.size(15.dp))
                                            Text(
                                                text = state.botInfo?.menuButtonText?.ifBlank { "Open Mini App" } ?: "Open Mini App",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = ext.telegramAccent,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(thickness = 0.6.dp, color = ext.divider)
                        }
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
                                    translatedText = state.translatedTextsByMsgId[message.id],
                                    isTranslating = message.id in state.translatingMsgIds,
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
                                    onLinkClick = onLinkClick,
                                    onInlineButtonClick = { btn ->
                                        onInlineButtonClick(message, btn) { textToCopy ->
                                            clipboardManager.setText(AnnotatedString(textToCopy))
                                        }
                                    },
                                    onVotePoll = { optIdx -> onVotePoll(message, optIdx) },
                                    onTranslate = { onTranslateMessage(message) },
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
                                if (isBotChat) {
                                    IconButton(
                                        onClick = { showBotCommandsSheet = true },
                                        modifier = Modifier.minimumInteractiveComponentSize().testTag("composer_bot_cmd_btn")
                                    ) {
                                        Icon(Icons.Filled.SmartToy, contentDescription = "Bot commands", tint = accent)
                                    }
                                }
                                if (state.replyKeyboard != null && state.isReplyKeyboardHidden) {
                                    IconButton(
                                        onClick = { onToggleReplyKeyboardHidden(false) },
                                        modifier = Modifier.minimumInteractiveComponentSize().testTag("show_bot_keyboard_btn")
                                    ) {
                                        Icon(Icons.Filled.Keyboard, contentDescription = "Show bot keyboard", tint = accent)
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        onLoadStickersAndGifs()
                                        showStickersGifsSheet = true
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("chat_stickers_gifs_btn")
                                ) {
                                    Icon(Icons.Filled.EmojiEmotions, contentDescription = "Stickers and GIFs", tint = ext.subtleText)
                                }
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
                                    Box {
                                        Box(
                                            modifier = Modifier
                                                .padding(end = 4.dp)
                                                .minimumInteractiveComponentSize()
                                                .size(42.dp)
                                                .clip(CircleShape)
                                                .background(accent)
                                                .combinedClickable(
                                                    onClick = onSendMessage,
                                                    onLongClick = { sendOptionsExpanded = true }
                                                )
                                                .testTag("send_message_btn"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Send,
                                                contentDescription = "Send message (long-press for silent or scheduled)",
                                                tint = if (ext.isDark) Color(0xFF061018) else Color.White,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = sendOptionsExpanded,
                                            onDismissRequest = { sendOptionsExpanded = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Send Without Sound (Silent)") },
                                                leadingIcon = {
                                                    Icon(Icons.Filled.NotificationsOff, contentDescription = null, tint = accent)
                                                },
                                                onClick = {
                                                    sendOptionsExpanded = false
                                                    onSendMessageSilent()
                                                },
                                                modifier = Modifier.testTag("send_message_silent_btn")
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Schedule Message") },
                                                leadingIcon = {
                                                    Icon(Icons.Filled.Schedule, contentDescription = null, tint = accent)
                                                },
                                                onClick = {
                                                    sendOptionsExpanded = false
                                                    showPowerToolsSheet = true
                                                },
                                                modifier = Modifier.testTag("send_message_schedule_btn")
                                            )
                                        }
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
                            if (state.replyKeyboard != null && !state.isReplyKeyboardHidden) {
                                HorizontalDivider(thickness = 0.6.dp, color = ext.divider)
                                BotReplyKeyboardBar(
                                    keyboard = state.replyKeyboard,
                                    accent = accent,
                                    onButtonClick = onReplyKeyboardClick,
                                    onHide = { onToggleReplyKeyboardHidden(true) }
                                )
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
            onRequestDownload = onDownloadAttachment,
            onOpenInVideoPlayer = onOpenInVideoPlayer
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
            onAdminAction = onApplyAdminAction,
            onMemberClick = { memberId ->
                onDismissGroupInfo()
                onOpenPeerProfile(memberId)
            }
        )
    }

    if (state.showPeerProfileSheet) {
        val targetIsSameChatPeer = state.peerProfile == null || state.peerProfile.userId == chatMeta?.privateUserId
        PeerProfileBottomSheet(
            profile = state.peerProfile,
            isLoading = state.isLoadingPeerProfile,
            fallbackName = state.title,
            fallbackPhotoPath = if (targetIsSameChatPeer) chatMeta?.photoPath else null,
            isMuted = targetIsSameChatPeer && chatMeta?.isMuted == true,
            canToggleMute = targetIsSameChatPeer && chatMeta != null,
            canStartSecretChat = true,
            peerPosts = state.peerPosts,
            shareableGroupChats = state.shareableGroupChats,
            mediaItems = if (targetIsSameChatPeer) state.messages else emptyList(),
            onDismiss = onDismissPeerProfile,
            onMessageClick = onDismissPeerProfile,
            onAddOrEditContact = { first, last -> onAddPeerContact(first, last) },
            onRemoveContact = onRemovePeerContact,
            onToggleBlock = onBlockPeer,
            onToggleMute = onToggleMuteChat,
            onStartSecretChat = onStartPeerSecretChat,
            onLinkClick = onLinkClick,
            onOpenMiniApp = onOpenPeerMiniApp,
            onRestartBot = onRestartPeerBot,
            onAddBotToGroup = onAddBotToGroup,
            onVoiceCallClick = if (state.peerProfile?.isBot != true && (state.peerProfile?.userId ?: chatMeta?.privateUserId) != null) {
                { onStartVoiceCall(state.peerProfile?.userId ?: chatMeta?.privateUserId) }
            } else null,
            onVideoCallClick = if (state.peerProfile?.isBot != true && (state.peerProfile?.userId ?: chatMeta?.privateUserId) != null) {
                { onStartVideoCall(state.peerProfile?.userId ?: chatMeta?.privateUserId) }
            } else null
        )
    }

    if (showAddContactDialog) {
        val nameParts = state.title.trim().split(" ", limit = 2)
        AddOrEditContactDialog(
            title = "Add Contact",
            requirePhoneOrUsername = false,
            initialFirstName = nameParts.getOrElse(0) { "" },
            initialLastName = nameParts.getOrElse(1) { "" },
            confirmLabel = "Add Contact",
            onConfirm = { _, first, last ->
                showAddContactDialog = false
                onAddPeerContact(first, last)
            },
            onDismiss = { showAddContactDialog = false }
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
            "remove_contact" -> Triple(
                "Remove ${state.title}?",
                "Remove this user from your Telegram contacts?",
                "Remove Contact"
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
                            "remove_contact" -> onRemovePeerContact()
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

    if (showBotCommandsSheet) {
        BotCommandsSheet(
            title = state.title,
            botInfo = state.botInfo,
            accent = accent,
            onSelectCommand = onSendBotCommand,
            onStartBot = onStartBot,
            onLaunchMenuWebApp = onLaunchBotMenuWebApp,
            onDismiss = { showBotCommandsSheet = false }
        )
    }

    if (showPowerToolsSheet) {
        BlackPowerToolsSheet(
            ghostReadEnabled = state.ghostReadEnabled,
            ghostEvents = state.ghostEvents,
            translationTargetLang = state.translationTargetLang,
            hasComposerText = state.composerText.isNotBlank(),
            accent = accent,
            onToggleGhostRead = onToggleGhostRead,
            onMarkReadNow = onMarkChatReadNow,
            onClearGhostEvents = onClearGhostEvents,
            onSelectTranslationLang = onSelectTranslationLang,
            onScheduleComposer = onScheduleMessage,
            onOpenCreatePoll = { showCreatePollDialog = true },
            onDismiss = { showPowerToolsSheet = false }
        )
    }

    if (showCreatePollDialog) {
        CreatePollDialog(
            accent = accent,
            onCreatePoll = onCreatePoll,
            onDismiss = { showCreatePollDialog = false }
        )
    }

    state.activeWebApp?.let { webLaunch ->
        TelegramWebAppDialog(
            launch = webLaunch,
            onClose = onCloseWebApp,
            onOpenExternal = { externalUrl ->
                if (isTelegramLinkUrl(externalUrl)) {
                    onCloseWebApp()
                    onLinkClick(externalUrl)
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
                onLinkClick(tgUrl)
            },
            onSendWebAppData = onSendWebAppData
        )
    }

    state.callbackAlertDialog?.let { alertMessage ->
        AlertDialog(
            onDismissRequest = onDismissCallbackAlert,
            containerColor = ext.elevatedSurface,
            title = { Text(state.title) },
            text = { Text(alertMessage) },
            confirmButton = {
                TextButton(onClick = onDismissCallbackAlert) {
                    Text("OK", color = accent)
                }
            }
        )
    }

    if (showAutoDeleteDialog) {
        AutoDeleteTimerDialog(
            currentSeconds = chatMeta?.messageAutoDeleteTimeSec ?: 0,
            accent = accent,
            onSelectDuration = onSetAutoDeleteTimer,
            onDismiss = { showAutoDeleteDialog = false }
        )
    }

    if (showStickersGifsSheet) {
        StickerAndGifBottomSheet(
            stickerSets = state.stickerSets,
            savedAnimations = state.savedAnimations,
            isLoading = state.isLoadingStickersGifs,
            accent = accent,
            onSelectSticker = onSendSticker,
            onSelectAnimation = onSendSavedAnimation,
            onRetryLoad = onLoadStickersAndGifs,
            onDismiss = { showStickersGifsSheet = false }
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
