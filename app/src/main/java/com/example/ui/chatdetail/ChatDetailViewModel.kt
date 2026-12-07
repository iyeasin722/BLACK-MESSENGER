package com.example.ui.chatdetail

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.model.AttachmentKind
import com.example.core.model.ChatMessage
import com.example.core.model.ChatSummary
import com.example.core.model.ChatType
import com.example.tdlib.RecordedVoiceClip
import com.example.tdlib.TdLibAdminAction
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibChat
import com.example.tdlib.TdLibChatGroupInfo
import com.example.tdlib.TdLibConnectionState
import com.example.tdlib.TdLibTransferDirection
import com.example.tdlib.TelegramRepository
import com.example.tdlib.VoiceAudioHelper
import com.example.tdlib.VoicePlaybackState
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
    val peerUsername: String? = null
)

@HiltViewModel
class ChatDetailViewModel @Inject constructor(
    private val telegramRepository: TelegramRepository,
    private val uploadEngine: UploadEngine,
    private val voiceAudioHelper: VoiceAudioHelper
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatDetailUiState())
    val uiState: StateFlow<ChatDetailUiState> = _uiState.asStateFlow()

    private var liveCollectionJob: Job? = null
    private var recordingTickerJob: Job? = null
    private var searchJob: Job? = null
    private var activeTelegramChatId: Long? = null

    fun loadChat(chatId: String, title: String) {
        liveCollectionJob?.cancel()
        liveCollectionJob = null

        val tgChatId = chatId.toLongOrNull()
        val previousTgChatId = activeTelegramChatId
        if (previousTgChatId != null && previousTgChatId != tgChatId) {
            viewModelScope.launch { telegramRepository.closeChat(previousTgChatId) }
            activeTelegramChatId = null
        }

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

            combine(
                telegramRepository.messagesForChat(tgChatId),
                telegramRepository.connectionState,
                telegramRepository.chats,
                telegramRepository.authState,
                voiceAudioHelper.playbackState
            ) { tgMessages, connState, allChats, authState, playback ->
                val mappedMessages = tgMessages.map { it.toChatMessage() }
                val chatMeta = allChats.firstOrNull { it.id == tgChatId }
                val targets = allChats.filter { it.id != tgChatId && !it.isSecret }.map { it.toChatSummary() }
                CombinedChatSnapshot(mappedMessages, chatMeta, connState, targets, authState, playback)
            }.collect { snap ->
                val current = _uiState.value
                val nextLoadState = when {
                    snap.messages.isNotEmpty() -> ChatDetailLoadState.Content
                    snap.authState !is TdLibAuthState.Ready -> ChatDetailLoadState.Empty
                    current.loadState is ChatDetailLoadState.Error -> current.loadState
                    else -> ChatDetailLoadState.Empty
                }
                val pinned = snap.messages.lastOrNull { it.isPinned }
                val peerTarget = snap.chatMeta?.privateUserId?.let { telegramRepository.getPeerCallTarget(it) }
                _uiState.value = current.copy(
                    title = snap.chatMeta?.title?.ifBlank { current.title } ?: current.title,
                    chatMeta = snap.chatMeta,
                    loadState = nextLoadState,
                    messages = snap.messages,
                    pinnedMessage = pinned,
                    tdLibConnectionState = snap.connState,
                    isTelegramReady = snap.authState is TdLibAuthState.Ready,
                    forwardTargetChats = snap.forwardTargets,
                    playbackState = snap.playback,
                    canLoadOlder = snap.messages.isNotEmpty() && snap.authState is TdLibAuthState.Ready,
                    peerPhoneNumber = peerTarget?.phoneNumber?.takeIf { it.isNotBlank() },
                    peerUsername = peerTarget?.username?.takeIf { it.isNotBlank() }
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
        _uiState.value = _uiState.value.copy(composerText = text)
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
        val res = voiceAudioHelper.startRecording()
        res.onSuccess {
            recordingTickerJob?.cancel()
            _uiState.value = _uiState.value.copy(isRecordingVoice = true, recordingSeconds = 0, feedbackBanner = null)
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

        val replyId = current.replyTarget?.numericId?.takeIf { it != 0L }
        viewModelScope.launch {
            val res = telegramRepository.sendTextMessage(tgChatId, body, replyId)
            res.onSuccess {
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

    fun blockPeerUser() {
        val uid = _uiState.value.chatMeta?.privateUserId ?: return
        viewModelScope.launch {
            telegramRepository.setUserBlocked(uid, true).onSuccess {
                _uiState.value = _uiState.value.copy(feedbackBanner = "User blocked on Telegram.")
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(feedbackBanner = err.message ?: "Failed to block user.")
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

    override fun onCleared() {
        super.onCleared()
        liveCollectionJob?.cancel()
        recordingTickerJob?.cancel()
        voiceAudioHelper.cancelRecording()
        voiceAudioHelper.stopPlayback()
    }

    private data class CombinedChatSnapshot(
        val messages: List<ChatMessage>,
        val chatMeta: TdLibChat?,
        val connState: TdLibConnectionState,
        val forwardTargets: List<ChatSummary>,
        val authState: TdLibAuthState,
        val playback: VoicePlaybackState
    )
}
