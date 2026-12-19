package com.example.ui.chats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.model.ChatSummary
import com.example.core.model.ChatType
import com.example.core.model.UserProfilePrefs
import com.example.core.security.SecureTokenStore
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibChat
import com.example.tdlib.TdLibConnectionState
import com.example.tdlib.TelegramRepository
import com.example.ui.home.ChatFeedFilter
import com.example.upload.UploadEngine
import com.example.upload.UploadState
import com.example.upload.UploadTaskUi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ChatListUiState(
    val searchQuery: String = "",
    val selectedFilter: ChatFeedFilter = ChatFeedFilter.ALL,
    val chats: List<ChatSummary> = emptyList(),
    val publicResults: List<ChatSummary> = emptyList(),
    val isSearchingPublic: Boolean = false,
    val isConnected: Boolean = false,
    val connectionSummary: String = "",
    val accountTitle: String = "",
    val activeUploadCount: Int = 0,
    val isRefreshing: Boolean = false,
    val statusError: String? = null,
    val userProfile: UserProfilePrefs = UserProfilePrefs()
)

@HiltViewModel
class ChatListViewModel @Inject constructor(
    private val telegramRepository: TelegramRepository,
    private val uploadEngine: UploadEngine,
    private val tokenStore: SecureTokenStore
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(ChatFeedFilter.ALL)
    private val publicResults = MutableStateFlow<List<ChatSummary>>(emptyList())
    private val isSearchingPublic = MutableStateFlow(false)
    private val isRefreshing = MutableStateFlow(false)
    private val statusError = MutableStateFlow<String?>(null)
    private var publicSearchJob: Job? = null

    val uiState: StateFlow<ChatListUiState> = combine<Any?, ChatListUiState>(
        searchQuery,
        selectedFilter,
        telegramRepository.authState,
        telegramRepository.connectionState,
        telegramRepository.chats,
        uploadEngine.uploadsFlow,
        isRefreshing,
        statusError,
        tokenStore.userProfilePrefsFlow,
        publicResults,
        isSearchingPublic
    ) { values ->
        val query = values[0] as String
        val filter = values[1] as ChatFeedFilter
        val tdState = values[2] as TdLibAuthState
        val tdConn = values[3] as TdLibConnectionState
        @Suppress("UNCHECKED_CAST")
        val tdChats = values[4] as List<TdLibChat>
        @Suppress("UNCHECKED_CAST")
        val uploads = values[5] as List<UploadTaskUi>
        val refreshing = values[6] as Boolean
        val error = values[7] as String?
        val profile = values[8] as UserProfilePrefs
        @Suppress("UNCHECKED_CAST")
        val pubResults = values[9] as List<ChatSummary>
        val searchingPub = values[10] as Boolean

        val baseList = if (tdState is TdLibAuthState.Ready || tdChats.isNotEmpty()) {
            tdChats.map { it.toChatSummary() }
        } else {
            emptyList()
        }

        val filtered = baseList.filter { chat ->
            val matchesFilter = when (filter) {
                ChatFeedFilter.ALL -> !chat.isArchived
                ChatFeedFilter.PRIVATE -> !chat.isArchived && chat.chatType == ChatType.PRIVATE
                ChatFeedFilter.GROUP -> !chat.isArchived && chat.chatType == ChatType.GROUP
                ChatFeedFilter.CHANNEL -> !chat.isArchived && chat.chatType == ChatType.CHANNEL
                ChatFeedFilter.BOT -> !chat.isArchived && (chat.chatType == ChatType.BOT || chat.isBot)
                ChatFeedFilter.SECRET -> !chat.isArchived && (chat.chatType == ChatType.SECRET || chat.isSecret)
                ChatFeedFilter.ARCHIVED -> chat.isArchived
                ChatFeedFilter.UNREAD -> !chat.isArchived && chat.unreadCount > 0
            }
            val matchesQuery = query.isBlank() ||
                chat.title.contains(query, ignoreCase = true) ||
                chat.lastMessagePreview.contains(query, ignoreCase = true) ||
                chat.handleOrSubtitle.contains(query, ignoreCase = true)
            matchesFilter && matchesQuery
        }

        val ok = tdState is TdLibAuthState.Ready && tdConn == TdLibConnectionState.READY
        val desc = when (tdState) {
            is TdLibAuthState.EnvironmentIncomplete -> tdState.detail
            is TdLibAuthState.Ready -> "${tdConn.label} · Signed in as ${tdState.userDisplayName} (${tdState.phoneMasked})"
            is TdLibAuthState.WaitCode -> tdState.deliveryInstruction.ifBlank {
                "Awaiting verification code for ${tdState.phoneNumberMasked} via ${tdState.deliveryMethod}."
            }
            is TdLibAuthState.WaitEmailAddress -> "Enter your email address to protect your Telegram account."
            is TdLibAuthState.WaitEmailCode -> "Enter email verification code sent to ${tdState.emailPattern.ifBlank { "your email" }}."
            is TdLibAuthState.WaitPassword -> "Awaiting Telegram two-step verification password."
            is TdLibAuthState.WaitRegistration -> "Complete Telegram registration (first & last name)."
            is TdLibAuthState.Error -> tdState.message
            else -> "${tdConn.label} · Sign in with your phone number via official TDLib MTProto."
        }
        val title = when (tdState) {
            is TdLibAuthState.Ready -> tdState.username?.let { "${tdState.userDisplayName} (@$it)" } ?: tdState.userDisplayName
            is TdLibAuthState.WaitCode -> "Awaiting OTP (${tdState.phoneNumberMasked})"
            is TdLibAuthState.WaitEmailAddress -> "Email Required"
            is TdLibAuthState.WaitEmailCode -> "Verify Email Code"
            is TdLibAuthState.WaitPassword -> "Awaiting 2FA Password"
            is TdLibAuthState.WaitRegistration -> "Complete Registration"
            is TdLibAuthState.EnvironmentIncomplete -> "Telegram API Keys Required"
            else -> "Telegram Account · Signed Out"
        }

        val liveTdUploadCount = telegramRepository.fileTransfers.value.count { it.isActive }
        val roomUploadCount = uploads.count { it.state == UploadState.UPLOADING || it.state == UploadState.QUEUED }

        ChatListUiState(
            searchQuery = query,
            selectedFilter = filter,
            chats = filtered,
            publicResults = pubResults.filterNot { pub -> baseList.any { it.id == pub.id } },
            isSearchingPublic = searchingPub,
            isConnected = ok,
            connectionSummary = desc,
            accountTitle = title,
            activeUploadCount = roomUploadCount + liveTdUploadCount,
            isRefreshing = refreshing,
            statusError = error,
            userProfile = profile
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ChatListUiState()
    )

    fun updateSearchQuery(q: String) {
        searchQuery.value = q
        publicSearchJob?.cancel()
        val cleaned = q.trim().removePrefix("@")
        if (cleaned.length < 3 || telegramRepository.authState.value !is TdLibAuthState.Ready) {
            publicResults.value = emptyList()
            isSearchingPublic.value = false
            return
        }
        publicSearchJob = viewModelScope.launch {
            isSearchingPublic.value = true
            delay(320L)
            telegramRepository.searchPublicChats(q)
                .onSuccess { results -> publicResults.value = results.map { it.toChatSummary() } }
                .onFailure { publicResults.value = emptyList() }
            isSearchingPublic.value = false
        }
    }

    fun selectFilter(filter: ChatFeedFilter) {
        selectedFilter.value = filter
    }

    fun refreshChats() {
        viewModelScope.launch {
            isRefreshing.value = true
            statusError.value = null
            telegramRepository.refreshChats().onFailure {
                statusError.value = it.message
            }
            isRefreshing.value = false
        }
    }

    fun toggleChatPinned(chat: ChatSummary) {
        val id = chat.id.toLongOrNull() ?: return
        viewModelScope.launch {
            telegramRepository.toggleChatPinned(id, chat.isPinned).onFailure {
                statusError.value = it.message
            }
        }
    }

    fun toggleChatArchived(chat: ChatSummary) {
        val id = chat.id.toLongOrNull() ?: return
        viewModelScope.launch {
            telegramRepository.setChatArchived(id, !chat.isArchived).onFailure {
                statusError.value = it.message
            }
        }
    }

    fun toggleChatMuted(chat: ChatSummary) {
        val id = chat.id.toLongOrNull() ?: return
        viewModelScope.launch {
            telegramRepository.setChatMuted(id, !chat.isMuted).onFailure {
                statusError.value = it.message
            }
        }
    }

    fun toggleChatMarkedUnread(chat: ChatSummary) {
        val id = chat.id.toLongOrNull() ?: return
        val markAsUnread = chat.unreadCount == 0
        viewModelScope.launch {
            telegramRepository.toggleChatMarkedUnread(id, markAsUnread).onFailure {
                statusError.value = it.message
            }
        }
    }

    fun leaveChat(chat: ChatSummary) {
        val id = chat.id.toLongOrNull() ?: return
        viewModelScope.launch {
            telegramRepository.leaveChat(id).onFailure {
                statusError.value = it.message
            }
        }
    }

    fun dismissError() {
        statusError.value = null
    }
}
