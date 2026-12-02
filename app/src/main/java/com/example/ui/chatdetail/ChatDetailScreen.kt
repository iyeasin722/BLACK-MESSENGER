package com.example.ui.chatdetail

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Videocam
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.call.model.CallType
import com.example.core.designsystem.BannerTone
import com.example.core.designsystem.BlackMonogramTile
import com.example.core.designsystem.IntegrationBanner
import com.example.core.designsystem.SystemModeBadge
import com.example.core.model.ChatMessage
import com.example.core.model.SystemMode
import com.example.core.model.ThemePreference
import com.example.ui.theme.BlackMessengerTheme
import com.example.ui.theme.LocalBlackExtendedColors

@Composable
fun ChatDetailScreen(
    mode: SystemMode,
    chatId: String,
    title: String,
    isPreview: Boolean,
    onBack: () -> Unit,
    onOpenUploadManager: () -> Unit,
    onStartBlackCall: (chatId: String, title: String, callType: CallType) -> Unit = { _, _, _ -> },
    viewModel: ChatDetailViewModel = hiltViewModel()
) {
    LaunchedEffect(mode, chatId, title, isPreview) {
        viewModel.loadChat(mode, chatId, title, isPreview)
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingCallType by remember { mutableStateOf<CallType?>(null) }
    var callNoticeBanner by remember { mutableStateOf<String?>(null) }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val callType = pendingCallType
        pendingCallType = null
        val micOk = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val camOk = results[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        when {
            callType == null -> Unit
            !micOk -> callNoticeBanner = "Microphone permission is required for BLACK Mode calling."
            callType == CallType.VIDEO && !camOk -> callNoticeBanner = "Camera permission is required for BLACK Video calls."
            else -> {
                callNoticeBanner = null
                onStartBlackCall(state.chatId, state.title, callType)
            }
        }
    }

    fun requestAndStartCall(callType: CallType) {
        if (state.mode == SystemMode.TELEGRAM) {
            callNoticeBanner = "Telegram calling is pending: official TDLib 1.8.70 (libtdjsonjava.so) requires libtgcalls native VoIP."
            return
        }
        if (state.isPreview) {
            callNoticeBanner = "Demo chats cannot place calls. Open a real BLACK Mode conversation or use BLACK Calling Console."
            return
        }
        val micOk = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val camOk = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (micOk && (callType != CallType.VIDEO || camOk)) {
            callNoticeBanner = null
            onStartBlackCall(state.chatId, state.title, callType)
        } else {
            pendingCallType = callType
            val perms = if (callType == CallType.VIDEO) {
                arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
            } else {
                arrayOf(Manifest.permission.RECORD_AUDIO)
            }
            callPermissionLauncher.launch(perms)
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
        state = state.copy(feedbackBanner = callNoticeBanner ?: state.feedbackBanner),
        onBack = onBack,
        onOpenUploadManager = onOpenUploadManager,
        onStartVoiceCall = { requestAndStartCall(CallType.VOICE) },
        onStartVideoCall = { requestAndStartCall(CallType.VIDEO) },
        onComposerChange = viewModel::updateComposer,
        onSendMessage = viewModel::sendMessage,
        onPickMedia = {
            photoPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
            )
        },
        onPickDocument = { documentPicker.launch(arrayOf("*/*")) },
        onSelectReply = viewModel::selectReplyTarget,
        onRequestForward = viewModel::requestForward,
        onConfirmForward = viewModel::forwardMessageToChat,
        onDismissForward = { viewModel.requestForward(null) },
        onDownloadAttachment = viewModel::downloadAttachment,
        onCancelTransfer = viewModel::cancelAttachmentTransfer,
        onLoadOlderMessages = viewModel::loadOlderMessages,
        onToggleVoiceDraft = viewModel::toggleVoiceDraft,
        onToggleAudioPlayback = viewModel::toggleAudioPlaybackPreview,
        onBlockAndReport = { viewModel.blockAndReport("Reported from BLACK chat screen") },
        onLoadDemoSamples = viewModel::loadDemoPreviewSamples,
        onRetryLoad = viewModel::retryLoad,
        onSimulateError = viewModel::simulateErrorState
    )
}

@Composable
fun ChatDetailContent(
    state: ChatDetailUiState,
    onBack: () -> Unit,
    onOpenUploadManager: () -> Unit,
    onStartVoiceCall: () -> Unit = {},
    onStartVideoCall: () -> Unit = {},
    onComposerChange: (String) -> Unit,
    onSendMessage: () -> Unit,
    onPickMedia: () -> Unit,
    onPickDocument: () -> Unit,
    onSelectReply: (ChatMessage?) -> Unit,
    onRequestForward: (ChatMessage) -> Unit = {},
    onConfirmForward: (Long) -> Unit = {},
    onDismissForward: () -> Unit = {},
    onDownloadAttachment: (ChatMessage) -> Unit = {},
    onCancelTransfer: (ChatMessage) -> Unit = {},
    onLoadOlderMessages: () -> Unit = {},
    onToggleVoiceDraft: () -> Unit,
    onToggleAudioPlayback: (String) -> Unit,
    onBlockAndReport: () -> Unit,
    onLoadDemoSamples: () -> Unit,
    onRetryLoad: () -> Unit,
    onSimulateError: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val modeAccent = if (state.mode == SystemMode.TELEGRAM) ext.telegramAccent else ext.cyanAccent
    var menuExpanded by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        containerColor = ext.chatCanvas,
        topBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = ext.voidBackground
            ) {
                Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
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
                                tint = modeAccent
                            )
                        }
                        BlackMonogramTile(
                            name = state.title,
                            mode = state.mode,
                            sizeDp = 42
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = state.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                SystemModeBadge(mode = state.mode)
                            }
                            val subtitle = when {
                                state.isPreview -> "${state.mode.displayName} · Local Preview"
                                state.mode == SystemMode.TELEGRAM -> state.tdLibConnectionState.label
                                else -> "BLACK WSS CHANNEL"
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = modeAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (state.mode == SystemMode.BLACK && !state.isPreview) {
                            IconButton(
                                onClick = onStartVoiceCall,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("chat_detail_voice_call_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Call,
                                    contentDescription = "Start BLACK voice call",
                                    tint = modeAccent
                                )
                            }
                            IconButton(
                                onClick = onStartVideoCall,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("chat_detail_video_call_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Videocam,
                                    contentDescription = "Start BLACK video call",
                                    tint = modeAccent
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenUploadManager,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("chat_detail_uploads_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudUpload,
                                contentDescription = "BLACK Transfer",
                                tint = modeAccent
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("chat_moderation_menu_btn")
                            ) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "Thread options", tint = ext.subtleText)
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                if (state.mode == SystemMode.TELEGRAM && !state.isPreview) {
                                    DropdownMenuItem(
                                        text = { Text("Telegram Calling (Pending libtgcalls)") },
                                        leadingIcon = { Icon(Icons.Filled.Call, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            onStartVoiceCall()
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Load Demo Media Thread") },
                                    onClick = {
                                        menuExpanded = false
                                        onLoadDemoSamples()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Inspect Error State") },
                                    onClick = {
                                        menuExpanded = false
                                        onSimulateError()
                                    }
                                )
                                if (state.mode == SystemMode.BLACK) {
                                    DropdownMenuItem(
                                        text = { Text("Block & Report User") },
                                        leadingIcon = { Icon(Icons.Filled.Block, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            onBlockAndReport()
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
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(ext.chatCanvas),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (state.isPreview) {
                Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    IntegrationBanner(
                        title = "Demo Conversation",
                        body = "Local showcase for BLACK CONVERSATIONS transmission blocks, voice waveforms & media.",
                        tone = BannerTone.INFO
                    )
                }
            }

            if (state.feedbackBanner != null) {
                Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    IntegrationBanner(
                        title = "Transmission Notice",
                        body = state.feedbackBanner,
                        tone = BannerTone.INFO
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
                            CircularProgressIndicator(color = modeAccent)
                            Text(
                                text = "Syncing transmission log...",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.subtleText
                            )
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
                                modifier = Modifier
                                    .widthIn(max = 320.dp)
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Forum,
                                    contentDescription = "Empty thread",
                                    tint = modeAccent,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = "No transmissions yet",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Compose a signal below or preview local media & voice blocks.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.subtleText
                                )
                                Button(
                                    onClick = onLoadDemoSamples,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = modeAccent,
                                        contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White
                                    )
                                ) {
                                    Text("Preview Demo Blocks")
                                }
                            }
                        }
                    }

                    is ChatDetailLoadState.Error -> {
                        Surface(
                            modifier = Modifier
                                .padding(24.dp)
                                .testTag("chat_error_state"),
                            shape = MaterialTheme.shapes.large,
                            color = ext.cardSurface,
                            border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .widthIn(max = 320.dp)
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ErrorOutline,
                                    contentDescription = "Thread error",
                                    tint = ext.danger,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text("Unable to Load Thread", style = MaterialTheme.typography.titleMedium)
                                Text(loadState.message, style = MaterialTheme.typography.bodySmall, color = ext.subtleText)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = onRetryLoad) { Text("Retry") }
                                    Button(onClick = onLoadDemoSamples) { Text("Load Demo") }
                                }
                            }
                        }
                    }

                    ChatDetailLoadState.Content -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (state.canLoadOlder && !state.isPreview) {
                                item(key = "load_older_header") {
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        TextButton(
                                            onClick = onLoadOlderMessages,
                                            enabled = !state.isLoadingOlder,
                                            modifier = Modifier.testTag("load_older_messages_btn")
                                        ) {
                                            if (state.isLoadingOlder) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                            }
                                            Text("Load Older Messages", color = modeAccent)
                                        }
                                    }
                                }
                            }

                            items(state.messages, key = { it.id }) { message ->
                                MessageBubble(
                                    message = message,
                                    modeAccent = modeAccent,
                                    isPlayingAudio = state.playingAudioId == message.id,
                                    onToggleAudio = { onToggleAudioPlayback(message.id) },
                                    onReply = { onSelectReply(message) },
                                    onForward = if (!message.isPreviewData && message.mode == SystemMode.TELEGRAM) {
                                        { onRequestForward(message) }
                                    } else null,
                                    onDownloadAttachment = { onDownloadAttachment(message) },
                                    onCancelTransfer = { onCancelTransfer(message) }
                                )
                            }
                        }
                    }
                }
            }

            // Original Floating Graphite Composer Dock
            Column(
                modifier = Modifier
                    .widthIn(max = 800.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (state.replyTarget != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, modeAccent.copy(alpha = 0.40f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(28.dp)
                                    .background(modeAccent)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Reply to ${state.replyTarget.senderName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = modeAccent,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = state.replyTarget.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.subtleText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onSelectReply(null) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Cancel reply", tint = ext.subtleText)
                            }
                        }
                    }
                }

                if (state.isVoiceDraftActive) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(ext.danger)
                            )
                            Text(
                                text = "Voice note preview · 0:0${state.voiceDraftSeconds} (local draft)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onToggleVoiceDraft) {
                                Icon(Icons.Filled.Close, contentDescription = "Discard voice draft", tint = ext.subtleText)
                            }
                        }
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = ext.elevatedSurface,
                    border = BorderStroke(1.dp, ext.cardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onPickMedia,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("pick_media_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Image,
                                contentDescription = "Pick image or video",
                                tint = ext.subtleText
                            )
                        }
                        IconButton(
                            onClick = onPickDocument,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("pick_document_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AttachFile,
                                contentDescription = "Attach file",
                                tint = ext.subtleText
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            BasicTextField(
                                value = state.composerText,
                                onValueChange = onComposerChange,
                                maxLines = 4,
                                textStyle = TextStyle(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 15.sp
                                ),
                                cursorBrush = SolidColor(modeAccent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("chat_composer_input"),
                                decorationBox = { innerTextField ->
                                    if (state.composerText.isEmpty()) {
                                        Text(
                                            text = if (state.isPreview) "Transmit (local draft)..." else "Transmit signal...",
                                            color = ext.subtleText,
                                            fontSize = 15.sp
                                        )
                                    }
                                    innerTextField()
                                }
                            )
                        }
                        IconButton(
                            onClick = onToggleVoiceDraft,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("voice_message_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Mic,
                                contentDescription = "Voice message preview",
                                tint = if (state.isVoiceDraftActive) ext.danger else ext.subtleText
                            )
                        }
                        Box(
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .size(40.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(modeAccent)
                                .minimumInteractiveComponentSize()
                                .testTag("send_message_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            IconButton(onClick = onSendMessage) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send message",
                                    tint = if (ext.isDark) Color(0xFF05070A) else Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.forwardSourceMessage != null) {
        ForwardMessageDialog(
            targets = state.forwardTargetChats,
            onSelectTarget = onConfirmForward,
            onDismiss = onDismissForward
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ChatDetailDarkPreview() {
    BlackMessengerTheme(themePreference = ThemePreference.DARK) {
        ChatDetailContent(
            state = ChatDetailUiState(
                mode = SystemMode.BLACK,
                chatId = "demo_blk_1",
                title = "Yeasin Ali [DEMO]",
                isPreview = true,
                loadState = ChatDetailLoadState.Content,
                messages = ChatDetailViewModel.buildDemoMessages(SystemMode.BLACK, "demo_blk_1")
            ),
            onBack = {},
            onOpenUploadManager = {},
            onComposerChange = {},
            onSendMessage = {},
            onPickMedia = {},
            onPickDocument = {},
            onSelectReply = {},
            onToggleVoiceDraft = {},
            onToggleAudioPlayback = {},
            onBlockAndReport = {},
            onLoadDemoSamples = {},
            onRetryLoad = {},
            onSimulateError = {}
        )
    }
}
