package com.example.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.model.ChatSummary
import com.example.core.model.ChatType
import com.example.core.model.UserProfilePrefs
import com.example.core.security.KeystoreCryptoManager
import com.example.core.security.SecureTokenStore
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibChat
import com.example.tdlib.TdLibChatFolderUi
import com.example.tdlib.TdLibChatStoryCircleUi
import com.example.tdlib.TdLibConnectionState
import com.example.tdlib.TdLibEnvironmentReport
import com.example.tdlib.TdLibFileTransfer
import com.example.tdlib.TelegramLinkResolution
import com.example.tdlib.TelegramRepository
import com.example.tdlib.TelegramWebAppLaunch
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

enum class ChatFeedFilter(val label: String) {
    ALL("All"),
    PRIVATE("Private"),
    GROUP("Groups"),
    CHANNEL("Channels"),
    BOT("Bots"),
    SECRET("Secret"),
    ARCHIVED("Archived"),
    UNREAD("Unread")
}

data class HomeUiState(
    val searchQuery: String = "",
    val selectedMode: HomeWorkspaceMode = HomeWorkspaceMode.ALL,
    val selectedFilter: ChatFeedFilter = ChatFeedFilter.ALL,
    val recentChats: List<ChatSummary> = emptyList(),
    val secretChats: List<ChatSummary> = emptyList(),
    val secretChatCount: Int = 0,
    val publicSearchResults: List<ChatSummary> = emptyList(),
    val isSearchingPublic: Boolean = false,
    val totalUnreadCount: Int = 0,
    val tdLibAuthState: TdLibAuthState = TdLibAuthState.Uninitialized,
    val tdLibConnectionState: TdLibConnectionState = TdLibConnectionState.UNKNOWN,
    val tdLibReport: TdLibEnvironmentReport? = null,
    val activeUploadCount: Int = 0,
    val queuedUploadCount: Int = 0,
    val isNetworkOnline: Boolean = true,
    val isKeystoreReady: Boolean = false,
    val isRefreshing: Boolean = false,
    val actionBanner: String? = null,
    val userProfile: UserProfilePrefs = UserProfilePrefs(),
    val activeWebApp: TelegramWebAppLaunch? = null,
    val chatFolders: List<TdLibChatFolderUi> = emptyList(),
    val selectedFolderId: Int? = null,
    val activeStoryCircles: List<TdLibChatStoryCircleUi> = emptyList()
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val telegramRepository: TelegramRepository,
    private val tokenStore: SecureTokenStore,
    private val uploadEngine: UploadEngine,
    private val keystoreCryptoManager: KeystoreCryptoManager
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedMode = MutableStateFlow(HomeWorkspaceMode.ALL)
    private val selectedFilter = MutableStateFlow(ChatFeedFilter.ALL)
    private val selectedFolderId = MutableStateFlow<Int?>(null)
    private val publicResults = MutableStateFlow<List<ChatSummary>>(emptyList())
    private val isSearchingPublic = MutableStateFlow(false)
    private val isRefreshing = MutableStateFlow(false)
    private val actionBanner = MutableStateFlow<String?>(null)
    private val activeWebApp = MutableStateFlow<TelegramWebAppLaunch?>(null)
    private var publicSearchJob: Job? = null

    val uiState: StateFlow<HomeUiState> = combine<Any?, HomeUiState>(
        searchQuery,
        selectedFilter,
        telegramRepository.chats,
        telegramRepository.authState,
        telegramRepository.connectionState,
        telegramRepository.environmentReport,
        telegramRepository.fileTransfers,
        uploadEngine.uploadsFlow,
        uploadEngine.isNetworkAvailable,
        tokenStore.userProfilePrefsFlow,
        publicResults,
        isSearchingPublic,
        isRefreshing,
        actionBanner,
        activeWebApp,
        telegramRepository.chatFolders,
        telegramRepository.folderChatIds,
        selectedFolderId,
        telegramRepository.activeStoryCircles
    ) { values ->
        val query = values[0] as String
        val filter = values[1] as ChatFeedFilter
        @Suppress("UNCHECKED_CAST")
        val tdChats = values[2] as List<TdLibChat>
        val tdState = values[3] as TdLibAuthState
        val tdConn = values[4] as TdLibConnectionState
        val tdReport = values[5] as TdLibEnvironmentReport
        @Suppress("UNCHECKED_CAST")
        val tdTransfers = values[6] as List<TdLibFileTransfer>
        @Suppress("UNCHECKED_CAST")
        val uploads = values[7] as List<UploadTaskUi>
        val networkOnline = values[8] as Boolean
        val profile = values[9] as UserProfilePrefs
        @Suppress("UNCHECKED_CAST")
        val publicChats = values[10] as List<ChatSummary>
        val searchingPub = values[11] as Boolean
        val refreshing = values[12] as Boolean
        val banner = values[13] as String?
        val webApp = values[14] as TelegramWebAppLaunch?
        @Suppress("UNCHECKED_CAST")
        val folders = values[15] as List<TdLibChatFolderUi>
        @Suppress("UNCHECKED_CAST")
        val folderChatIdsMap = values[16] as Map<Int, Set<Long>>
        val folderId = values[17] as Int?
        @Suppress("UNCHECKED_CAST")
        val storyCircles = values[18] as List<TdLibChatStoryCircleUi>

        val allChats = if (tdState is TdLibAuthState.Ready || tdChats.isNotEmpty()) {
            tdChats.map { it.toChatSummary() }
        } else {
            emptyList()
        }

        val filteredChats = allChats.filter { chat ->
            val matchesFilter = if (folderId != null) {
                val numericId = chat.id.toLongOrNull()
                folderId in chat.folderIds || (numericId != null && folderChatIdsMap[folderId]?.contains(numericId) == true)
            } else {
                when (filter) {
                    ChatFeedFilter.ALL -> !chat.isArchived
                    ChatFeedFilter.PRIVATE -> !chat.isArchived && chat.chatType == ChatType.PRIVATE
                    ChatFeedFilter.GROUP -> !chat.isArchived && chat.chatType == ChatType.GROUP
                    ChatFeedFilter.CHANNEL -> !chat.isArchived && chat.chatType == ChatType.CHANNEL
                    ChatFeedFilter.BOT -> !chat.isArchived && (chat.chatType == ChatType.BOT || chat.isBot)
                    ChatFeedFilter.SECRET -> !chat.isArchived && (chat.chatType == ChatType.SECRET || chat.isSecret)
                    ChatFeedFilter.ARCHIVED -> chat.isArchived
                    ChatFeedFilter.UNREAD -> !chat.isArchived && chat.unreadCount > 0
                }
            }
            val matchesQuery = query.isBlank() ||
                chat.title.contains(query, ignoreCase = true) ||
                chat.lastMessagePreview.contains(query, ignoreCase = true) ||
                chat.handleOrSubtitle.contains(query, ignoreCase = true)
            matchesFilter && matchesQuery
        }

        val existingIds = allChats.map { it.id }.toSet()
        val dedupedPublic = publicChats.filterNot { it.id in existingIds }

        val activeTdCount = tdTransfers.count { it.isActive }
        val secretList = allChats.filter { chat ->
            !chat.isArchived && (chat.chatType == ChatType.SECRET || chat.isSecret) &&
                (query.isBlank() ||
                    chat.title.contains(query, ignoreCase = true) ||
                    chat.lastMessagePreview.contains(query, ignoreCase = true))
        }

        HomeUiState(
            searchQuery = query,
            selectedFilter = filter,
            recentChats = filteredChats,
            secretChats = secretList,
            secretChatCount = allChats.count { !it.isArchived && (it.chatType == ChatType.SECRET || it.isSecret) },
            publicSearchResults = dedupedPublic,
            isSearchingPublic = searchingPub,
            totalUnreadCount = allChats.filterNot { it.isArchived }.sumOf { it.unreadCount },
            tdLibAuthState = tdState,
            tdLibConnectionState = tdConn,
            tdLibReport = tdReport,
            activeUploadCount = uploads.count { it.state == UploadState.UPLOADING } + activeTdCount,
            queuedUploadCount = uploads.count { it.state == UploadState.QUEUED || it.state == UploadState.PAUSED },
            isNetworkOnline = networkOnline,
            isKeystoreReady = keystoreCryptoManager.isKeystoreReady(),
            isRefreshing = refreshing,
            actionBanner = banner,
            userProfile = profile,
            activeWebApp = webApp,
            chatFolders = folders,
            selectedFolderId = folderId,
            activeStoryCircles = storyCircles
        )
    }.combine(selectedMode) { base, mode ->
        base.copy(selectedMode = mode)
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

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
        publicSearchJob?.cancel()
        val cleaned = query.trim().removePrefix("@")
        if (cleaned.length < 3 || telegramRepository.authState.value !is TdLibAuthState.Ready) {
            publicResults.value = emptyList()
            isSearchingPublic.value = false
            return
        }
        publicSearchJob = viewModelScope.launch {
            isSearchingPublic.value = true
            delay(320L)
            telegramRepository.searchPublicChats(query)
                .onSuccess { list -> publicResults.value = list.map { it.toChatSummary() } }
                .onFailure { publicResults.value = emptyList() }
            isSearchingPublic.value = false
        }
    }

    fun selectWorkspaceMode(mode: HomeWorkspaceMode) {
        selectedMode.value = mode
    }

    fun selectFilter(filter: ChatFeedFilter) {
        selectedFolderId.value = null
        selectedFilter.value = filter
    }

    fun selectCloudFolder(folderId: Int?) {
        selectedFolderId.value = folderId
        if (folderId != null) {
            viewModelScope.launch {
                telegramRepository.loadFolderChats(folderId)
            }
        }
    }

    fun refreshChats() {
        viewModelScope.launch {
            isRefreshing.value = true
            actionBanner.value = null
            telegramRepository.refreshChats().onFailure {
                actionBanner.value = it.message ?: "Unable to sync Telegram chats."
            }
            telegramRepository.refreshActiveStories()
            isRefreshing.value = false
        }
    }

    fun openStory(chatId: Long, storyId: Int) {
        viewModelScope.launch {
            telegramRepository.openStoryViewer(chatId, storyId)
        }
    }

    fun closeStory(chatId: Long, storyId: Int) {
        viewModelScope.launch {
            telegramRepository.closeStoryViewer(chatId, storyId)
        }
    }

    fun resolveChatForStory(chatId: Long, onReady: (ChatSummary) -> Unit) {
        val existing = telegramRepository.chats.value.firstOrNull { it.id == chatId }
        if (existing != null) {
            onReady(existing.toChatSummary())
            return
        }
        viewModelScope.launch {
            telegramRepository.openOrCreatePrivateChat(chatId)
                .onSuccess { onReady(it.toChatSummary()) }
        }
    }

    fun toggleChatPinned(chat: ChatSummary) {
        val id = chat.id.toLongOrNull() ?: return
        viewModelScope.launch {
            telegramRepository.toggleChatPinned(id, chat.isPinned).onFailure {
                actionBanner.value = it.message ?: "Could not update pin state."
            }
        }
    }

    fun toggleChatArchived(chat: ChatSummary) {
        val id = chat.id.toLongOrNull() ?: return
        viewModelScope.launch {
            telegramRepository.setChatArchived(id, !chat.isArchived).onFailure {
                actionBanner.value = it.message ?: "Could not update archive state."
            }
        }
    }

    fun toggleChatMuted(chat: ChatSummary) {
        val id = chat.id.toLongOrNull() ?: return
        viewModelScope.launch {
            telegramRepository.setChatMuted(id, !chat.isMuted).onFailure {
                actionBanner.value = it.message ?: "Could not update mute state."
            }
        }
    }

    fun toggleChatMarkedUnread(chat: ChatSummary) {
        val id = chat.id.toLongOrNull() ?: return
        val markAsUnread = chat.unreadCount == 0
        viewModelScope.launch {
            telegramRepository.toggleChatMarkedUnread(id, markAsUnread).onFailure {
                actionBanner.value = it.message ?: "Could not update read state."
            }
        }
    }

    fun leaveChat(chat: ChatSummary) {
        val id = chat.id.toLongOrNull() ?: return
        viewModelScope.launch {
            telegramRepository.leaveChat(id).onFailure {
                actionBanner.value = it.message ?: "Could not leave chat."
            }
        }
    }

    fun openSavedMessages(onChatReady: (ChatSummary) -> Unit) {
        viewModelScope.launch {
            telegramRepository.openSavedMessages()
                .onSuccess { onChatReady(it.toChatSummary()) }
                .onFailure { actionBanner.value = it.message ?: "Sign in to Telegram to open Saved Messages." }
        }
    }

    fun createGroupChat(title: String, onChatReady: (ChatSummary) -> Unit) {
        viewModelScope.launch {
            telegramRepository.createGroupChat(title)
                .onSuccess { onChatReady(it.toChatSummary()) }
                .onFailure { actionBanner.value = it.message ?: "Could not create Telegram group." }
        }
    }

    fun createChannel(title: String, description: String, onChatReady: (ChatSummary) -> Unit) {
        viewModelScope.launch {
            telegramRepository.createChannel(title, description)
                .onSuccess { onChatReady(it.toChatSummary()) }
                .onFailure { actionBanner.value = it.message ?: "Could not create Telegram channel." }
        }
    }

    fun openTelegramTarget(rawInput: String, onOpenChat: (ChatSummary) -> Unit) {
        val cleaned = rawInput.trim()
        if (cleaned.isEmpty()) return
        val normalized = if (!cleaned.startsWith("@") &&
            !cleaned.contains("://") &&
            !cleaned.startsWith("t.me/", ignoreCase = true) &&
            !cleaned.startsWith("telegram.me/", ignoreCase = true)
        ) {
            "@$cleaned"
        } else {
            cleaned
        }
        viewModelScope.launch {
            telegramRepository.resolveAndOpenTelegramLink(normalized).onSuccess { res ->
                when (res) {
                    is TelegramLinkResolution.OpenChat -> {
                        if (!res.notice.isNullOrBlank()) {
                            actionBanner.value = res.notice
                        }
                        onOpenChat(res.chat)
                    }
                    is TelegramLinkResolution.OpenWebApp -> {
                        activeWebApp.value = res.launch
                    }
                    is TelegramLinkResolution.OpenExternalUrl -> {
                        activeWebApp.value = TelegramWebAppLaunch(
                            launchId = 0L,
                            url = res.url,
                            title = res.url.removePrefix("https://").removePrefix("http://").substringBefore("/")
                        )
                    }
                    is TelegramLinkResolution.Notice -> {
                        actionBanner.value = res.message
                    }
                }
            }.onFailure { err ->
                actionBanner.value = err.message ?: "Unable to open Telegram bot or link."
            }
        }
    }

    fun sendWebAppData(data: String) {
        val current = activeWebApp.value
        val clean = data.trim()
        if (clean.isNotEmpty() && current != null && current.botUserId > 0L) {
            viewModelScope.launch {
                telegramRepository.openOrCreatePrivateChat(current.botUserId).onSuccess { chat ->
                    telegramRepository.sendTextMessage(chat.id, clean)
                    actionBanner.value = "Mini App data sent to ${current.title}."
                }
                closeWebApp()
            }
        } else {
            closeWebApp()
        }
    }

    fun closeWebApp() {
        val current = activeWebApp.value
        activeWebApp.value = null
        if (current != null && current.launchId > 0L) {
            viewModelScope.launch {
                telegramRepository.closeBotWebApp(current.launchId)
            }
        }
    }

    fun dismissBanner() {
        actionBanner.value = null
    }
}
