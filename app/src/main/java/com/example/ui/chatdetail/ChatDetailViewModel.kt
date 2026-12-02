package com.example.ui.chatdetail

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.model.AttachmentKind
import com.example.core.model.ChatMessage
import com.example.core.model.ChatSummary
import com.example.core.model.MessageDeliveryStatus
import com.example.core.model.SystemMode
import com.example.data.black.BlackRepository
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibConnectionState
import com.example.tdlib.TdLibTransferDirection
import com.example.tdlib.TelegramRepository
import com.example.upload.UploadEngine
import com.example.upload.UploadPipeline
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ChatDetailLoadState {
    data object Loading : ChatDetailLoadState
    data object Empty : ChatDetailLoadState
    data class Error(val message: String) : ChatDetailLoadState
    data object Content : ChatDetailLoadState
}

data class ChatDetailUiState(
    val mode: SystemMode = SystemMode.BLACK,
    val chatId: String = "",
    val title: String = "",
    val isPreview: Boolean = false,
    val loadState: ChatDetailLoadState = ChatDetailLoadState.Loading,
    val messages: List<ChatMessage> = emptyList(),
    val composerText: String = "",
    val replyTarget: ChatMessage? = null,
    val forwardSourceMessage: ChatMessage? = null,
    val forwardTargetChats: List<ChatSummary> = emptyList(),
    val isVoiceDraftActive: Boolean = false,
    val voiceDraftSeconds: Int = 6,
    val playingAudioId: String? = null,
    val feedbackBanner: String? = null,
    val tdLibConnectionState: TdLibConnectionState = TdLibConnectionState.UNKNOWN,
    val canLoadOlder: Boolean = false,
    val isLoadingOlder: Boolean = false
)

@HiltViewModel
class ChatDetailViewModel @Inject constructor(
    private val blackRepository: BlackRepository,
    private val telegramRepository: TelegramRepository,
    private val uploadEngine: UploadEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatDetailUiState())
    val uiState: StateFlow<ChatDetailUiState> = _uiState.asStateFlow()

    private var liveCollectionJob: Job? = null
    private var activeTelegramChatId: Long? = null

    fun loadChat(mode: SystemMode, chatId: String, title: String, isPreview: Boolean) {
        liveCollectionJob?.cancel()
        liveCollectionJob = null

        val previousTgChatId = activeTelegramChatId
        if (previousTgChatId != null && (mode != SystemMode.TELEGRAM || isPreview || chatId.toLongOrNull() != previousTgChatId)) {
            viewModelScope.launch { telegramRepository.closeChat(previousTgChatId) }
            activeTelegramChatId = null
        }

        if (isPreview) {
            viewModelScope.launch {
                _uiState.value = _uiState.value.copy(
                    mode = mode,
                    chatId = chatId,
                    title = title,
                    isPreview = true,
                    loadState = ChatDetailLoadState.Loading,
                    feedbackBanner = null,
                    canLoadOlder = false
                )
                delay(180L)
                _uiState.value = _uiState.value.copy(
                    loadState = ChatDetailLoadState.Content,
                    messages = buildDemoMessages(mode, chatId)
                )
            }
            return
        }

        if (mode == SystemMode.TELEGRAM) {
            val tgChatId = chatId.toLongOrNull()
            if (tgChatId == null) {
                _uiState.value = ChatDetailUiState(
                    mode = mode,
                    chatId = chatId,
                    title = title,
                    isPreview = false,
                    loadState = ChatDetailLoadState.Error("Invalid Telegram chat identifier ($chatId).")
                )
                return
            }

            activeTelegramChatId = tgChatId
            _uiState.value = _uiState.value.copy(
                mode = mode,
                chatId = chatId,
                title = title,
                isPreview = false,
                loadState = ChatDetailLoadState.Loading,
                feedbackBanner = null,
                canLoadOlder = false
            )

            liveCollectionJob = viewModelScope.launch {
                launch {
                    val auth = telegramRepository.authState.value
                    if (auth is TdLibAuthState.Ready) {
                        val openRes = telegramRepository.openChat(tgChatId)
                        openRes.onFailure { err ->
                            _uiState.value = _uiState.value.copy(
                                loadState = ChatDetailLoadState.Error(
                                    err.message ?: "Unable to open Telegram chat."
                                )
                            )
                        }
                    } else {
                        _uiState.value = _uiState.value.copy(
                            loadState = ChatDetailLoadState.Empty,
                            feedbackBanner = when (auth) {
                                is TdLibAuthState.EnvironmentIncomplete -> auth.detail
                                else -> "Sign in via Telegram TDLib Auth to load and send real messages."
                            }
                        )
                    }
                }

                combine(
                    telegramRepository.messagesForChat(tgChatId),
                    telegramRepository.connectionState,
                    telegramRepository.chats,
                    telegramRepository.authState
                ) { tgMessages, connState, allChats, authState ->
                    val mappedMessages = tgMessages.map { it.toChatMessage() }
                    val targets = allChats
                        .filter { it.id != tgChatId }
                        .map { it.toChatSummary() }
                    Quad(mappedMessages, connState, targets, authState)
                }.collect { (mapped, connState, targets, authState) ->
                    val current = _uiState.value
                    val nextLoadState = when {
                        mapped.isNotEmpty() -> ChatDetailLoadState.Content
                        authState !is TdLibAuthState.Ready -> ChatDetailLoadState.Empty
                        current.loadState is ChatDetailLoadState.Error -> current.loadState
                        else -> ChatDetailLoadState.Empty
                    }
                    _uiState.value = current.copy(
                        loadState = nextLoadState,
                        messages = mapped,
                        tdLibConnectionState = connState,
                        forwardTargetChats = targets,
                        canLoadOlder = mapped.isNotEmpty() && authState is TdLibAuthState.Ready
                    )
                }
            }
        } else {
            viewModelScope.launch {
                _uiState.value = _uiState.value.copy(
                    mode = mode,
                    chatId = chatId,
                    title = title,
                    isPreview = false,
                    loadState = ChatDetailLoadState.Loading,
                    feedbackBanner = null,
                    canLoadOlder = false
                )
                delay(180L)
                _uiState.value = _uiState.value.copy(
                    loadState = ChatDetailLoadState.Empty,
                    messages = emptyList(),
                    feedbackBanner = "No cached server messages yet. Connect the BLACK Node.js backend to sync."
                )
            }
        }
    }

    fun loadOlderMessages() {
        val current = _uiState.value
        if (current.mode != SystemMode.TELEGRAM || current.isPreview || current.isLoadingOlder) return
        val tgChatId = current.chatId.toLongOrNull() ?: return
        val oldestId = current.messages.mapNotNull { it.numericId }.filter { it > 0L }.minOrNull() ?: return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoadingOlder = true)
            val res = telegramRepository.loadChatHistory(
                chatId = tgChatId,
                fromMessageId = oldestId,
                limit = 30
            )
            _uiState.value = _uiState.value.copy(
                isLoadingOlder = false,
                canLoadOlder = res.isSuccess && current.messages.isNotEmpty(),
                feedbackBanner = res.exceptionOrNull()?.message
            )
        }
    }

    fun retryLoad() {
        val current = _uiState.value
        loadChat(current.mode, current.chatId, current.title, current.isPreview)
    }

    fun loadDemoPreviewSamples() {
        val current = _uiState.value
        liveCollectionJob?.cancel()
        _uiState.value = current.copy(
            isPreview = true,
            loadState = ChatDetailLoadState.Content,
            messages = buildDemoMessages(current.mode, current.chatId),
            feedbackBanner = "Loaded labeled [DEMO] UI messages with Image, Video, Audio, Document & Voice cards."
        )
    }

    fun simulateErrorState() {
        _uiState.value = _uiState.value.copy(
            loadState = ChatDetailLoadState.Error("Simulated connection timeout while fetching thread history.")
        )
    }

    fun updateComposer(text: String) {
        _uiState.value = _uiState.value.copy(composerText = text)
    }

    fun selectReplyTarget(message: ChatMessage?) {
        _uiState.value = _uiState.value.copy(replyTarget = message)
    }

    fun requestForward(message: ChatMessage?) {
        _uiState.value = _uiState.value.copy(forwardSourceMessage = message)
    }

    fun forwardMessageToChat(targetChatId: Long) {
        val current = _uiState.value
        val sourceMsg = current.forwardSourceMessage ?: return
        val fromChatId = current.chatId.toLongOrNull() ?: return
        val sourceId = sourceMsg.numericId ?: return
        if (sourceId == 0L) return

        viewModelScope.launch {
            val res = telegramRepository.forwardMessages(
                targetChatId = targetChatId,
                fromChatId = fromChatId,
                messageIds = longArrayOf(sourceId)
            )
            _uiState.value = current.copy(
                forwardSourceMessage = null,
                feedbackBanner = res.fold(
                    onSuccess = { "Message forwarded via TDLib MTProto." },
                    onFailure = { it.message ?: "Forward failed." }
                )
            )
        }
    }

    fun downloadAttachment(message: ChatMessage) {
        val current = _uiState.value
        val fileId = message.tdFileId ?: return
        val chatId = current.chatId.toLongOrNull()
        val fileName = message.attachmentName ?: "telegram_media_$fileId"
        val mimeType = when (message.attachmentKind) {
            AttachmentKind.IMAGE -> "image/jpeg"
            AttachmentKind.VIDEO -> "video/mp4"
            AttachmentKind.AUDIO, AttachmentKind.VOICE -> "audio/ogg"
            else -> "application/octet-stream"
        }
        viewModelScope.launch {
            val res = telegramRepository.downloadMediaFile(fileId, chatId, fileName, mimeType)
            res.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    feedbackBanner = err.message ?: "Failed to start TDLib download."
                )
            }
        }
    }

    fun cancelAttachmentTransfer(message: ChatMessage) {
        val fileId = message.tdFileId ?: return
        val direction = if (message.isUploading) {
            TdLibTransferDirection.UPLOAD
        } else {
            TdLibTransferDirection.DOWNLOAD
        }
        viewModelScope.launch {
            telegramRepository.cancelTransfer(fileId, direction)
        }
    }

    fun toggleVoiceDraft() {
        val current = _uiState.value
        _uiState.value = current.copy(
            isVoiceDraftActive = !current.isVoiceDraftActive,
            voiceDraftSeconds = 8
        )
    }

    fun toggleAudioPlaybackPreview(messageId: String) {
        val current = _uiState.value
        val nextId = if (current.playingAudioId == messageId) null else messageId
        _uiState.value = current.copy(playingAudioId = nextId)
    }

    fun sendVoiceDraftPreview() {
        val current = _uiState.value
        val reply = current.replyTarget
        val draftMsg = ChatMessage(
            id = "voice_demo_${System.currentTimeMillis()}",
            chatId = current.chatId,
            mode = current.mode,
            senderName = "You (Voice UI Draft)",
            isOutgoing = true,
            text = "Voice note UI preview (${current.voiceDraftSeconds}s) — local draft only, no audio uploaded.",
            attachmentName = "voice_note_${current.voiceDraftSeconds}s.ogg",
            attachmentKind = AttachmentKind.VOICE,
            voiceDurationSec = current.voiceDraftSeconds,
            replyToSender = reply?.senderName,
            replyToSnippet = reply?.text,
            timestampLabel = "LOCAL DRAFT",
            deliveryStatus = MessageDeliveryStatus.LOCAL_DRAFT,
            isPreviewData = true
        )
        _uiState.value = current.copy(
            loadState = ChatDetailLoadState.Content,
            messages = current.messages + draftMsg,
            isVoiceDraftActive = false,
            replyTarget = null,
            feedbackBanner = "Added local Voice Note UI draft — real microphone recording is outside Stage 3."
        )
    }

    fun sendMessage() {
        val current = _uiState.value
        if (current.isVoiceDraftActive && current.composerText.isBlank()) {
            sendVoiceDraftPreview()
            return
        }
        val body = current.composerText.trim()
        if (body.isEmpty()) return
        val reply = current.replyTarget

        if (current.isPreview) {
            val draftMsg = ChatMessage(
                id = "local_preview_${System.currentTimeMillis()}",
                chatId = current.chatId,
                mode = current.mode,
                senderName = "You (Local UI Preview)",
                isOutgoing = true,
                text = body,
                replyToSender = reply?.senderName,
                replyToSnippet = reply?.text,
                timestampLabel = "LOCAL DRAFT",
                deliveryStatus = MessageDeliveryStatus.LOCAL_DRAFT,
                isPreviewData = true
            )
            _uiState.value = current.copy(
                loadState = ChatDetailLoadState.Content,
                messages = current.messages + draftMsg,
                composerText = "",
                replyTarget = null,
                feedbackBanner = "Added local UI preview draft only — no network message was transmitted."
            )
            return
        }

        viewModelScope.launch {
            if (current.mode == SystemMode.TELEGRAM) {
                val tgChatId = current.chatId.toLongOrNull()
                if (tgChatId == null) {
                    _uiState.value = current.copy(feedbackBanner = "Open a real Telegram chat to send messages.")
                    return@launch
                }
                val replyId = reply?.numericId?.takeIf { it != 0L }
                val res = telegramRepository.sendTextMessage(tgChatId, body, replyId)
                res.onSuccess {
                    _uiState.value = _uiState.value.copy(
                        composerText = "",
                        replyTarget = null,
                        feedbackBanner = null
                    )
                }.onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        feedbackBanner = err.message ?: "Telegram TDLib send failed."
                    )
                }
            } else {
                val res = blackRepository.sendMessage(current.chatId, body)
                res.onSuccess {
                    _uiState.value = current.copy(
                        composerText = "",
                        replyTarget = null,
                        feedbackBanner = null
                    )
                }.onFailure { err ->
                    _uiState.value = current.copy(
                        feedbackBanner = err.message ?: "BLACK server unreachable."
                    )
                }
            }
        }
    }

    fun enqueueAttachment(uri: Uri) {
        val current = _uiState.value
        val pipeline = if (current.mode == SystemMode.TELEGRAM) {
            UploadPipeline.TELEGRAM_TDLIB
        } else {
            UploadPipeline.BLACK_MULTIPART
        }
        if (pipeline == UploadPipeline.TELEGRAM_TDLIB && telegramRepository.authState.value !is TdLibAuthState.Ready) {
            _uiState.value = current.copy(
                feedbackBanner = "Complete Telegram TDLib login before uploading files to Telegram."
            )
            return
        }
        uploadEngine.enqueueUriUpload(
            uri = uri,
            pipeline = pipeline,
            targetChatId = current.chatId,
            isDryRun = false
        )
        _uiState.value = current.copy(
            feedbackBanner = "Started ${pipeline.label} upload. Inspect real byte progress here or in Upload Manager."
        )
    }

    fun blockAndReport(reason: String) {
        val current = _uiState.value
        viewModelScope.launch {
            val res = blackRepository.blockAndReportUser(
                targetUserId = current.chatId,
                displayName = current.title,
                reason = reason
            )
            _uiState.value = current.copy(
                feedbackBanner = if (res.isSuccess) {
                    "User blocked locally and moderation report dispatched."
                } else {
                    "Saved local block; backend report failed (${res.exceptionOrNull()?.message})."
                }
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        val tgChatId = activeTelegramChatId
        if (tgChatId != null) {
            // Fire-and-forget close on repository scope if needed is safe; cancel collection cleanly.
            liveCollectionJob?.cancel()
        }
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    companion object {
        fun buildDemoMessages(mode: SystemMode, chatId: String): List<ChatMessage> = listOf(
            ChatMessage(
                id = "demo_1",
                chatId = chatId,
                mode = mode,
                senderName = if (mode == SystemMode.TELEGRAM) "TDLib Architect [DEMO]" else "Yeasin Ali [DEMO]",
                isOutgoing = false,
                text = "Here is the updated dark-cyan network banner mockup for Stage 2.",
                attachmentName = "black_messenger_hero_banner.png",
                attachmentSizeBytes = 1_420_000L,
                attachmentKind = AttachmentKind.IMAGE,
                timestampLabel = "DEMO · 10:12",
                deliveryStatus = MessageDeliveryStatus.READ,
                isPreviewData = true
            ),
            ChatMessage(
                id = "demo_2",
                chatId = chatId,
                mode = mode,
                senderName = "You",
                isOutgoing = true,
                text = "Looks sharp! Uploading the resumable upload engine demo clip and protocol spec.",
                attachmentName = "upload_engine_walkthrough.mp4",
                attachmentSizeBytes = 14_800_000L,
                attachmentKind = AttachmentKind.VIDEO,
                replyToSender = if (mode == SystemMode.TELEGRAM) "TDLib Architect [DEMO]" else "Yeasin Ali [DEMO]",
                replyToSnippet = "Here is the updated dark-cyan network banner mockup for Stage 2.",
                timestampLabel = "DEMO · 10:14",
                deliveryStatus = MessageDeliveryStatus.READ,
                isPreviewData = true
            ),
            ChatMessage(
                id = "demo_3",
                chatId = chatId,
                mode = mode,
                senderName = if (mode == SystemMode.TELEGRAM) "TDLib Architect [DEMO]" else "Yeasin Ali [DEMO]",
                isOutgoing = false,
                text = "Quick voice overview on TDLib & BLACK Mode isolation:",
                attachmentName = "architecture_voice_note.ogg",
                attachmentSizeBytes = 94_200L,
                attachmentKind = AttachmentKind.VOICE,
                voiceDurationSec = 14,
                timestampLabel = "DEMO · 10:15",
                deliveryStatus = MessageDeliveryStatus.DELIVERED,
                isPreviewData = true
            ),
            ChatMessage(
                id = "demo_4",
                chatId = chatId,
                mode = mode,
                senderName = "You",
                isOutgoing = true,
                text = "Attached both the audio briefing and schema documentation below.",
                attachmentName = "stage2_postgres_schema.pdf",
                attachmentSizeBytes = 428_120L,
                attachmentKind = AttachmentKind.DOCUMENT,
                timestampLabel = "DEMO · 10:16",
                deliveryStatus = MessageDeliveryStatus.SENT,
                isPreviewData = true
            ),
            ChatMessage(
                id = "demo_5",
                chatId = chatId,
                mode = mode,
                senderName = if (mode == SystemMode.TELEGRAM) "TDLib Architect [DEMO]" else "Yeasin Ali [DEMO]",
                isOutgoing = false,
                text = "Ambient notification chime master track attached for review.",
                attachmentName = "cyan_pulse_chime.mp3",
                attachmentSizeBytes = 612_400L,
                attachmentKind = AttachmentKind.AUDIO,
                timestampLabel = "DEMO · 10:18",
                deliveryStatus = MessageDeliveryStatus.DELIVERED,
                isPreviewData = true
            )
        )
    }
}
