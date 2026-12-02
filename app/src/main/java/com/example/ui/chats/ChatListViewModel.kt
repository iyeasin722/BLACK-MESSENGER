package com.example.ui.chats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.model.ChatSummary
import com.example.core.model.ChatType
import com.example.core.model.SystemMode
import com.example.core.model.UserProfilePrefs
import com.example.core.security.SecureTokenStore
import com.example.data.black.BlackRepository
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibChat
import com.example.tdlib.TdLibConnectionState
import com.example.tdlib.TelegramRepository
import com.example.upload.UploadEngine
import com.example.upload.UploadState
import com.example.upload.UploadTaskUi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ChatListUiState(
    val mode: SystemMode = SystemMode.BLACK,
    val searchQuery: String = "",
    val selectedFilter: ChatType? = null,
    val showDemoChats: Boolean = true,
    val chats: List<ChatSummary> = emptyList(),
    val isConnected: Boolean = false,
    val connectionSummary: String = "",
    val accountTitle: String = "",
    val accountSubtitle: String = "",
    val activeUploadCount: Int = 0,
    val isRefreshing: Boolean = false,
    val statusError: String? = null,
    val userProfile: UserProfilePrefs = UserProfilePrefs()
)

@HiltViewModel
class ChatListViewModel @Inject constructor(
    private val blackRepository: BlackRepository,
    private val telegramRepository: TelegramRepository,
    private val uploadEngine: UploadEngine,
    private val tokenStore: SecureTokenStore
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow<ChatType?>(null)
    private val demoToggle = MutableStateFlow(true)
    private val isRefreshing = MutableStateFlow(false)
    private val statusError = MutableStateFlow<String?>(null)

    fun uiStateFor(mode: SystemMode): StateFlow<ChatListUiState> = combine<Any?, ChatListUiState>(
        searchQuery,
        selectedFilter,
        demoToggle,
        blackRepository.cachedChatsFlow,
        blackRepository.activeUsernameFlow,
        blackRepository.wsConnectedFlow,
        blackRepository.baseUrlFlow,
        telegramRepository.authState,
        telegramRepository.connectionState,
        telegramRepository.chats,
        uploadEngine.uploadsFlow,
        isRefreshing,
        statusError,
        tokenStore.userProfilePrefsFlow
    ) { values ->
        val query = values[0] as String
        val filter = values[1] as ChatType?
        val demoOn = values[2] as Boolean
        @Suppress("UNCHECKED_CAST")
        val blackCached = values[3] as List<ChatSummary>
        val blackUser = values[4] as String?
        val blackWs = values[5] as Boolean
        val blackBaseUrl = values[6] as String
        val tdState = values[7] as TdLibAuthState
        val tdConn = values[8] as TdLibConnectionState
        @Suppress("UNCHECKED_CAST")
        val tdChats = values[9] as List<TdLibChat>
        @Suppress("UNCHECKED_CAST")
        val uploads = values[10] as List<UploadTaskUi>
        val refreshing = values[11] as Boolean
        val error = values[12] as String?
        val profile = values[13] as UserProfilePrefs

        val baseList = when (mode) {
            SystemMode.BLACK -> {
                if (blackCached.isNotEmpty()) blackCached
                else if (demoOn) sampleDemoChats(SystemMode.BLACK)
                else emptyList()
            }
            SystemMode.TELEGRAM -> {
                if (tdState is TdLibAuthState.Ready) tdChats.map { it.toChatSummary() }
                else if (demoOn) sampleDemoChats(SystemMode.TELEGRAM)
                else emptyList()
            }
        }

        val filtered = baseList.filter { chat ->
            val matchesFilter = filter == null || chat.chatType == filter
            val matchesQuery = query.isBlank() ||
                chat.title.contains(query, ignoreCase = true) ||
                chat.lastMessagePreview.contains(query, ignoreCase = true) ||
                chat.handleOrSubtitle.contains(query, ignoreCase = true)
            matchesFilter && matchesQuery
        }

        val (connected, summary, accTitle, accSub) = when (mode) {
            SystemMode.BLACK -> {
                val ok = blackUser != null
                val desc = if (ok) {
                    "Authenticated as @$blackUser · WebSocket ${if (blackWs) "Connected" else "Standby"}"
                } else {
                    "BLACK Mode signed out. Sign in or register an independent BLACK account on $blackBaseUrl."
                }
                val title = blackUser?.let { "${profile.displayName} (@$it)" } ?: "${profile.displayName} (Signed Out)"
                val sub = if (ok) "$blackBaseUrl · WSS ${if (blackWs) "Live" else "Standby"}" else "Configure BLACK server account"
                Tuple4(ok, desc, title, sub)
            }
            SystemMode.TELEGRAM -> {
                val ok = tdState is TdLibAuthState.Ready && tdConn == TdLibConnectionState.READY
                val desc = when (tdState) {
                    is TdLibAuthState.EnvironmentIncomplete -> tdState.detail
                    is TdLibAuthState.Ready -> "${tdConn.label} · Signed in as ${tdState.userDisplayName} (${tdState.phoneMasked})"
                    is TdLibAuthState.WaitCode -> "Awaiting OTP code sent to ${tdState.phoneNumberMasked} via ${tdState.deliveryMethod}."
                    is TdLibAuthState.WaitPassword -> "Awaiting Telegram two-step verification password."
                    is TdLibAuthState.WaitRegistration -> "Complete Telegram registration (first & last name)."
                    is TdLibAuthState.Error -> tdState.message
                    else -> "${tdConn.label} · Sign in with your phone number via official TDLib MTProto."
                }
                val title = when (tdState) {
                    is TdLibAuthState.Ready -> tdState.username?.let { "${tdState.userDisplayName} (@$it)" } ?: tdState.userDisplayName
                    is TdLibAuthState.WaitCode -> "Awaiting OTP (${tdState.phoneNumberMasked})"
                    is TdLibAuthState.WaitPassword -> "Awaiting 2FA Password"
                    is TdLibAuthState.WaitRegistration -> "Complete Registration"
                    is TdLibAuthState.EnvironmentIncomplete -> "Telegram Account · API Keys Needed"
                    else -> "Telegram Account · Signed Out"
                }
                val sub = if (tdState is TdLibAuthState.Ready) {
                    "Official TDLib MTProto · ${tdConn.label}"
                } else {
                    "Never uses Bot API or fake logins"
                }
                Tuple4(ok, desc, title, sub)
            }
        }

        val liveTdUploadCount = telegramRepository.fileTransfers.value.count { it.isActive }
        val roomUploadCount = uploads.count { it.state == UploadState.UPLOADING || it.state == UploadState.QUEUED }

        ChatListUiState(
            mode = mode,
            searchQuery = query,
            selectedFilter = filter,
            showDemoChats = demoOn,
            chats = filtered,
            isConnected = connected,
            connectionSummary = summary,
            accountTitle = accTitle,
            accountSubtitle = accSub,
            activeUploadCount = roomUploadCount + liveTdUploadCount,
            isRefreshing = refreshing,
            statusError = error,
            userProfile = profile
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ChatListUiState(mode = mode)
    )

    fun updateSearchQuery(q: String) {
        searchQuery.value = q
    }

    fun selectFilter(type: ChatType?) {
        selectedFilter.value = type
    }

    fun toggleDemoChats(enabled: Boolean) {
        demoToggle.value = enabled
    }

    fun refreshChats(mode: SystemMode) {
        viewModelScope.launch {
            isRefreshing.value = true
            statusError.value = null
            val res = when (mode) {
                SystemMode.BLACK -> blackRepository.refreshConversations()
                SystemMode.TELEGRAM -> telegramRepository.refreshChats()
            }
            res.onFailure { statusError.value = it.message }
            isRefreshing.value = false
        }
    }

    private data class Tuple4<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    companion object {
        fun sampleDemoChats(mode: SystemMode): List<ChatSummary> = when (mode) {
            SystemMode.TELEGRAM -> listOf(
                ChatSummary(
                    id = "demo_tg_1",
                    mode = SystemMode.TELEGRAM,
                    title = "Yeasin XYZ Engineering [DEMO]",
                    handleOrSubtitle = "@yeasin_ali_demo · Group",
                    chatType = ChatType.GROUP,
                    lastMessagePreview = "Demo UI preview — configure api_id/api_hash and authenticate via TDLib MTProto for real chats.",
                    timestampLabel = "DEMO · 11:20",
                    unreadCount = 3,
                    isPinned = true,
                    isPreviewData = true
                ),
                ChatSummary(
                    id = "demo_tg_2",
                    mode = SystemMode.TELEGRAM,
                    title = "TDLib Release Notes [DEMO]",
                    handleOrSubtitle = "Channel · Sample",
                    chatType = ChatType.CHANNEL,
                    lastMessagePreview = "Demo placeholder item for inspecting Telegram Mode channel UI.",
                    timestampLabel = "DEMO · 09:05",
                    unreadCount = 1,
                    isPreviewData = true
                ),
                ChatSummary(
                    id = "demo_tg_3",
                    mode = SystemMode.TELEGRAM,
                    title = "Amina Rahman [DEMO]",
                    handleOrSubtitle = "+880 1XXX-XXXXXX · Private",
                    chatType = ChatType.PRIVATE,
                    lastMessagePreview = "Demo private thread with voice & media card examples.",
                    timestampLabel = "DEMO · Yesterday",
                    unreadCount = 0,
                    isPreviewData = true
                )
            )
            SystemMode.BLACK -> listOf(
                ChatSummary(
                    id = "demo_blk_1",
                    mode = SystemMode.BLACK,
                    title = "Yeasin Ali [DEMO]",
                    handleOrSubtitle = "@yeasin_ali · Direct",
                    chatType = ChatType.PRIVATE,
                    lastMessagePreview = "Demo UI preview — sign in to BLACK Node.js backend for live WebSocket messages.",
                    timestampLabel = "DEMO · 10:42",
                    unreadCount = 2,
                    isPinned = true,
                    isPreviewData = true
                ),
                ChatSummary(
                    id = "demo_blk_2",
                    mode = SystemMode.BLACK,
                    title = "BLACK Core Architecture [DEMO]",
                    handleOrSubtitle = "BLACK Group · 12 members",
                    chatType = ChatType.GROUP,
                    lastMessagePreview = "Demo group chat: PostgreSQL + WSS chunked media sync.",
                    timestampLabel = "DEMO · 08:30",
                    unreadCount = 5,
                    isPreviewData = true
                ),
                ChatSummary(
                    id = "demo_blk_3",
                    mode = SystemMode.BLACK,
                    title = "BLACK Security Bulletins [DEMO]",
                    handleOrSubtitle = "BLACK Channel · Public",
                    chatType = ChatType.CHANNEL,
                    lastMessagePreview = "Resumable multipart upload pipeline verified locally.",
                    timestampLabel = "DEMO · Yesterday",
                    unreadCount = 0,
                    isPreviewData = true
                )
            )
        }
    }
}
