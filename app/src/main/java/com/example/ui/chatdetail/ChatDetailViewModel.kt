package com.example.ui.chatdetail

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.model.AttachmentKind
import com.example.core.model.BotChatInfoUi
import com.example.core.model.BotReplyButtonUi
import com.example.core.model.BotReplyKeyboardUi
import com.example.core.model.ChatMessage
import com.example.core.model.ChatSummary
import com.example.core.model.ChatType
import com.example.core.model.GhostCapturedEvent
import com.example.core.model.MessageInlineButtonUi
import com.example.tdlib.InlineButtonOutcome
import com.example.tdlib.RecordedVoiceClip
import com.example.tdlib.TdLibAdminAction
import com.example.tdlib.TdLibAnimationUi
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibChat
import com.example.tdlib.TdLibChatGroupInfo
import com.example.tdlib.TdLibConnectionState
import com.example.tdlib.TdLibPeerProfile
import com.example.tdlib.TdLibProfilePostsUi
import com.example.tdlib.TdLibStickerItem
import com.example.tdlib.TdLibStickerSetUi
import com.example.tdlib.TdLibTransferDirection
import com.example.tdlib.TelegramLinkResolution
import com.example.tdlib.TelegramRepository
import com.example.tdlib.TelegramWebAppLaunch
import com.example.tdlib.VoiceAudioHelper
import com.example.tdlib.VoicePlaybackState
import com.example.tdlib.formatAutoDeleteDuration
import com.example.upload.UploadEngine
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
    val chatId: String = "",
    val title: String = "",
    val chatMeta: TdLibChat? = null,
    val loadState: ChatDetailLoadState = ChatDetailLoadState.Loading,
    val messages: List<ChatMessage> = emptyList(),
    val pinnedMessage: ChatMessage? = null,
    val composerText: String = "",
    val replyTarget: ChatMessage? = null,
    val editingTarget: ChatMessage? = null,
    val forwardSourceMessage: ChatMessage? = null,
    val forwardTargetChats: List<ChatSummary> = emptyList(),
    val isInChatSearchActive: Boolean = false,
    val inChatSearchQuery: String = "",
    val inChatSearchResults: List<ChatMessage> = emptyList(),
    val isSearchingMessages: Boolean = false,
    val isRecordingVoice: Boolean = false,
    val recordingSeconds: Int = 0,
    val playbackState: VoicePlaybackState = VoicePlaybackState(),
    val groupInfo: TdLibChatGroupInfo? = null,
    val isLoadingGroupInfo: Boolean = false,
    val showGroupInfoSheet: Boolean = false,
    val feedbackBanner: String? = null,
    val tdLibConnectionState: TdLibConnectionState = TdLibConnectionState.UNKNOWN,
    val isTelegramReady: Boolean = false,
    val canLoadOlder: Boolean = false,
    val isLoadingOlder: Boolean = false,
    val peerPhoneNumber: String? = null,
    val peerUsername: String? = null,
    val isPeerContact: Boolean = false,
    val isPeerBlocked: Boolean = false,
    val isPeerContactBannerDismissed: Boolean = false,
    val peerProfile: TdLibPeerProfile? = null,
    val isLoadingPeerProfile: Boolean = false,
    val showPeerProfileSheet: Boolean = false,
    val botInfo: BotChatInfoUi? = null,
    val replyKeyboard: BotReplyKeyboardUi? = null,
    val isReplyKeyboardHidden: Boolean = false,
    val ghostReadEnabled: Boolean = false,
    val ghostEvents: List<GhostCapturedEvent> = emptyList(),
    val translatedTextsByMsgId: Map<String, String> = emptyMap(),
    val translatingMsgIds: Set<String> = emptySet(),
    val translationTargetLang: String = "bn",
    val activeWebApp: TelegramWebAppLaunch? = null,
    val callbackAlertDialog: String? = null,
    val peerPosts: TdLibProfilePostsUi = TdLibProfilePostsUi(),
    val shareableGroupChats: List<ChatSummary> = emptyList(),
    val stickerSets: List<TdLibStickerSetUi> = emptyList(),
    val savedAnimations: List<TdLibAnimationUi> = emptyList(),
    val isLoadingStickersGifs: Boolean = false
)

@HiltViewModel
class ChatDetailViewModel @Inject constructor(
    private val telegramRepository: TelegramRepository,
    private val uploadEngine: UploadEngine,
    private val voiceAudioHelper: VoiceAudioHelper
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatDetailUiState())
    val uiState: StateFlow<ChatDetailUiState> = _uiState.asStateFlow()

    private val isLoadingStickersGifs = MutableStateFlow(false)
    private var liveCollectionJob: Job? = null
    private var recordingTickerJob: Job? = null
    private var searchJob: Job? = null
    private var draftDebounceJob: Job? = null
    private var typingThrottleTimestampMs: Long = 0L
    private var hasEditedComposerSinceOpen: Boolean = false
    private var restoredDraftForChatId: Long? = null
    private var activeTelegramChatId: Long? = null

    fun loadChat(chatId: String, title: String) {
        liveCollectionJob?.cancel()
        liveCollectionJob = null
        draftDebounceJob?.cancel()
        draftDebounceJob = null

        val tgChatId = chatId.toLongOrNull()
        val previousTgChatId = activeTelegramChatId
        if (previousTgChatId != null && previousTgChatId != tgChatId) {
            val pendingText = if (hasEditedComposerSinceOpen && _uiState.value.editingTarget == null) {
                _uiState.value.composerText
            } else null
            val pendingReplyId = _uiState.value.replyTarget?.numericId?.takeIf { it != 0L }
            viewModelScope.launch {
                if (pendingText != null) {
                    telegramRepository.saveChatDraft(previousTgChatId, pendingText, pendingReplyId)
                }
                telegramRepository.cancelChatAction(previousTgChatId)
                telegramRepository.closeChat(previousTgChatId)
            }
            activeTelegramChatId = null
        }

        hasEditedComposerSinceOpen = false
        restoredDraftForChatId = null
        typingThrottleTimestampMs = 0L

        if (tgChatId == null) {
            _uiState.value = ChatDetailUiState(
                chatId = chatId,
                title = title,
                loadState = ChatDetailLoadState.Error("Invalid Telegram chat identifier ($chatId).")
            )
            return
        }

        activeTelegramChatId = tgChatId
        _uiState.value = ChatDetailUiState(
            chatId = chatId,
            title = title,
            loadState = ChatDetailLoadState.Loading
        )

        liveCollectionJob = viewModelScope.launch {
            launch {
                telegramRepository.hydrateCachedMessages(tgChatId)
                val auth = telegramRepository.authState.value
                if (auth is TdLibAuthState.Ready) {
                    telegramRepository.openChat(tgChatId).onFailure { err ->
                        if (_uiState.value.messages.isEmpty()) {
                            _uiState.value = _uiState.value.copy(
                                loadState = ChatDetailLoadState.Error(err.message ?: "Unable to open Telegram chat.")
                            )
                        } else {
                            _uiState.value = _uiState.value.copy(
                                feedbackBanner = err.message ?: "Offline · Showing cached Telegram messages."
                            )
                        }
                    }
                } else {
                    _uiState.value = _uiState.value.copy(
                        loadState = if (_uiState.value.messages.isEmpty()) ChatDetailLoadState.Empty else ChatDetailLoadState.Content,
                        feedbackBanner = when (auth) {
                            is TdLibAuthState.EnvironmentIncomplete -> auth.detail
                            TdLibAuthState.Uninitialized,
                            TdLibAuthState.WaitTdlibParameters -> "Connecting to Telegram MTProto..."
                            else -> "Sign in with your Telegram phone number to load and send messages."
                        }
                    )
                }
            }

            @Suppress("UNCHECKED_CAST")
            combine<Any?, CombinedChatSnapshot>(
                telegramRepository.messagesForChat(tgChatId),
                telegramRepository.connectionState,
                telegramRepository.chats,
                telegramRepository.authState,
                voiceAudioHelper.playbackState,
                telegramRepository.botInfoByChat,
                telegramRepository.replyKeyboardByChat,
                telegramRepository.ghostReadEnabled,
                telegramRepository.ghostEventsByChat,
                telegramRepository.contactUserIds,
                telegramRepository.blockedUserIdsFlow,
                telegramRepository.peerPostsByUserId,
                telegramRepository.installedStickerSets,
                telegramRepository.savedAnimations,
                isLoadingStickersGifs
            ) { values ->
                val tgMessages = values[0] as List<com.example.tdlib.TdLibMessage>
                val connState = values[1] as TdLibConnectionState
                val allChats = values[2] as List<TdLibChat>
                val authState = values[3] as TdLibAuthState
                val playback = values[4] as VoicePlaybackState
                val botMap = values[5] as Map<Long, BotChatInfoUi>
                val kbMap = values[6] as Map<Long, BotReplyKeyboardUi?>
                val ghostRead = values[7] as Boolean
                val ghostMap = values[8] as Map<Long, List<GhostCapturedEvent>>
                val contactIds = values[9] as Set<Long>
                val blockedIds = values[10] as Set<Long>
                val peerPostsMap = values[11] as Map<Long, TdLibProfilePostsUi>
                val stickerSets = values[12] as List<TdLibStickerSetUi>
                val savedAnimations = values[13] as List<TdLibAnimationUi>
                val loadingStickersGifs = values[14] as Boolean

                val mappedMessages = tgMessages.map { it.toChatMessage() }
                val chatMeta = allChats.firstOrNull { it.id == tgChatId }
                val targets = allChats.filter { it.id != tgChatId && !it.isSecret }.map { it.toChatSummary() }
                val groupTargets = allChats
                    .filter { !it.isSecret && (it.chatType == ChatType.GROUP || (it.chatType == ChatType.CHANNEL && it.canPostMessages)) }
                    .map { it.toChatSummary() }
                CombinedChatSnapshot(
                    messages = mappedMessages,
                    chatMeta = chatMeta,
                    connState = connState,
                    forwardTargets = targets,
                    authState = authState,
                    playback = playback,
                    botInfo = botMap[tgChatId],
                    replyKeyboard = kbMap[tgChatId],
                    ghostReadEnabled = ghostRead,
                    ghostEvents = ghostMap[tgChatId].orEmpty(),
                    contactIds = contactIds,
                    blockedIds = blockedIds,
                    peerPostsMap = peerPostsMap,
                    shareableGroupChats = groupTargets,
                    stickerSets = stickerSets,
                    savedAnimations = savedAnimations,
                    isLoadingStickersGifs = loadingStickersGifs
                )
            }.collect { snap ->
                val current = _uiState.value
                val nextLoadState = when {
                    snap.messages.isNotEmpty() -> ChatDetailLoadState.Content
                    snap.authState !is TdLibAuthState.Ready -> ChatDetailLoadState.Empty
                    current.loadState is ChatDetailLoadState.Error -> current.loadState
                    else -> ChatDetailLoadState.Empty
                }
                val pinned = snap.messages.lastOrNull { it.isPinned }
                val peerUserId = snap.chatMeta?.privateUserId
                val peerTarget = peerUserId?.let { telegramRepository.getPeerCallTarget(it) }
                val isContact = peerUserId != null && snap.contactIds.contains(peerUserId)
                val isBlocked = peerUserId != null && snap.blockedIds.contains(peerUserId)
                val activeProfileUserId = current.peerProfile?.userId ?: peerUserId
                val peerPosts = activeProfileUserId?.let { snap.peerPostsMap[it] } ?: current.peerPosts

                var nextComposerText = current.composerText
                var nextReplyTarget = current.replyTarget
                val serverDraft = snap.chatMeta?.draftText
                if (!hasEditedComposerSinceOpen &&
                    restoredDraftForChatId != tgChatId &&
                    !serverDraft.isNullOrBlank() &&
                    current.composerText.isEmpty() &&
                    current.editingTarget == null
                ) {
                    restoredDraftForChatId = tgChatId
                    nextComposerText = serverDraft
                    val draftReplyId = snap.chatMeta.draftReplyToMessageId
                    if (draftReplyId != null && nextReplyTarget == null) {
                        nextReplyTarget = snap.messages.firstOrNull { it.numericId == draftReplyId }
                    }
                }

                _uiState.value = current.copy(
                    title = snap.chatMeta?.title?.ifBlank { current.title } ?: current.title,
                    chatMeta = snap.chatMeta,
                    loadState = nextLoadState,
                    messages = snap.messages,
                    pinnedMessage = pinned,
                    composerText = nextComposerText,
                    replyTarget = nextReplyTarget,
                    tdLibConnectionState = snap.connState,
                    isTelegramReady = snap.authState is TdLibAuthState.Ready,
                    forwardTargetChats = snap.forwardTargets,
                    playbackState = snap.playback,
                    canLoadOlder = snap.messages.isNotEmpty() && snap.authState is TdLibAuthState.Ready,
                    peerPhoneNumber = peerTarget?.phoneNumber?.takeIf { it.isNotBlank() },
                    peerUsername = peerTarget?.username?.takeIf { it.isNotBlank() },
                    isPeerContact = isContact,
                    isPeerBlocked = isBlocked,
                    botInfo = snap.botInfo,
                    replyKeyboard = snap.replyKeyboard,
                    ghostReadEnabled = snap.ghostReadEnabled,
                    ghostEvents = snap.ghostEvents,
                    peerPosts = peerPosts,
                    shareableGroupChats = snap.shareableGroupChats,
                    stickerSets = snap.stickerSets,
                    savedAnimations = snap.savedAnimations,
                    isLoadingStickersGifs = snap.isLoadingStickersGifs
                )
            }
        }
    }

    fun loadOlderMessages() {
        val current = _uiState.value
        if (current.isLoadingOlder) return
        val tgChatId = current.chatId.toLongOrNull() ?: return
        val oldestId = current.messages.mapNotNull { it.numericId }.filter { it > 0L }.minOrNull() ?: return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoadingOlder = true)
            val res = telegramRepository.loadChatHistory(chatId = tgChatId, fromMessageId = oldestId, limit = 30)
            _uiState.value = _uiState.value.copy(
                isLoadingOlder = false,
                canLoadOlder = res.isSuccess && current.messages.isNotEmpty(),
                feedbackBanner = res.exceptionOrNull()?.message
            )
        }
    }

    fun retryLoad() {
        val current = _uiState.value
        loadChat(current.chatId, current.title)
    }

    fun updateComposer(text: String) {
        hasEditedComposerSinceOpen = true
        _uiState.value = _uiState.value.copy(composerText = text)
        val tgChatId = _uiState.value.chatId.toLongOrNull() ?: return
        if (_uiState.value.editingTarget != null) return

        val now = System.currentTimeMillis()
        if (text.isBlank()) {
            typingThrottleTimestampMs = 0L
            viewModelScope.launch { telegramRepository.cancelChatAction(tgChatId) }
        } else if (now - typingThrottleTimestampMs >= 4_000L) {
            typingThrottleTimestampMs = now
            viewModelScope.launch { telegramRepository.sendTypingAction(tgChatId) }
        }

        draftDebounceJob?.cancel()
        val replyId = _uiState.value.replyTarget?.numericId?.takeIf { it != 0L }
        draftDebounceJob = viewModelScope.launch {
            delay(600L)
            telegramRepository.saveChatDraft(tgChatId, text, replyId)
        }
    }

    fun selectReplyTarget(message: ChatMessage?) {
        _uiState.value = _uiState.value.copy(replyTarget = message, editingTarget = null)
    }

    fun startEditMessage(message: ChatMessage?) {
        _uiState.value = _uiState.value.copy(
            editingTarget = message,
            replyTarget = null,
            composerText = message?.text ?: ""
        )
    }

    fun cancelEditMessage() {
        _uiState.value = _uiState.value.copy(editingTarget = null, composerText = "")
    }

    fun deleteMessage(message: ChatMessage, revokeForAll: Boolean = true) {
        val chatId = _uiState.value.chatId.toLongOrNull() ?: return
        val msgId = message.numericId ?: return
        viewModelScope.launch {
            val res = telegramRepository.deleteMessages(chatId, longArrayOf(msgId), revokeForAll)
            res.onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Delete failed.")
            }
        }
    }

    fun toggleReaction(message: ChatMessage, emoji: String) {
        val chatId = _uiState.value.chatId.toLongOrNull() ?: return
        val msgId = message.numericId ?: return
        val alreadyChosen = message.reactions.any { it.emoji == emoji && it.isChosen }
        viewModelScope.launch {
            telegramRepository.toggleReaction(chatId, msgId, emoji, alreadyChosen).onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Could not update reaction.")
            }
        }
    }

    fun togglePinMessage(message: ChatMessage) {
        val chatId = _uiState.value.chatId.toLongOrNull() ?: return
        val msgId = message.numericId ?: return
        viewModelScope.launch {
            val res = if (message.isPinned) {
                telegramRepository.unpinMessage(chatId, msgId)
            } else {
                telegramRepository.pinMessage(chatId, msgId)
            }
            res.onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Could not update pin state.")
            }
        }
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
            _uiState.value = _uiState.value.copy(
                forwardSourceMessage = null,
                feedbackBanner = res.fold(
                    onSuccess = { "Message forwarded via Telegram MTProto." },
                    onFailure = { it.message ?: "Forward failed." }
                )
            )
        }
    }

    fun toggleInChatSearch(active: Boolean) {
        _uiState.value = _uiState.value.copy(
            isInChatSearchActive = active,
            inChatSearchQuery = if (!active) "" else _uiState.value.inChatSearchQuery,
            inChatSearchResults = if (!active) emptyList() else _uiState.value.inChatSearchResults
        )
    }

    fun updateInChatSearchQuery(query: String) {
        _uiState.value = _uiState.value.copy(inChatSearchQuery = query)
        searchJob?.cancel()
        val chatId = _uiState.value.chatId.toLongOrNull() ?: return
        if (query.trim().length < 2) {
            _uiState.value = _uiState.value.copy(inChatSearchResults = emptyList(), isSearchingMessages = false)
            return
        }
        searchJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSearchingMessages = true)
            delay(280L)
            val res = telegramRepository.searchChatMessages(chatId, query)
            _uiState.value = _uiState.value.copy(
                isSearchingMessages = false,
                inChatSearchResults = res.getOrNull()?.map { it.toChatMessage() }.orEmpty(),
                feedbackBanner = res.exceptionOrNull()?.message
            )
        }
    }

    fun startVoiceRecording() {
        val chatId = _uiState.value.chatId.toLongOrNull()
        val res = voiceAudioHelper.startRecording()
        res.onSuccess {
            recordingTickerJob?.cancel()
            _uiState.value = _uiState.value.copy(isRecordingVoice = true, recordingSeconds = 0, feedbackBanner = null)
            if (chatId != null) {
                viewModelScope.launch { telegramRepository.sendRecordingVoiceAction(chatId) }
            }
            recordingTickerJob = viewModelScope.launch {
                while (true) {
                    delay(1000L)
                    _uiState.value = _uiState.value.copy(recordingSeconds = _uiState.value.recordingSeconds + 1)
                }
            }
        }.onFailure { err ->
            _uiState.value = _uiState.value.copy(
                isRecordingVoice = false,
                feedbackBanner = err.message ?: "Unable to start microphone recording."
            )
        }
    }

    fun stopAndSendVoiceRecording() {
        recordingTickerJob?.cancel()
        recordingTickerJob = null
        val chatId = _uiState.value.chatId.toLongOrNull()
        val replyId = _uiState.value.replyTarget?.numericId?.takeIf { it != 0L }
        val clipRes = voiceAudioHelper.stopRecording()
        _uiState.value = _uiState.value.copy(isRecordingVoice = false, recordingSeconds = 0)
        if (chatId != null) {
            viewModelScope.launch { telegramRepository.cancelChatAction(chatId) }
        }

        clipRes.onSuccess { clip: RecordedVoiceClip ->
            if (chatId == null) return@onSuccess
            viewModelScope.launch {
                val res = telegramRepository.sendVoiceNote(chatId, clip, replyId)
                res.onSuccess {
                    _uiState.value = _uiState.value.copy(replyTarget = null, feedbackBanner = null)
                }.onFailure { err ->
                    _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Failed to send voice message.")
                }
            }
        }.onFailure { err ->
            _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Voice note discarded (too short).")
        }
    }

    fun cancelVoiceRecording() {
        recordingTickerJob?.cancel()
        recordingTickerJob = null
        voiceAudioHelper.cancelRecording()
        _uiState.value = _uiState.value.copy(isRecordingVoice = false, recordingSeconds = 0)
        val chatId = _uiState.value.chatId.toLongOrNull()
        if (chatId != null) {
            viewModelScope.launch { telegramRepository.cancelChatAction(chatId) }
        }
    }

    fun toggleAudioPlayback(message: ChatMessage) {
        val path = message.localFilePath
        if (!path.isNullOrBlank()) {
            voiceAudioHelper.togglePlayPause(path)
        } else if (message.tdFileId != null) {
            downloadAttachment(message)
            _uiState.value = _uiState.value.copy(feedbackBanner = "Downloading audio clip from Telegram...")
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
                    feedbackBanner = err.message ?: "Failed to start Telegram download."
                )
            }
        }
    }

    fun cancelAttachmentTransfer(message: ChatMessage) {
        val fileId = message.tdFileId ?: return
        val direction = if (message.isUploading) TdLibTransferDirection.UPLOAD else TdLibTransferDirection.DOWNLOAD
        viewModelScope.launch {
            telegramRepository.cancelTransfer(fileId, direction)
        }
    }

    fun sendMessage() {
        val current = _uiState.value
        val body = current.composerText.trim()
        if (body.isEmpty()) return
        val tgChatId = current.chatId.toLongOrNull() ?: return

        val editing = current.editingTarget
        if (editing != null) {
            val msgId = editing.numericId ?: return
            viewModelScope.launch {
                telegramRepository.editMessageText(tgChatId, msgId, body).onSuccess {
                    hasEditedComposerSinceOpen = false
                    _uiState.value = _uiState.value.copy(
                        composerText = "",
                        editingTarget = null,
                        feedbackBanner = null
                    )
                }.onFailure { err ->
                    _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Edit message failed.")
                }
            }
            return
        }

        draftDebounceJob?.cancel()
        typingThrottleTimestampMs = 0L
        val replyId = current.replyTarget?.numericId?.takeIf { it != 0L }
        viewModelScope.launch {
            val res = telegramRepository.sendTextMessage(tgChatId, body, replyId)
            res.onSuccess {
                hasEditedComposerSinceOpen = false
                telegramRepository.saveChatDraft(tgChatId, "", null)
                _uiState.value = _uiState.value.copy(
                    composerText = "",
                    replyTarget = null,
                    feedbackBanner = null
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Telegram send failed.")
            }
        }
    }

    fun sendMessageSilent() {
        val current = _uiState.value
        if (current.editingTarget != null) {
            sendMessage()
            return
        }
        val body = current.composerText.trim()
        if (body.isEmpty()) return
        val tgChatId = current.chatId.toLongOrNull() ?: return
        draftDebounceJob?.cancel()
        typingThrottleTimestampMs = 0L
        val replyId = current.replyTarget?.numericId?.takeIf { it != 0L }
        viewModelScope.launch {
            val res = telegramRepository.sendSilentTextMessage(tgChatId, body, replyId)
            res.onSuccess {
                hasEditedComposerSinceOpen = false
                telegramRepository.saveChatDraft(tgChatId, "", null)
                _uiState.value = _uiState.value.copy(
                    composerText = "",
                    replyTarget = null,
                    feedbackBanner = "Sent silently without notification."
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Silent send failed.")
            }
        }
    }

    fun setAutoDeleteTimer(ttlSec: Int) {
        val chatId = _uiState.value.chatId.toLongOrNull() ?: return
        viewModelScope.launch {
            telegramRepository.setChatAutoDeleteTime(chatId, ttlSec).onSuccess {
                _uiState.value = _uiState.value.copy(
                    feedbackBanner = if (ttlSec <= 0) {
                        "Auto-delete messages turned off."
                    } else {
                        "Auto-delete timer set to ${formatAutoDeleteDuration(ttlSec)}."
                    }
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Could not update auto-delete timer.")
            }
        }
    }

    fun loadStickersAndGifs() {
        if (isLoadingStickersGifs.value) return
        viewModelScope.launch {
            isLoadingStickersGifs.value = true
            telegramRepository.loadStickersAndSavedAnimations().onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Could not load stickers and GIFs.")
            }
            isLoadingStickersGifs.value = false
        }
    }

    fun sendSticker(sticker: TdLibStickerItem) {
        val chatId = _uiState.value.chatId.toLongOrNull() ?: return
        val replyId = _uiState.value.replyTarget?.numericId?.takeIf { it != 0L }
        viewModelScope.launch {
            telegramRepository.sendSticker(chatId, sticker, replyId).onSuccess {
                _uiState.value = _uiState.value.copy(replyTarget = null, feedbackBanner = null)
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Could not send sticker.")
            }
        }
    }

    fun sendSavedAnimation(animation: TdLibAnimationUi) {
        val chatId = _uiState.value.chatId.toLongOrNull() ?: return
        val replyId = _uiState.value.replyTarget?.numericId?.takeIf { it != 0L }
        viewModelScope.launch {
            telegramRepository.sendSavedAnimation(chatId, animation, replyId).onSuccess {
                _uiState.value = _uiState.value.copy(replyTarget = null, feedbackBanner = null)
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Could not send GIF.")
            }
        }
    }

    fun enqueueAttachment(uri: Uri) {
        val current = _uiState.value
        if (telegramRepository.authState.value !is TdLibAuthState.Ready) {
            _uiState.value = current.copy(feedbackBanner = "Complete Telegram login before uploading media.")
            return
        }
        uploadEngine.enqueueUriUpload(
            uri = uri,
            targetChatId = current.chatId,
            isDryRun = false
        )
        _uiState.value = current.copy(
            feedbackBanner = "Queued Telegram media upload. Progress is tracked live."
        )
    }

    fun toggleMuteChat() {
        val meta = _uiState.value.chatMeta ?: return
        viewModelScope.launch {
            telegramRepository.setChatMuted(meta.id, !meta.isMuted).onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Could not update mute state.")
            }
        }
    }

    fun closeSecretChat() {
        val chatId = _uiState.value.chatId.toLongOrNull() ?: return
        viewModelScope.launch {
            telegramRepository.closeSecretChatByChatId(chatId).onSuccess {
                _uiState.value = _uiState.value.copy(feedbackBanner = "Secret Chat closed.")
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Failed to close Secret Chat.")
            }
        }
    }

    fun leaveCurrentChat(onLeft: () -> Unit) {
        val chatId = _uiState.value.chatId.toLongOrNull() ?: return
        viewModelScope.launch {
            telegramRepository.leaveChat(chatId).onSuccess {
                onLeft()
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Failed to leave chat.")
            }
        }
    }

    fun openPeerProfile(userId: Long? = null) {
        val targetId = userId ?: _uiState.value.chatMeta?.privateUserId ?: return
        val existingPosts = telegramRepository.peerPostsByUserId.value[targetId] ?: TdLibProfilePostsUi(isLoading = true)
        _uiState.value = _uiState.value.copy(
            showPeerProfileSheet = true,
            isLoadingPeerProfile = true,
            peerPosts = existingPosts
        )
        viewModelScope.launch {
            launch {
                val res = telegramRepository.loadPeerProfile(targetId)
                _uiState.value = _uiState.value.copy(
                    isLoadingPeerProfile = false,
                    peerProfile = res.getOrNull(),
                    feedbackBanner = res.exceptionOrNull()?.message
                )
            }
            launch {
                telegramRepository.loadPeerProfilePosts(targetId).onSuccess { loadedPosts ->
                    if (_uiState.value.peerProfile?.userId == targetId || userId == null) {
                        _uiState.value = _uiState.value.copy(peerPosts = loadedPosts)
                    }
                }
            }
        }
    }

    fun openPeerMainMiniApp() {
        val current = _uiState.value
        val profile = current.peerProfile
        val botUserId = profile?.userId ?: current.botInfo?.botUserId ?: current.chatMeta?.privateUserId ?: 0L
        if (botUserId <= 0L) return
        val chatId = profile?.botChatId ?: current.chatId.toLongOrNull() ?: 0L
        val title = profile?.displayName ?: current.title.ifBlank { "Mini App" }
        viewModelScope.launch {
            telegramRepository.openMainMiniApp(
                botUserId = botUserId,
                chatId = chatId,
                title = title
            ).onSuccess { launch ->
                _uiState.value = _uiState.value.copy(
                    showPeerProfileSheet = false,
                    activeWebApp = launch
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    feedbackBanner = err.message ?: "Unable to launch Mini App."
                )
            }
        }
    }

    fun addPeerBotToGroup(targetChatId: Long) {
        val current = _uiState.value
        val botUserId = current.peerProfile?.userId ?: current.botInfo?.botUserId ?: current.chatMeta?.privateUserId ?: return
        val botName = current.peerProfile?.displayName ?: current.title
        val targetTitle = current.shareableGroupChats.firstOrNull { it.id.toLongOrNull() == targetChatId }?.title ?: "chat"
        viewModelScope.launch {
            telegramRepository.addBotToChat(botUserId, targetChatId).onSuccess {
                _uiState.value = _uiState.value.copy(
                    feedbackBanner = "Added $botName to $targetTitle."
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    feedbackBanner = err.message ?: "Unable to add bot to group or channel."
                )
            }
        }
    }

    fun restartBotFromProfile() {
        val current = _uiState.value
        val profile = current.peerProfile ?: return
        val chatId = profile.botChatId ?: current.chatId.toLongOrNull() ?: return
        viewModelScope.launch {
            if (profile.isBlocked) {
                telegramRepository.setUserBlocked(profile.userId, false)
            }
            telegramRepository.startBot(chatId, profile.userId, "").onSuccess {
                _uiState.value = _uiState.value.copy(
                    showPeerProfileSheet = false,
                    feedbackBanner = "Restarted ${profile.displayName}."
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    feedbackBanner = err.message ?: "Unable to restart bot."
                )
            }
        }
    }

    fun dismissPeerProfile() {
        _uiState.value = _uiState.value.copy(showPeerProfileSheet = false)
    }

    fun dismissPeerContactBanner() {
        _uiState.value = _uiState.value.copy(isPeerContactBannerDismissed = true)
    }

    fun addPeerAsContact(firstName: String, lastName: String) {
        val current = _uiState.value
        val uid = current.peerProfile?.userId ?: current.chatMeta?.privateUserId ?: return
        val phone = current.peerProfile?.phoneNumber ?: current.peerPhoneNumber.orEmpty()
        viewModelScope.launch {
            telegramRepository.addContact(uid, firstName, lastName, phone).onSuccess {
                val refreshed = telegramRepository.loadPeerProfile(uid).getOrNull()
                _uiState.value = _uiState.value.copy(
                    isPeerContact = true,
                    peerProfile = refreshed ?: _uiState.value.peerProfile?.copy(isContact = true),
                    feedbackBanner = "Added ${firstName.trim()} to Telegram contacts."
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Failed to add contact.")
            }
        }
    }

    fun removePeerFromContacts() {
        val current = _uiState.value
        val uid = current.peerProfile?.userId ?: current.chatMeta?.privateUserId ?: return
        viewModelScope.launch {
            telegramRepository.removeContact(uid).onSuccess {
                val refreshed = telegramRepository.loadPeerProfile(uid).getOrNull()
                _uiState.value = _uiState.value.copy(
                    isPeerContact = false,
                    peerProfile = refreshed ?: _uiState.value.peerProfile?.copy(isContact = false),
                    feedbackBanner = "Removed from Telegram contacts."
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Failed to remove contact.")
            }
        }
    }

    fun toggleBlockPeer() {
        val current = _uiState.value
        val uid = current.peerProfile?.userId ?: current.chatMeta?.privateUserId ?: return
        val currentlyBlocked = if (current.peerProfile?.userId == uid) {
            current.peerProfile.isBlocked
        } else {
            current.isPeerBlocked
        }
        val nextBlocked = !currentlyBlocked
        viewModelScope.launch {
            telegramRepository.setUserBlocked(uid, nextBlocked).onSuccess {
                val refreshed = if (current.showPeerProfileSheet) {
                    telegramRepository.loadPeerProfile(uid).getOrNull()
                } else null
                _uiState.value = _uiState.value.copy(
                    isPeerBlocked = if (uid == current.chatMeta?.privateUserId) nextBlocked else current.isPeerBlocked,
                    peerProfile = refreshed ?: current.peerProfile?.let {
                        if (it.userId == uid) it.copy(isBlocked = nextBlocked) else it
                    },
                    feedbackBanner = if (nextBlocked) "User blocked on Telegram." else "User unblocked on Telegram."
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Failed to update block status.")
            }
        }
    }

    fun blockPeerUser() {
        val uid = _uiState.value.chatMeta?.privateUserId ?: return
        viewModelScope.launch {
            telegramRepository.setUserBlocked(uid, true).onSuccess {
                _uiState.value = _uiState.value.copy(
                    isPeerBlocked = true,
                    feedbackBanner = "User blocked on Telegram."
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Failed to block user.")
            }
        }
    }

    fun startSecretChatWithPeer(onOpenChat: (ChatSummary) -> Unit) {
        val current = _uiState.value
        val uid = current.peerProfile?.userId ?: current.chatMeta?.privateUserId ?: return
        viewModelScope.launch {
            telegramRepository.createSecretChat(uid).onSuccess { chat ->
                _uiState.value = _uiState.value.copy(showPeerProfileSheet = false)
                onOpenChat(chat.toChatSummary())
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Unable to start Secret Chat.")
            }
        }
    }

    fun openGroupInfoSheet() {
        val chatId = _uiState.value.chatId.toLongOrNull() ?: return
        val type = _uiState.value.chatMeta?.chatType
        if (type != ChatType.GROUP && type != ChatType.CHANNEL) return
        _uiState.value = _uiState.value.copy(showGroupInfoSheet = true, isLoadingGroupInfo = true)
        viewModelScope.launch {
            val res = telegramRepository.loadChatGroupInfo(chatId)
            _uiState.value = _uiState.value.copy(
                isLoadingGroupInfo = false,
                groupInfo = res.getOrNull(),
                feedbackBanner = res.exceptionOrNull()?.message
            )
        }
    }

    fun dismissGroupInfoSheet() {
        _uiState.value = _uiState.value.copy(showGroupInfoSheet = false)
    }

    fun updateGroupInfo(newTitle: String, newDescription: String) {
        val chatId = _uiState.value.chatId.toLongOrNull() ?: return
        viewModelScope.launch {
            telegramRepository.updateChatTitleAndDescription(chatId, newTitle, newDescription).onSuccess {
                val refreshed = telegramRepository.loadChatGroupInfo(chatId).getOrNull()
                _uiState.value = _uiState.value.copy(
                    groupInfo = refreshed,
                    feedbackBanner = "Updated chat info on Telegram."
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Unable to update chat info.")
            }
        }
    }

    fun applyMemberAdminAction(userId: Long, action: TdLibAdminAction) {
        val chatId = _uiState.value.chatId.toLongOrNull() ?: return
        viewModelScope.launch {
            telegramRepository.applyMemberAdminAction(chatId, userId, action).onSuccess {
                val refreshed = telegramRepository.loadChatGroupInfo(chatId).getOrNull()
                _uiState.value = _uiState.value.copy(
                    groupInfo = refreshed,
                    feedbackBanner = "Updated member permissions."
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Admin action failed.")
            }
        }
    }

    fun dismissFeedbackBanner() {
        _uiState.value = _uiState.value.copy(feedbackBanner = null)
    }

    fun startBot(parameter: String = "") {
        val current = _uiState.value
        val chatId = current.chatId.toLongOrNull() ?: return
        val botUserId = current.botInfo?.botUserId ?: current.chatMeta?.privateUserId ?: 0L
        viewModelScope.launch {
            val res = if (botUserId > 0L) {
                telegramRepository.startBot(chatId, botUserId, parameter)
            } else {
                telegramRepository.sendTextMessage(chatId, if (parameter.isBlank()) "/start" else "/start $parameter")
            }
            res.onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Unable to start bot.")
            }
        }
    }

    fun sendBotCommand(command: String) {
        val chatId = _uiState.value.chatId.toLongOrNull() ?: return
        val clean = "/" + command.trim().removePrefix("/")
        viewModelScope.launch {
            telegramRepository.sendTextMessage(chatId, clean).onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Unable to send bot command.")
            }
        }
    }

    fun pressInlineButton(
        message: ChatMessage,
        button: MessageInlineButtonUi,
        onOpenChat: (ChatSummary) -> Unit,
        onCopyText: (String) -> Unit
    ) {
        val chatId = _uiState.value.chatId.toLongOrNull() ?: return
        val msgId = message.numericId ?: return
        viewModelScope.launch {
            telegramRepository.pressInlineButton(chatId, msgId, button).onSuccess { outcome ->
                when (outcome) {
                    is InlineButtonOutcome.Banner -> {
                        if (outcome.isAlert) {
                            _uiState.value = _uiState.value.copy(callbackAlertDialog = outcome.message)
                        } else {
                            _uiState.value = _uiState.value.copy(feedbackBanner = outcome.message)
                        }
                    }
                    is InlineButtonOutcome.OpenWebApp -> {
                        _uiState.value = _uiState.value.copy(activeWebApp = outcome.launch)
                    }
                    is InlineButtonOutcome.OpenUrl -> {
                        handleClickedLink(outcome.url, onOpenChat)
                    }
                    is InlineButtonOutcome.InsertText -> {
                        _uiState.value = _uiState.value.copy(composerText = outcome.text)
                    }
                    is InlineButtonOutcome.OpenChat -> {
                        onOpenChat(outcome.chat)
                    }
                    is InlineButtonOutcome.Copied -> {
                        onCopyText(outcome.text)
                        _uiState.value = _uiState.value.copy(feedbackBanner = "Copied: ${outcome.text}")
                    }
                }
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Button action failed.")
            }
        }
    }

    fun pressReplyButton(button: BotReplyButtonUi) {
        val current = _uiState.value
        val chatId = current.chatId.toLongOrNull() ?: return
        if (!button.webAppUrl.isNullOrBlank()) {
            val botUid = current.botInfo?.botUserId ?: current.chatMeta?.privateUserId ?: 0L
            viewModelScope.launch {
                telegramRepository.openBotWebApp(chatId, botUid, button.webAppUrl, button.text).onSuccess {
                    _uiState.value = _uiState.value.copy(activeWebApp = it)
                }.onFailure { err ->
                    _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Unable to launch Mini App.")
                }
            }
            return
        }
        viewModelScope.launch {
            telegramRepository.sendTextMessage(chatId, button.text).onSuccess {
                if (current.replyKeyboard?.isOneTime == true) {
                    _uiState.value = _uiState.value.copy(isReplyKeyboardHidden = true)
                }
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Unable to send button command.")
            }
        }
    }

    fun toggleReplyKeyboardHidden(hidden: Boolean) {
        _uiState.value = _uiState.value.copy(isReplyKeyboardHidden = hidden)
    }

    fun launchBotMenuWebApp() {
        val current = _uiState.value
        val chatId = current.chatId.toLongOrNull() ?: return
        val info = current.botInfo ?: return
        val url = info.menuButtonUrl
        val title = info.menuButtonText ?: current.title
        viewModelScope.launch {
            val result = if (!url.isNullOrBlank()) {
                telegramRepository.openBotWebApp(
                    chatId = chatId,
                    botUserId = info.botUserId,
                    url = url,
                    title = title
                )
            } else {
                telegramRepository.openMainMiniApp(
                    botUserId = info.botUserId,
                    chatId = chatId,
                    title = title
                )
            }
            result.onSuccess {
                _uiState.value = _uiState.value.copy(activeWebApp = it)
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Unable to open Mini App.")
            }
        }
    }

    fun closeWebApp() {
        val active = _uiState.value.activeWebApp
        _uiState.value = _uiState.value.copy(activeWebApp = null)
        if (active != null && active.launchId > 0L) {
            viewModelScope.launch {
                telegramRepository.closeBotWebApp(active.launchId)
            }
        }
    }

    fun sendWebAppData(data: String) {
        val current = _uiState.value
        val clean = data.trim()
        val active = current.activeWebApp
        if (clean.isEmpty()) {
            closeWebApp()
            return
        }
        val chatId = current.chatId.toLongOrNull()
        if (chatId != null) {
            viewModelScope.launch {
                telegramRepository.sendTextMessage(chatId, clean).onSuccess {
                    _uiState.value = _uiState.value.copy(
                        feedbackBanner = "Mini App data sent to ${active?.title ?: current.title}."
                    )
                }.onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        feedbackBanner = err.message ?: "Unable to send Mini App data."
                    )
                }
                closeWebApp()
            }
        } else {
            closeWebApp()
        }
    }

    fun dismissCallbackAlert() {
        _uiState.value = _uiState.value.copy(callbackAlertDialog = null)
    }

    fun votePoll(message: ChatMessage, optionIndex: Int) {
        val chatId = _uiState.value.chatId.toLongOrNull() ?: return
        val msgId = message.numericId ?: return
        viewModelScope.launch {
            telegramRepository.votePoll(chatId, msgId, optionIndex).onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Poll vote failed.")
            }
        }
    }

    fun setTranslationTargetLang(langCode: String) {
        _uiState.value = _uiState.value.copy(translationTargetLang = langCode)
    }

    fun translateMessage(message: ChatMessage) {
        val text = message.text.trim()
        if (text.isEmpty()) return
        val lang = _uiState.value.translationTargetLang
        _uiState.value = _uiState.value.copy(translatingMsgIds = _uiState.value.translatingMsgIds + message.id)
        viewModelScope.launch {
            telegramRepository.translateMessageText(text, lang).onSuccess { translated ->
                _uiState.value = _uiState.value.copy(
                    translatingMsgIds = _uiState.value.translatingMsgIds - message.id,
                    translatedTextsByMsgId = _uiState.value.translatedTextsByMsgId + (message.id to translated)
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    translatingMsgIds = _uiState.value.translatingMsgIds - message.id,
                    feedbackBanner = err.message ?: "Translation failed."
                )
            }
        }
    }

    fun handleClickedLink(rawLink: String, onOpenChat: (ChatSummary) -> Unit) {
        val clean = rawLink.trim()
        if (clean.isEmpty()) return
        if (clean.startsWith("/") && !clean.contains(' ')) {
            sendBotCommand(clean)
            return
        }
        viewModelScope.launch {
            telegramRepository.resolveAndOpenTelegramLink(clean).onSuccess { res ->
                when (res) {
                    is TelegramLinkResolution.OpenChat -> {
                        if (!res.notice.isNullOrBlank()) {
                            _uiState.value = _uiState.value.copy(feedbackBanner = res.notice)
                        }
                        onOpenChat(res.chat)
                    }
                    is TelegramLinkResolution.OpenWebApp -> {
                        _uiState.value = _uiState.value.copy(activeWebApp = res.launch)
                    }
                    is TelegramLinkResolution.OpenExternalUrl -> {
                        _uiState.value = _uiState.value.copy(
                            activeWebApp = TelegramWebAppLaunch(
                                launchId = 0L,
                                url = res.url,
                                title = res.url.removePrefix("https://").removePrefix("http://").substringBefore("/")
                            )
                        )
                    }
                    is TelegramLinkResolution.Notice -> {
                        _uiState.value = _uiState.value.copy(feedbackBanner = res.message)
                    }
                }
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Could not open link: $clean")
            }
        }
    }

    fun toggleGhostRead(enabled: Boolean) {
        telegramRepository.setGhostReadEnabled(enabled)
        _uiState.value = _uiState.value.copy(
            feedbackBanner = if (enabled) {
                "Ghost Read Mode ON: Read receipts are suppressed."
            } else {
                "Ghost Read Mode OFF."
            }
        )
    }

    fun markChatReadNow() {
        val chatId = _uiState.value.chatId.toLongOrNull() ?: return
        viewModelScope.launch {
            telegramRepository.markChatReadNow(chatId).onSuccess {
                _uiState.value = _uiState.value.copy(feedbackBanner = "Marked chat as read on Telegram.")
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Could not mark chat read.")
            }
        }
    }

    fun clearGhostEvents() {
        val chatId = _uiState.value.chatId.toLongOrNull() ?: return
        telegramRepository.clearGhostEvents(chatId)
    }

    fun sendScheduledMessage(delaySeconds: Int) {
        val current = _uiState.value
        val body = current.composerText.trim()
        if (body.isEmpty()) {
            _uiState.value = current.copy(feedbackBanner = "Type a message in the box first to schedule it.")
            return
        }
        val chatId = current.chatId.toLongOrNull() ?: return
        val replyId = current.replyTarget?.numericId?.takeIf { it != 0L }
        val sendAtSec = ((System.currentTimeMillis() / 1000L) + delaySeconds.coerceAtLeast(15)).toInt()
        viewModelScope.launch {
            telegramRepository.sendScheduledTextMessage(chatId, body, sendAtSec, replyId).onSuccess {
                _uiState.value = _uiState.value.copy(
                    composerText = "",
                    replyTarget = null,
                    feedbackBanner = "Message scheduled via Telegram."
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Failed to schedule message.")
            }
        }
    }

    fun createPoll(
        question: String,
        options: List<String>,
        allowsMultiple: Boolean,
        isAnonymous: Boolean
    ) {
        val chatId = _uiState.value.chatId.toLongOrNull() ?: return
        viewModelScope.launch {
            telegramRepository.createPoll(chatId, question, options, allowsMultiple, isAnonymous).onSuccess {
                _uiState.value = _uiState.value.copy(feedbackBanner = "Live poll sent to chat.")
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Failed to create poll.")
            }
        }
    }

    fun startVoiceOrVideoCall(isVideo: Boolean, userIdOverride: Long? = null) {
        val current = _uiState.value
        val targetUserId = userIdOverride ?: current.peerProfile?.userId ?: current.chatMeta?.privateUserId
        if (targetUserId == null || targetUserId <= 0L) {
            _uiState.value = current.copy(feedbackBanner = "Calling is only available in private Telegram chats.")
            return
        }
        viewModelScope.launch {
            telegramRepository.startTelegramCall(userId = targetUserId, isVideo = isVideo)
                .onSuccess {
                    _uiState.value = _uiState.value.copy(showPeerProfileSheet = false, feedbackBanner = null)
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        feedbackBanner = err.message ?: "Unable to start Telegram call."
                    )
                }
        }
    }

    override fun onCleared() {
        super.onCleared()
        liveCollectionJob?.cancel()
        recordingTickerJob?.cancel()
        draftDebounceJob?.cancel()
        voiceAudioHelper.cancelRecording()
        voiceAudioHelper.stopPlayback()
    }

    private data class CombinedChatSnapshot(
        val messages: List<ChatMessage>,
        val chatMeta: TdLibChat?,
        val connState: TdLibConnectionState,
        val forwardTargets: List<ChatSummary>,
        val authState: TdLibAuthState,
        val playback: VoicePlaybackState,
        val botInfo: BotChatInfoUi?,
        val replyKeyboard: BotReplyKeyboardUi?,
        val ghostReadEnabled: Boolean,
        val ghostEvents: List<GhostCapturedEvent>,
        val contactIds: Set<Long>,
        val blockedIds: Set<Long>,
        val peerPostsMap: Map<Long, TdLibProfilePostsUi>,
        val shareableGroupChats: List<ChatSummary>,
        val stickerSets: List<TdLibStickerSetUi>,
        val savedAnimations: List<TdLibAnimationUi>,
        val isLoadingStickersGifs: Boolean
    )
}
