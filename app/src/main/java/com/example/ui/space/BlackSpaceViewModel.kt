package com.example.ui.space

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.model.ChatSummary
import com.example.core.model.ChatType
import com.example.core.model.SystemMode
import com.example.data.black.BlackRepository
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibChat
import com.example.tdlib.TdLibConnectionState
import com.example.tdlib.TelegramRepository
import com.example.ui.chats.ChatListViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

enum class SpaceTypeFilter(val label: String) {
    ALL("All Spaces"),
    GROUPS("Groups"),
    CHANNELS("Channels")
}

data class BlackSpaceUiState(
    val searchQuery: String = "",
    val typeFilter: SpaceTypeFilter = SpaceTypeFilter.ALL,
    val modeFilter: SystemMode? = null,
    val showDemoSpaces: Boolean = true,
    val spaces: List<ChatSummary> = emptyList(),
    val groupCount: Int = 0,
    val channelCount: Int = 0,
    val isTelegramReady: Boolean = false,
    val telegramStatusLabel: String = "Standby",
    val blackUsername: String? = null,
    val blackWsConnected: Boolean = false
)

@HiltViewModel
class BlackSpaceViewModel @Inject constructor(
    telegramRepository: TelegramRepository,
    blackRepository: BlackRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val typeFilter = MutableStateFlow(SpaceTypeFilter.ALL)
    private val modeFilter = MutableStateFlow<SystemMode?>(null)
    private val showDemoSpaces = MutableStateFlow(true)

    val uiState: StateFlow<BlackSpaceUiState> = combine<Any?, BlackSpaceUiState>(
        searchQuery,
        typeFilter,
        modeFilter,
        showDemoSpaces,
        telegramRepository.chats,
        telegramRepository.authState,
        telegramRepository.connectionState,
        blackRepository.cachedChatsFlow,
        blackRepository.activeUsernameFlow,
        blackRepository.wsConnectedFlow
    ) { values ->
        val query = values[0] as String
        val type = values[1] as SpaceTypeFilter
        val mode = values[2] as SystemMode?
        val includeDemo = values[3] as Boolean
        @Suppress("UNCHECKED_CAST")
        val tdChats = values[4] as List<TdLibChat>
        val tdAuth = values[5] as TdLibAuthState
        val tdConn = values[6] as TdLibConnectionState
        @Suppress("UNCHECKED_CAST")
        val blackCached = values[7] as List<ChatSummary>
        val blackUser = values[8] as String?
        val blackWs = values[9] as Boolean

        val tdReady = tdAuth is TdLibAuthState.Ready
        val liveSpaces = buildList {
            if (tdReady) {
                addAll(
                    tdChats.map { it.toChatSummary() }
                        .filter { it.chatType == ChatType.GROUP || it.chatType == ChatType.CHANNEL }
                )
            }
            addAll(
                blackCached.filter { it.chatType == ChatType.GROUP || it.chatType == ChatType.CHANNEL }
            )
            if (includeDemo) {
                addAll(
                    ChatListViewModel.sampleDemoChats(SystemMode.BLACK)
                        .filter { it.chatType == ChatType.GROUP || it.chatType == ChatType.CHANNEL }
                )
                addAll(
                    ChatListViewModel.sampleDemoChats(SystemMode.TELEGRAM)
                        .filter { it.chatType == ChatType.GROUP || it.chatType == ChatType.CHANNEL }
                )
            }
        }

        val filtered = liveSpaces.filter { chat ->
            val matchesType = when (type) {
                SpaceTypeFilter.ALL -> true
                SpaceTypeFilter.GROUPS -> chat.chatType == ChatType.GROUP
                SpaceTypeFilter.CHANNELS -> chat.chatType == ChatType.CHANNEL
            }
            val matchesMode = mode == null || chat.mode == mode
            val matchesQuery = query.isBlank() ||
                chat.title.contains(query, ignoreCase = true) ||
                chat.handleOrSubtitle.contains(query, ignoreCase = true) ||
                chat.lastMessagePreview.contains(query, ignoreCase = true)
            matchesType && matchesMode && matchesQuery
        }

        BlackSpaceUiState(
            searchQuery = query,
            typeFilter = type,
            modeFilter = mode,
            showDemoSpaces = includeDemo,
            spaces = filtered,
            groupCount = liveSpaces.count { it.chatType == ChatType.GROUP },
            channelCount = liveSpaces.count { it.chatType == ChatType.CHANNEL },
            isTelegramReady = tdReady,
            telegramStatusLabel = if (tdReady) tdConn.label else "Auth Required",
            blackUsername = blackUser,
            blackWsConnected = blackWs
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BlackSpaceUiState()
    )

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun selectTypeFilter(filter: SpaceTypeFilter) {
        typeFilter.value = filter
    }

    fun selectModeFilter(mode: SystemMode?) {
        modeFilter.value = mode
    }

    fun toggleDemoSpaces(enabled: Boolean) {
        showDemoSpaces.value = enabled
    }
}
