package com.example.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.model.ChatSummary
import com.example.core.model.ChatType
import com.example.core.model.SystemMode
import com.example.core.model.UserProfilePrefs
import com.example.core.security.KeystoreCryptoManager
import com.example.core.security.SecureTokenStore
import com.example.data.black.BlackRepository
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibChat
import com.example.tdlib.TdLibConnectionState
import com.example.tdlib.TdLibEnvironmentReport
import com.example.tdlib.TdLibFileTransfer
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

data class HomeUiState(
    val activeMode: SystemMode = SystemMode.BLACK,
    val searchQuery: String = "",
    val showDemoChats: Boolean = true,
    val recentChats: List<ChatSummary> = emptyList(),
    val totalUnreadCount: Int = 0,
    val tdLibAuthState: TdLibAuthState = TdLibAuthState.Uninitialized,
    val tdLibConnectionState: TdLibConnectionState = TdLibConnectionState.UNKNOWN,
    val tdLibReport: TdLibEnvironmentReport? = null,
    val blackUsername: String? = null,
    val blackWsConnected: Boolean = false,
    val blackBaseUrl: String = "",
    val activeUploadCount: Int = 0,
    val queuedUploadCount: Int = 0,
    val isNetworkOnline: Boolean = true,
    val isKeystoreReady: Boolean = false,
    val userProfile: UserProfilePrefs = UserProfilePrefs()
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val telegramRepository: TelegramRepository,
    private val blackRepository: BlackRepository,
    private val tokenStore: SecureTokenStore,
    private val uploadEngine: UploadEngine,
    private val keystoreCryptoManager: KeystoreCryptoManager
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val showDemoChats = MutableStateFlow(true)

    val uiState: StateFlow<HomeUiState> = combine<Any?, HomeUiState>(
        tokenStore.activeModeFlow,
        searchQuery,
        showDemoChats,
        blackRepository.cachedChatsFlow,
        telegramRepository.chats,
        telegramRepository.authState,
        telegramRepository.connectionState,
        telegramRepository.environmentReport,
        telegramRepository.fileTransfers,
        blackRepository.activeUsernameFlow,
        blackRepository.wsConnectedFlow,
        blackRepository.baseUrlFlow,
        uploadEngine.uploadsFlow,
        uploadEngine.isNetworkAvailable,
        tokenStore.userProfilePrefsFlow
    ) { values ->
        val activeMode = values[0] as SystemMode
        val query = values[1] as String
        val includeDemo = values[2] as Boolean
        @Suppress("UNCHECKED_CAST")
        val blackCached = values[3] as List<ChatSummary>
        @Suppress("UNCHECKED_CAST")
        val tdChats = values[4] as List<TdLibChat>
        val tdState = values[5] as TdLibAuthState
        val tdConn = values[6] as TdLibConnectionState
        val tdReport = values[7] as TdLibEnvironmentReport
        @Suppress("UNCHECKED_CAST")
        val tdTransfers = values[8] as List<TdLibFileTransfer>
        val username = values[9] as String?
        val wsConnected = values[10] as Boolean
        val baseUrl = values[11] as String
        @Suppress("UNCHECKED_CAST")
        val uploads = values[12] as List<UploadTaskUi>
        val networkOnline = values[13] as Boolean
        val profile = values[14] as UserProfilePrefs

        val liveTelegramChats = if (tdState is TdLibAuthState.Ready) {
            tdChats.take(15).map { it.toChatSummary() }
        } else emptyList()

        val combinedChats = buildList {
            addAll(liveTelegramChats)
            addAll(blackCached)
            if (includeDemo) {
                addAll(demoRecentChats())
            }
        }

        val filteredChats = combinedChats.filter { chat ->
            val matchesQuery = query.isBlank() ||
                chat.title.contains(query, ignoreCase = true) ||
                chat.lastMessagePreview.contains(query, ignoreCase = true) ||
                chat.handleOrSubtitle.contains(query, ignoreCase = true)
            matchesQuery
        }.sortedByDescending { it.mode == activeMode }

        val activeTdCount = tdTransfers.count { it.isActive }

        HomeUiState(
            activeMode = activeMode,
            searchQuery = query,
            showDemoChats = includeDemo,
            recentChats = filteredChats,
            totalUnreadCount = combinedChats.sumOf { it.unreadCount },
            tdLibAuthState = tdState,
            tdLibConnectionState = tdConn,
            tdLibReport = tdReport,
            blackUsername = username,
            blackWsConnected = wsConnected,
            blackBaseUrl = baseUrl,
            activeUploadCount = uploads.count { it.state == UploadState.UPLOADING } + activeTdCount,
            queuedUploadCount = uploads.count { it.state == UploadState.QUEUED || it.state == UploadState.PAUSED },
            isNetworkOnline = networkOnline,
            isKeystoreReady = keystoreCryptoManager.isKeystoreReady(),
            userProfile = profile
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(isKeystoreReady = keystoreCryptoManager.isKeystoreReady())
    )

    init {
        viewModelScope.launch {
            telegramRepository.initializeClient()
        }
    }

    fun selectActiveMode(mode: SystemMode) {
        viewModelScope.launch {
            tokenStore.setActiveMode(mode)
        }
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun toggleDemoChats(enabled: Boolean) {
        showDemoChats.value = enabled
    }

    companion object {
        fun demoRecentChats(): List<ChatSummary> = listOf(
            ChatSummary(
                id = "demo_blk_yeasin",
                mode = SystemMode.BLACK,
                title = "Yeasin Ali [DEMO]",
                handleOrSubtitle = "@yeasin_ali · BLACK Direct",
                chatType = ChatType.PRIVATE,
                lastMessagePreview = "Demo preview: WebSocket & chunked media layout ready for Stage 2 inspection.",
                timestampLabel = "DEMO · 10:42",
                unreadCount = 2,
                isPinned = true,
                isPreviewData = true
            ),
            ChatSummary(
                id = "demo_tg_eng",
                mode = SystemMode.TELEGRAM,
                title = "Yeasin XYZ Engineering [DEMO]",
                handleOrSubtitle = "@yeasin_ali_tg · Telegram Group",
                chatType = ChatType.GROUP,
                lastMessagePreview = "Demo preview: TDLib MTProto requires libtdjni.so + API credentials.",
                timestampLabel = "DEMO · 09:18",
                unreadCount = 4,
                isPinned = true,
                isPreviewData = true
            ),
            ChatSummary(
                id = "demo_blk_core",
                mode = SystemMode.BLACK,
                title = "BLACK Core Updates [DEMO]",
                handleOrSubtitle = "BLACK Channel · Announcements",
                chatType = ChatType.CHANNEL,
                lastMessagePreview = "Demo preview: Keystore AES-256-GCM token vault initialized.",
                timestampLabel = "DEMO · Yesterday",
                unreadCount = 1,
                isPreviewData = true
            ),
            ChatSummary(
                id = "demo_tg_tdlib",
                mode = SystemMode.TELEGRAM,
                title = "TDLib Protocol Feed [DEMO]",
                handleOrSubtitle = "Telegram Channel · MTProto",
                chatType = ChatType.CHANNEL,
                lastMessagePreview = "Demo preview: Official user-client architecture without Bot API shortcuts.",
                timestampLabel = "DEMO · Yesterday",
                unreadCount = 0,
                isPreviewData = true
            )
        )
    }
}
