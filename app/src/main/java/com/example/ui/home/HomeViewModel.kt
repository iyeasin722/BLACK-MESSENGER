package com.example.ui.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.model.ChatSummary
import com.example.core.model.ChatType
import com.example.core.model.UserProfilePrefs
import com.example.core.security.KeystoreCryptoManager
import com.example.core.security.SecureTokenStore
import com.example.tdlib.ChatMessageSearchHit
import com.example.tdlib.MessageArchiveScope
import com.example.tdlib.MessageDateRangeFilter
import com.example.tdlib.MessageMediaSearchFilter
import com.example.tdlib.MessageSearchRequest
import com.example.tdlib.PublicChatTypeFilter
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong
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

enum class ChatSearchScope(val label: String) {
    ALL("All"),
    CHATS("Chats"),
    MESSAGES("Messages"),
    PUBLIC("Public")
}

@Immutable
data class AdvancedSearchFilterState(
    val mediaFilter: MessageMediaSearchFilter = MessageMediaSearchFilter.ALL,
    val dateRange: MessageDateRangeFilter = MessageDateRangeFilter.ANY,
    val customMinDateSec: Int = 0,
    val customMaxDateSec: Int = 0,
    val archiveScope: MessageArchiveScope = MessageArchiveScope.ALL,
    val targetChatId: Long? = null,
    val targetChatTitle: String? = null,
    val senderFilter: String = "",
    val publicTypeFilter: PublicChatTypeFilter = PublicChatTypeFilter.ALL
) {
    val activeFilterCount: Int
        get() = listOf(
            mediaFilter != MessageMediaSearchFilter.ALL,
            dateRange != MessageDateRangeFilter.ANY,
            archiveScope != MessageArchiveScope.ALL,
            targetChatId != null,
            senderFilter.isNotBlank(),
            publicTypeFilter != PublicChatTypeFilter.ALL
        ).count { it }

    val hasMessageFilters: Boolean
        get() = mediaFilter != MessageMediaSearchFilter.ALL ||
            dateRange != MessageDateRangeFilter.ANY ||
            archiveScope != MessageArchiveScope.ALL ||
            targetChatId != null ||
            senderFilter.isNotBlank()
}

@Immutable
data class MessageSearchState(
    val results: List<ChatMessageSearchHit> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val totalCount: Int = 0,
    val error: String? = null,
    val paginationError: String? = null,
    val isOfflineFallback: Boolean = false,
    val warningMessage: String? = null
)

@Immutable
data class HomeUiState(
    val searchQuery: String = "",
    val searchScope: ChatSearchScope = ChatSearchScope.ALL,
    val advancedFilters: AdvancedSearchFilterState = AdvancedSearchFilterState(),
    val selectedFilter: ChatFeedFilter = ChatFeedFilter.ALL,
    val allChatsForPicker: List<ChatSummary> = emptyList(),
    val recentChats: List<ChatSummary> = emptyList(),
    val messageSearchResults: List<ChatMessageSearchHit> = emptyList(),
    val isSearchingMessages: Boolean = false,
    val isLoadingMoreMessages: Boolean = false,
    val hasMoreMessages: Boolean = false,
    val messageSearchTotalCount: Int = 0,
    val messageSearchError: String? = null,
    val messagePaginationError: String? = null,
    val isOfflineSearchFallback: Boolean = false,
    val messageSearchWarning: String? = null,
    val publicSearchResults: List<ChatSummary> = emptyList(),
    val isSearchingPublic: Boolean = false,
    val publicSearchError: String? = null,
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
    private val keystoreCryptoManager: KeystoreCryptoManager,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val searchQuery = MutableStateFlow(savedStateHandle.get<String>(KEY_SEARCH_QUERY).orEmpty())
    private val searchScope = MutableStateFlow(
        savedStateHandle.get<String>(KEY_SEARCH_SCOPE)
            ?.let { raw -> runCatching { ChatSearchScope.valueOf(raw) }.getOrNull() }
            ?: ChatSearchScope.ALL
    )
    private val advancedFilters = MutableStateFlow(readSavedFilters())
    private val selectedFilter = MutableStateFlow(ChatFeedFilter.ALL)
    private val selectedFolderId = MutableStateFlow<Int?>(null)

    private val messageSearchState = MutableStateFlow(MessageSearchState())
    private val publicResults = MutableStateFlow<List<ChatSummary>>(emptyList())
    private val isSearchingPublic = MutableStateFlow(false)
    private val publicSearchError = MutableStateFlow<String?>(null)

    private val isRefreshing = MutableStateFlow(false)
    private val actionBanner = MutableStateFlow<String?>(null)
    private val activeWebApp = MutableStateFlow<TelegramWebAppLaunch?>(null)

    private var messageSearchJob: Job? = null
    private var messageLoadMoreJob: Job? = null
    private var publicSearchJob: Job? = null
    private val messageGeneration = AtomicLong(0L)
    private val publicGeneration = AtomicLong(0L)

    private var nextMessageOffset: String = ""
    private var nextMessageFromId: Long = 0L
    private var activeInFlightMessageKey: String? = null
    private var lastCompletedMessageKey: String? = null
    private var activeInFlightPublicKey: String? = null
    private var lastCompletedPublicKey: String? = null
    private var lastConnectionState: TdLibConnectionState = telegramRepository.connectionState.value

    private val mappedChatsFlow = combine(
        telegramRepository.chats,
        telegramRepository.authState
    ) { tdChats, tdState ->
        if (tdState is TdLibAuthState.Ready || tdChats.isNotEmpty()) {
            tdChats.map { it.toChatSummary() }
        } else {
            emptyList()
        }
    }.distinctUntilChanged()

    private val searchBundleFlow = combine(
        searchQuery,
        searchScope,
        advancedFilters,
        messageSearchState,
        combine(publicResults, isSearchingPublic, publicSearchError) { list, loading, err ->
            Triple(list, loading, err)
        }
    ) { query, scope, adv, msgState, pubTriple ->
        SearchUiBundle(
            query = query,
            scope = scope,
            filters = adv,
            msgState = msgState,
            publicResults = pubTriple.first,
            isSearchingPublic = pubTriple.second,
            publicError = pubTriple.third
        )
    }

    private val chatHeaderBundleFlow = combine(
        selectedFilter,
        selectedFolderId,
        telegramRepository.chatFolders,
        telegramRepository.folderChatIds,
        telegramRepository.activeStoryCircles
    ) { filter, folderId, folders, folderIdsMap, stories ->
        ChatHeaderBundle(filter, folderId, folders, folderIdsMap, stories)
    }

    private val systemTelemetryFlow = combine(
        telegramRepository.authState,
        telegramRepository.connectionState,
        telegramRepository.environmentReport,
        telegramRepository.fileTransfers,
        uploadEngine.uploadsFlow,
        uploadEngine.isNetworkAvailable,
        tokenStore.userProfilePrefsFlow,
        isRefreshing,
        actionBanner,
        activeWebApp
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val tdTransfers = values[3] as List<TdLibFileTransfer>
        @Suppress("UNCHECKED_CAST")
        val uploads = values[4] as List<UploadTaskUi>
        SystemTelemetryBundle(
            authState = values[0] as TdLibAuthState,
            connectionState = values[1] as TdLibConnectionState,
            report = values[2] as TdLibEnvironmentReport,
            activeUploads = uploads.count { it.state == UploadState.UPLOADING } + tdTransfers.count { it.isActive },
            queuedUploads = uploads.count { it.state == UploadState.QUEUED || it.state == UploadState.PAUSED },
            networkOnline = values[5] as Boolean,
            profile = values[6] as UserProfilePrefs,
            isRefreshing = values[7] as Boolean,
            banner = values[8] as String?,
            webApp = values[9] as TelegramWebAppLaunch?
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(
        mappedChatsFlow,
        searchBundleFlow,
        chatHeaderBundleFlow,
        systemTelemetryFlow
    ) { allChats, search, header, sys ->
        val trimmedQuery = search.query.trim()
        val handleQuery = trimmedQuery.removePrefix("@")
        val filteredChats = allChats.filter { chat ->
            val matchesFilter = if (header.selectedFolderId != null) {
                val numericId = chat.id.toLongOrNull()
                header.selectedFolderId in chat.folderIds ||
                    (numericId != null && header.folderChatIdsMap[header.selectedFolderId]?.contains(numericId) == true)
            } else {
                when (header.selectedFilter) {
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
            val matchesArchiveOverride = if (trimmedQuery.isNotEmpty() || search.filters.hasMessageFilters) {
                when (search.filters.archiveScope) {
                    MessageArchiveScope.ALL -> true
                    MessageArchiveScope.MAIN -> !chat.isArchived
                    MessageArchiveScope.ARCHIVED -> chat.isArchived
                }
            } else {
                true
            }
            val matchesTargetChat = search.filters.targetChatId == null ||
                chat.id.toLongOrNull() == search.filters.targetChatId
            val matchesQuery = trimmedQuery.isEmpty() ||
                chat.title.contains(trimmedQuery, ignoreCase = true) ||
                chat.lastMessagePreview.contains(trimmedQuery, ignoreCase = true) ||
                chat.handleOrSubtitle.contains(trimmedQuery, ignoreCase = true) ||
                (handleQuery.isNotEmpty() && chat.handleOrSubtitle.contains(handleQuery, ignoreCase = true))
            val matchesEffectiveFolder = if (trimmedQuery.isNotEmpty() && search.filters.archiveScope == MessageArchiveScope.ALL && header.selectedFolderId == null && header.selectedFilter == ChatFeedFilter.ALL) {
                true // Search across both archived and unarchived chats by default
            } else {
                matchesFilter
            }
            matchesEffectiveFolder && matchesArchiveOverride && matchesTargetChat && matchesQuery
        }

        val existingIds = allChats.mapTo(HashSet()) { it.id }
        val dedupedPublic = search.publicResults.filterNot { it.id in existingIds }
        val isSearchActive = trimmedQuery.isNotEmpty() || search.filters.hasMessageFilters

        HomeUiState(
            searchQuery = search.query,
            searchScope = search.scope,
            advancedFilters = search.filters,
            selectedFilter = header.selectedFilter,
            allChatsForPicker = allChats,
            recentChats = filteredChats,
            messageSearchResults = if (isSearchActive) search.msgState.results else emptyList(),
            isSearchingMessages = if (isSearchActive) search.msgState.isLoading else false,
            isLoadingMoreMessages = if (isSearchActive) search.msgState.isLoadingMore else false,
            hasMoreMessages = if (isSearchActive) search.msgState.hasMore else false,
            messageSearchTotalCount = if (isSearchActive) search.msgState.totalCount else 0,
            messageSearchError = if (isSearchActive) search.msgState.error else null,
            messagePaginationError = if (isSearchActive) search.msgState.paginationError else null,
            isOfflineSearchFallback = if (isSearchActive) search.msgState.isOfflineFallback else false,
            messageSearchWarning = if (isSearchActive) search.msgState.warningMessage else null,
            publicSearchResults = dedupedPublic,
            isSearchingPublic = search.isSearchingPublic,
            publicSearchError = search.publicError,
            totalUnreadCount = allChats.filterNot { it.isArchived }.sumOf { it.unreadCount },
            tdLibAuthState = sys.authState,
            tdLibConnectionState = sys.connectionState,
            tdLibReport = sys.report,
            activeUploadCount = sys.activeUploads,
            queuedUploadCount = sys.queuedUploads,
            isNetworkOnline = sys.networkOnline,
            isKeystoreReady = keystoreCryptoManager.isKeystoreReady(),
            isRefreshing = sys.isRefreshing,
            actionBanner = sys.banner,
            userProfile = sys.profile,
            activeWebApp = sys.webApp,
            chatFolders = header.chatFolders,
            selectedFolderId = header.selectedFolderId,
            activeStoryCircles = header.storyCircles
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(
            searchQuery = searchQuery.value,
            searchScope = searchScope.value,
            advancedFilters = advancedFilters.value,
            isKeystoreReady = keystoreCryptoManager.isKeystoreReady()
        )
    )

    init {
        viewModelScope.launch {
            telegramRepository.initializeClient()
        }
        viewModelScope.launch {
            telegramRepository.deletedMessageEvents.collect { (chatId, deletedIds) ->
                if (deletedIds.isEmpty()) return@collect
                val current = messageSearchState.value
                if (current.results.isEmpty()) return@collect
                val pruned = current.results.filterNot { it.chatId == chatId && it.messageId in deletedIds }
                if (pruned.size != current.results.size) {
                    messageSearchState.value = current.copy(
                        results = pruned,
                        totalCount = (current.totalCount - (current.results.size - pruned.size)).coerceAtLeast(pruned.size)
                    )
                }
            }
        }
        viewModelScope.launch {
            telegramRepository.connectionState
                .collect { conn ->
                    val recovered = lastConnectionState != TdLibConnectionState.READY &&
                        conn == TdLibConnectionState.READY
                    lastConnectionState = conn
                    if (recovered && shouldRetryOnReconnect()) {
                        retryActiveSearch()
                    }
                }
        }
        // Restore search results if ViewModel was recreated with persisted SavedStateHandle query/filters
        if (searchQuery.value.trim().isNotEmpty() || advancedFilters.value.hasMessageFilters) {
            triggerMessageSearch(debounceMs = 0L, forceRefresh = true)
            triggerPublicSearch(debounceMs = 0L, forceRefresh = true)
        }
    }

    fun updateSearchQuery(query: String) {
        if (query == searchQuery.value) return
        searchQuery.value = query
        savedStateHandle[KEY_SEARCH_QUERY] = query

        val trimmed = query.trim()
        if (trimmed.isEmpty() && !advancedFilters.value.hasMessageFilters) {
            cancelAllSearches()
            searchScope.value = ChatSearchScope.ALL
            savedStateHandle[KEY_SEARCH_SCOPE] = ChatSearchScope.ALL.name
            messageSearchState.value = MessageSearchState()
            publicResults.value = emptyList()
            isSearchingPublic.value = false
            publicSearchError.value = null
            lastCompletedMessageKey = null
            lastCompletedPublicKey = null
            return
        }

        triggerMessageSearch(debounceMs = MESSAGE_SEARCH_DEBOUNCE_MS, forceRefresh = false)
        triggerPublicSearch(debounceMs = PUBLIC_SEARCH_DEBOUNCE_MS, forceRefresh = false)
    }

    fun selectSearchScope(scope: ChatSearchScope) {
        searchScope.value = scope
        savedStateHandle[KEY_SEARCH_SCOPE] = scope.name
    }

    fun setMediaFilter(filter: MessageMediaSearchFilter) {
        if (advancedFilters.value.mediaFilter == filter) return
        updateAdvancedFilters(advancedFilters.value.copy(mediaFilter = filter))
    }

    fun setDateRangeFilter(
        range: MessageDateRangeFilter,
        customMinDateSec: Int = advancedFilters.value.customMinDateSec,
        customMaxDateSec: Int = advancedFilters.value.customMaxDateSec
    ) {
        updateAdvancedFilters(
            advancedFilters.value.copy(
                dateRange = range,
                customMinDateSec = if (range == MessageDateRangeFilter.CUSTOM) customMinDateSec else 0,
                customMaxDateSec = if (range == MessageDateRangeFilter.CUSTOM) customMaxDateSec else 0
            )
        )
    }

    fun setArchiveScope(scope: MessageArchiveScope) {
        if (advancedFilters.value.archiveScope == scope) return
        updateAdvancedFilters(advancedFilters.value.copy(archiveScope = scope))
    }

    fun setTargetChatFilter(chatId: Long?, chatTitle: String?) {
        if (advancedFilters.value.targetChatId == chatId) return
        updateAdvancedFilters(
            advancedFilters.value.copy(
                targetChatId = chatId,
                targetChatTitle = if (chatId != null) chatTitle else null
            )
        )
    }

    fun setSenderFilter(sender: String) {
        if (advancedFilters.value.senderFilter == sender) return
        updateAdvancedFilters(advancedFilters.value.copy(senderFilter = sender))
    }

    fun setPublicTypeFilter(typeFilter: PublicChatTypeFilter) {
        if (advancedFilters.value.publicTypeFilter == typeFilter) return
        val next = advancedFilters.value.copy(publicTypeFilter = typeFilter)
        advancedFilters.value = next
        persistFilters(next)
        lastCompletedPublicKey = null
        triggerPublicSearch(debounceMs = 0L, forceRefresh = true)
    }

    fun applyAdvancedFilters(next: AdvancedSearchFilterState) {
        updateAdvancedFilters(next)
    }

    fun resetAdvancedFilters() {
        val cleared = AdvancedSearchFilterState()
        advancedFilters.value = cleared
        persistFilters(cleared)
        lastCompletedMessageKey = null
        lastCompletedPublicKey = null
        if (searchQuery.value.trim().isEmpty()) {
            cancelAllSearches()
            messageSearchState.value = MessageSearchState()
            publicResults.value = emptyList()
            isSearchingPublic.value = false
            publicSearchError.value = null
        } else {
            triggerMessageSearch(debounceMs = 0L, forceRefresh = true)
            triggerPublicSearch(debounceMs = 0L, forceRefresh = true)
        }
    }

    fun clearSearchAndFilters() {
        cancelAllSearches()
        searchQuery.value = ""
        savedStateHandle[KEY_SEARCH_QUERY] = ""
        searchScope.value = ChatSearchScope.ALL
        savedStateHandle[KEY_SEARCH_SCOPE] = ChatSearchScope.ALL.name
        val cleared = AdvancedSearchFilterState()
        advancedFilters.value = cleared
        persistFilters(cleared)
        messageSearchState.value = MessageSearchState()
        publicResults.value = emptyList()
        isSearchingPublic.value = false
        publicSearchError.value = null
        lastCompletedMessageKey = null
        lastCompletedPublicKey = null
        nextMessageOffset = ""
        nextMessageFromId = 0L
    }

    fun retryActiveSearch() {
        lastCompletedMessageKey = null
        lastCompletedPublicKey = null
        triggerMessageSearch(debounceMs = 0L, forceRefresh = true)
        triggerPublicSearch(debounceMs = 0L, forceRefresh = true)
    }

    fun loadMoreMessages() {
        val current = messageSearchState.value
        if (current.isLoading || current.isLoadingMore || !current.hasMore) return
        if (telegramRepository.authState.value !is TdLibAuthState.Ready) return
        val request = buildCurrentMessageRequest(
            offset = nextMessageOffset,
            fromMessageId = nextMessageFromId
        )
        val reqKey = request.signatureKey()
        if (reqKey == activeInFlightMessageKey) return

        val gen = messageGeneration.get()
        activeInFlightMessageKey = reqKey
        messageLoadMoreJob?.cancel()
        messageSearchState.value = current.copy(isLoadingMore = true, paginationError = null)

        messageLoadMoreJob = viewModelScope.launch {
            try {
                val res = telegramRepository.searchMessagesAdvanced(request)
                if (gen != messageGeneration.get()) return@launch
                res.onSuccess { page ->
                    val existing = messageSearchState.value.results
                    val merged = LinkedHashMap<Pair<Long, Long>, ChatMessageSearchHit>()
                    existing.forEach { merged[it.chatId to it.messageId] = it }
                    page.hits.forEach { merged.putIfAbsent(it.chatId to it.messageId, it) }
                    nextMessageOffset = page.nextOffset
                    nextMessageFromId = page.nextFromMessageId
                    messageSearchState.value = messageSearchState.value.copy(
                        results = merged.values.sortedByDescending { it.dateSec },
                        isLoadingMore = false,
                        hasMore = page.hasMore,
                        totalCount = maxOf(page.totalCount, merged.size),
                        paginationError = null
                    )
                }.onFailure { err ->
                    messageSearchState.value = messageSearchState.value.copy(
                        isLoadingMore = false,
                        paginationError = err.message ?: "Failed to load more messages."
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                if (activeInFlightMessageKey == reqKey) {
                    activeInFlightMessageKey = null
                }
            }
        }
    }

    private fun updateAdvancedFilters(next: AdvancedSearchFilterState) {
        val publicChanged = next.publicTypeFilter != advancedFilters.value.publicTypeFilter
        advancedFilters.value = next
        persistFilters(next)
        lastCompletedMessageKey = null
        if (searchQuery.value.trim().isEmpty() && !next.hasMessageFilters) {
            messageSearchJob?.cancel()
            messageLoadMoreJob?.cancel()
            messageSearchState.value = MessageSearchState()
        } else {
            triggerMessageSearch(debounceMs = 0L, forceRefresh = true)
        }
        if (publicChanged) {
            lastCompletedPublicKey = null
            triggerPublicSearch(debounceMs = 0L, forceRefresh = true)
        }
    }

    private fun triggerMessageSearch(debounceMs: Long, forceRefresh: Boolean) {
        val trimmed = searchQuery.value.trim()
        val filters = advancedFilters.value
        if (trimmed.isEmpty() && !filters.hasMessageFilters) {
            messageSearchJob?.cancel()
            messageLoadMoreJob?.cancel()
            messageSearchState.value = MessageSearchState()
            nextMessageOffset = ""
            nextMessageFromId = 0L
            return
        }

        val request = buildCurrentMessageRequest(offset = "", fromMessageId = 0L)
        val reqKey = request.signatureKey()
        if (!forceRefresh && (reqKey == activeInFlightMessageKey || reqKey == lastCompletedMessageKey)) {
            return
        }

        messageSearchJob?.cancel()
        messageLoadMoreJob?.cancel()
        val gen = messageGeneration.incrementAndGet()
        nextMessageOffset = ""
        nextMessageFromId = 0L
        activeInFlightMessageKey = reqKey

        val ready = telegramRepository.authState.value is TdLibAuthState.Ready
        val shouldQueryLiveTdLib = ready && (trimmed.length >= 2 || filters.hasMessageFilters)

        messageSearchJob = viewModelScope.launch {
            try {
                // Fast cached/in-memory results appear immediately
                val localHits = runCatching {
                    telegramRepository.searchCachedMessages(request)
                }.getOrDefault(emptyList())
                if (gen != messageGeneration.get()) return@launch

                messageSearchState.value = MessageSearchState(
                    results = localHits,
                    isLoading = shouldQueryLiveTdLib,
                    totalCount = localHits.size,
                    hasMore = false
                )

                if (!shouldQueryLiveTdLib) {
                    lastCompletedMessageKey = reqKey
                    return@launch
                }

                if (debounceMs > 0L) {
                    delay(debounceMs)
                    if (gen != messageGeneration.get()) return@launch
                }

                val res = telegramRepository.searchMessagesAdvanced(request)
                if (gen != messageGeneration.get()) return@launch

                res.onSuccess { page ->
                    nextMessageOffset = page.nextOffset
                    nextMessageFromId = page.nextFromMessageId
                    lastCompletedMessageKey = reqKey
                    messageSearchState.value = MessageSearchState(
                        results = page.hits,
                        isLoading = false,
                        isLoadingMore = false,
                        hasMore = page.hasMore,
                        totalCount = page.totalCount,
                        error = null,
                        isOfflineFallback = page.isPartialOfflineFallback,
                        warningMessage = page.warningMessage
                    )
                }.onFailure { err ->
                    lastCompletedMessageKey = null
                    messageSearchState.value = MessageSearchState(
                        results = localHits,
                        isLoading = false,
                        hasMore = false,
                        totalCount = localHits.size,
                        error = err.message ?: "Unable to search messages."
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                if (activeInFlightMessageKey == reqKey) {
                    activeInFlightMessageKey = null
                }
            }
        }
    }

    private fun triggerPublicSearch(debounceMs: Long, forceRefresh: Boolean) {
        val cleaned = searchQuery.value.trim().removePrefix("@")
        val ready = telegramRepository.authState.value is TdLibAuthState.Ready
        if (cleaned.length < 3 || !ready) {
            publicSearchJob?.cancel()
            publicResults.value = emptyList()
            isSearchingPublic.value = false
            publicSearchError.value = null
            activeInFlightPublicKey = null
            lastCompletedPublicKey = null
            return
        }

        val typeFilter = advancedFilters.value.publicTypeFilter
        val pubKey = "${cleaned.lowercase()}|${typeFilter.name}"
        if (!forceRefresh && (pubKey == activeInFlightPublicKey || pubKey == lastCompletedPublicKey)) {
            return
        }

        publicSearchJob?.cancel()
        val gen = publicGeneration.incrementAndGet()
        activeInFlightPublicKey = pubKey
        isSearchingPublic.value = true
        publicSearchError.value = null

        publicSearchJob = viewModelScope.launch {
            try {
                if (debounceMs > 0L) {
                    delay(debounceMs)
                    if (gen != publicGeneration.get()) return@launch
                }
                val res = telegramRepository.searchPublicChatsFiltered(searchQuery.value, typeFilter)
                if (gen != publicGeneration.get()) return@launch
                res.onSuccess { list ->
                    lastCompletedPublicKey = pubKey
                    publicResults.value = list.map { it.toChatSummary() }
                    publicSearchError.value = null
                }.onFailure { err ->
                    lastCompletedPublicKey = null
                    publicSearchError.value = err.message ?: "Global search failed."
                }
                isSearchingPublic.value = false
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                if (activeInFlightPublicKey == pubKey) {
                    activeInFlightPublicKey = null
                }
            }
        }
    }

    private fun shouldRetryOnReconnect(): Boolean {
        val msg = messageSearchState.value
        val hasQueryOrFilter = searchQuery.value.trim().isNotEmpty() || advancedFilters.value.hasMessageFilters
        return hasQueryOrFilter && (msg.error != null || msg.isOfflineFallback || publicSearchError.value != null)
    }

    private fun cancelAllSearches() {
        messageGeneration.incrementAndGet()
        publicGeneration.incrementAndGet()
        messageSearchJob?.cancel()
        messageLoadMoreJob?.cancel()
        publicSearchJob?.cancel()
        activeInFlightMessageKey = null
        activeInFlightPublicKey = null
    }

    private fun buildCurrentMessageRequest(offset: String, fromMessageId: Long): MessageSearchRequest {
        val f = advancedFilters.value
        return MessageSearchRequest(
            query = searchQuery.value,
            mediaFilter = f.mediaFilter,
            dateRange = f.dateRange,
            minDateSec = f.customMinDateSec,
            maxDateSec = f.customMaxDateSec,
            archiveScope = f.archiveScope,
            targetChatId = f.targetChatId,
            senderFilter = f.senderFilter,
            offset = offset,
            fromMessageId = fromMessageId,
            limit = SEARCH_PAGE_SIZE
        )
    }

    private fun readSavedFilters(): AdvancedSearchFilterState = AdvancedSearchFilterState(
        mediaFilter = savedStateHandle.get<String>(KEY_MEDIA_FILTER)
            ?.let { runCatching { MessageMediaSearchFilter.valueOf(it) }.getOrNull() }
            ?: MessageMediaSearchFilter.ALL,
        dateRange = savedStateHandle.get<String>(KEY_DATE_RANGE)
            ?.let { runCatching { MessageDateRangeFilter.valueOf(it) }.getOrNull() }
            ?: MessageDateRangeFilter.ANY,
        customMinDateSec = savedStateHandle.get<Int>(KEY_MIN_DATE_SEC) ?: 0,
        customMaxDateSec = savedStateHandle.get<Int>(KEY_MAX_DATE_SEC) ?: 0,
        archiveScope = savedStateHandle.get<String>(KEY_ARCHIVE_SCOPE)
            ?.let { runCatching { MessageArchiveScope.valueOf(it) }.getOrNull() }
            ?: MessageArchiveScope.ALL,
        targetChatId = savedStateHandle.get<Long>(KEY_TARGET_CHAT_ID)?.takeIf { it != 0L },
        targetChatTitle = savedStateHandle.get<String>(KEY_TARGET_CHAT_TITLE),
        senderFilter = savedStateHandle.get<String>(KEY_SENDER_FILTER).orEmpty(),
        publicTypeFilter = savedStateHandle.get<String>(KEY_PUBLIC_TYPE_FILTER)
            ?.let { runCatching { PublicChatTypeFilter.valueOf(it) }.getOrNull() }
            ?: PublicChatTypeFilter.ALL
    )

    private fun persistFilters(f: AdvancedSearchFilterState) {
        savedStateHandle[KEY_MEDIA_FILTER] = f.mediaFilter.name
        savedStateHandle[KEY_DATE_RANGE] = f.dateRange.name
        savedStateHandle[KEY_MIN_DATE_SEC] = f.customMinDateSec
        savedStateHandle[KEY_MAX_DATE_SEC] = f.customMaxDateSec
        savedStateHandle[KEY_ARCHIVE_SCOPE] = f.archiveScope.name
        savedStateHandle[KEY_TARGET_CHAT_ID] = f.targetChatId ?: 0L
        savedStateHandle[KEY_TARGET_CHAT_TITLE] = f.targetChatTitle
        savedStateHandle[KEY_SENDER_FILTER] = f.senderFilter
        savedStateHandle[KEY_PUBLIC_TYPE_FILTER] = f.publicTypeFilter.name
    }

    fun openChatFromMessageHit(hit: ChatMessageSearchHit, onReady: (ChatSummary) -> Unit) {
        val existing = telegramRepository.chats.value.firstOrNull { it.id == hit.chatId }
        if (existing != null) {
            onReady(existing.toChatSummary())
        } else {
            onReady(hit.toFallbackChatSummary())
        }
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

    private data class SearchUiBundle(
        val query: String,
        val scope: ChatSearchScope,
        val filters: AdvancedSearchFilterState,
        val msgState: MessageSearchState,
        val publicResults: List<ChatSummary>,
        val isSearchingPublic: Boolean,
        val publicError: String?
    )

    private data class ChatHeaderBundle(
        val selectedFilter: ChatFeedFilter,
        val selectedFolderId: Int?,
        val chatFolders: List<TdLibChatFolderUi>,
        val folderChatIdsMap: Map<Int, Set<Long>>,
        val storyCircles: List<TdLibChatStoryCircleUi>
    )

    private data class SystemTelemetryBundle(
        val authState: TdLibAuthState,
        val connectionState: TdLibConnectionState,
        val report: TdLibEnvironmentReport,
        val activeUploads: Int,
        val queuedUploads: Int,
        val networkOnline: Boolean,
        val profile: UserProfilePrefs,
        val isRefreshing: Boolean,
        val banner: String?,
        val webApp: TelegramWebAppLaunch?
    )

    companion object {
        const val SEARCH_PAGE_SIZE = 25
        const val MESSAGE_SEARCH_DEBOUNCE_MS = 260L
        const val PUBLIC_SEARCH_DEBOUNCE_MS = 340L

        const val KEY_SEARCH_QUERY = "home_search_query"
        const val KEY_SEARCH_SCOPE = "home_search_scope"
        const val KEY_MEDIA_FILTER = "home_search_media_filter"
        const val KEY_DATE_RANGE = "home_search_date_range"
        const val KEY_MIN_DATE_SEC = "home_search_min_date_sec"
        const val KEY_MAX_DATE_SEC = "home_search_max_date_sec"
        const val KEY_ARCHIVE_SCOPE = "home_search_archive_scope"
        const val KEY_TARGET_CHAT_ID = "home_search_target_chat_id"
        const val KEY_TARGET_CHAT_TITLE = "home_search_target_chat_title"
        const val KEY_SENDER_FILTER = "home_search_sender_filter"
        const val KEY_PUBLIC_TYPE_FILTER = "home_search_public_type_filter"
    }
}
