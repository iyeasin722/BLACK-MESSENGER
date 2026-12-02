package com.example.ui.calls

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.call.model.BlackPeerUserDto
import com.example.call.model.CallHistoryItem
import com.example.call.model.CallType
import com.example.call.repository.BlackCallRepository
import com.example.data.black.BlackRepository
import com.example.tdlib.TdLibCallCapabilityStatus
import com.example.tdlib.TelegramRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CallsUiState(
    val blackUsername: String? = null,
    val isBlackWsConnected: Boolean = false,
    val peerSearchQuery: String = "",
    val searchablePeers: List<BlackPeerUserDto> = emptyList(),
    val isSearchingPeers: Boolean = false,
    val isRefreshingHistory: Boolean = false,
    val history: List<CallHistoryItem> = emptyList(),
    val telegramCapability: TdLibCallCapabilityStatus = TdLibCallCapabilityStatus(),
    val statusBanner: String? = null
)

@HiltViewModel
class CallsViewModel @Inject constructor(
    private val blackCallRepository: BlackCallRepository,
    private val blackRepository: BlackRepository,
    private val telegramRepository: TelegramRepository
) : ViewModel() {

    private val peerSearchQuery = MutableStateFlow("")
    private val searchablePeers = MutableStateFlow<List<BlackPeerUserDto>>(emptyList())
    private val isSearchingPeers = MutableStateFlow(false)
    private val isRefreshingHistory = MutableStateFlow(false)
    private val statusBanner = MutableStateFlow<String?>(null)

    val uiState: StateFlow<CallsUiState> = combine<Any?, CallsUiState>(
        blackRepository.activeUsernameFlow,
        blackRepository.wsConnectedFlow,
        peerSearchQuery,
        searchablePeers,
        isSearchingPeers,
        isRefreshingHistory,
        blackCallRepository.callHistory,
        telegramRepository.callCapabilityStatus,
        statusBanner
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        CallsUiState(
            blackUsername = values[0] as String?,
            isBlackWsConnected = values[1] as Boolean,
            peerSearchQuery = values[2] as String,
            searchablePeers = values[3] as List<BlackPeerUserDto>,
            isSearchingPeers = values[4] as Boolean,
            isRefreshingHistory = values[5] as Boolean,
            history = values[6] as List<CallHistoryItem>,
            telegramCapability = values[7] as TdLibCallCapabilityStatus,
            statusBanner = values[8] as String?
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CallsUiState()
    )

    init {
        refreshAll()
    }

    fun updatePeerQuery(query: String) {
        peerSearchQuery.value = query
        searchPeers(query)
    }

    fun refreshAll() {
        refreshHistory()
        searchPeers(peerSearchQuery.value)
    }

    fun refreshHistory() {
        viewModelScope.launch {
            isRefreshingHistory.value = true
            val res = blackCallRepository.refreshCallHistory()
            isRefreshingHistory.value = false
            res.onFailure { err ->
                if (blackRepository.getCurrentSession() != null) {
                    statusBanner.value = err.message ?: "Unable to sync BLACK call history."
                }
            }
        }
    }

    fun searchPeers(query: String) {
        viewModelScope.launch {
            if (blackRepository.getCurrentSession() == null) {
                searchablePeers.value = emptyList()
                return@launch
            }
            isSearchingPeers.value = true
            val res = blackCallRepository.searchCallablePeers(query)
            isSearchingPeers.value = false
            res.onSuccess { peers ->
                searchablePeers.value = peers
                statusBanner.value = null
            }
        }
    }

    fun dialHandle(
        handle: String,
        callType: CallType,
        onStarted: () -> Unit
    ) {
        val clean = handle.trim().removePrefix("@")
        if (clean.isBlank()) {
            statusBanner.value = "Enter a valid BLACK @username or select a peer below."
            return
        }
        viewModelScope.launch {
            statusBanner.value = null
            val res = blackCallRepository.startOutgoingCall(
                calleeId = null,
                calleeUsername = clean,
                peerDisplayName = "@$clean",
                conversationId = null,
                callType = callType
            )
            res.onSuccess { onStarted() }
                .onFailure { err -> statusBanner.value = err.message ?: "Unable to place BLACK call." }
        }
    }

    fun dialPeer(
        peerUserId: String?,
        peerUsername: String,
        peerDisplayName: String,
        callType: CallType,
        onStarted: () -> Unit
    ) {
        viewModelScope.launch {
            statusBanner.value = null
            val res = blackCallRepository.startOutgoingCall(
                calleeId = peerUserId.takeIf { !it.isNullOrBlank() && !it.startsWith("@") },
                calleeUsername = peerUsername.removePrefix("@").ifBlank { null },
                peerDisplayName = peerDisplayName,
                conversationId = null,
                callType = callType
            )
            res.onSuccess { onStarted() }
                .onFailure { err -> statusBanner.value = err.message ?: "Unable to place BLACK call." }
        }
    }

    fun clearBanner() {
        statusBanner.value = null
    }
}
