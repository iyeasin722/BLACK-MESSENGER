package com.example.ui.calls

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.model.ChatSummary
import com.example.core.model.ChatType
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibCallCapabilityStatus
import com.example.tdlib.TdLibChat
import com.example.tdlib.TdLibConnectionState
import com.example.tdlib.TdLibContact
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
    val isTelegramReady: Boolean = false,
    val accountLabel: String = "Sign in to Telegram",
    val connectionState: TdLibConnectionState = TdLibConnectionState.UNKNOWN,
    val telegramCapability: TdLibCallCapabilityStatus = TdLibCallCapabilityStatus(),
    val searchQuery: String = "",
    val callableContacts: List<TdLibContact> = emptyList(),
    val recentVoiceChats: List<ChatSummary> = emptyList()
)

@HiltViewModel
class CallsViewModel @Inject constructor(
    private val telegramRepository: TelegramRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")

    val uiState: StateFlow<CallsUiState> = combine<Any?, CallsUiState>(
        telegramRepository.authState,
        telegramRepository.connectionState,
        telegramRepository.callCapabilityStatus,
        telegramRepository.contacts,
        telegramRepository.chats,
        searchQuery
    ) { values ->
        val auth = values[0] as TdLibAuthState
        val conn = values[1] as TdLibConnectionState
        val capability = values[2] as TdLibCallCapabilityStatus
        @Suppress("UNCHECKED_CAST")
        val contacts = values[3] as List<TdLibContact>
        @Suppress("UNCHECKED_CAST")
        val chats = values[4] as List<TdLibChat>
        val query = values[5] as String

        val ready = auth as? TdLibAuthState.Ready
        val trimmed = query.trim()
        val filteredContacts = contacts.filter { c ->
            !c.isBlocked && (
                trimmed.isEmpty() ||
                    c.displayName.contains(trimmed, ignoreCase = true) ||
                    c.phoneNumber.contains(trimmed, ignoreCase = true) ||
                    (c.username?.contains(trimmed, ignoreCase = true) == true)
                )
        }
        val voiceChats = chats
            .filter { !it.isArchived && it.chatType == ChatType.PRIVATE }
            .filter {
                trimmed.isEmpty() || it.title.contains(trimmed, ignoreCase = true)
            }
            .take(8)
            .map { it.toChatSummary() }

        CallsUiState(
            isTelegramReady = ready != null,
            accountLabel = ready?.let { "${it.userDisplayName} (${it.phoneMasked})" } ?: "Telegram sign-in required",
            connectionState = conn,
            telegramCapability = capability,
            searchQuery = query,
            callableContacts = filteredContacts,
            recentVoiceChats = voiceChats
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CallsUiState()
    )

    init {
        viewModelScope.launch {
            if (telegramRepository.authState.value is TdLibAuthState.Ready &&
                telegramRepository.contacts.value.isEmpty()
            ) {
                telegramRepository.loadContacts()
            }
        }
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun openContactChat(
        userId: Long,
        onChatReady: (ChatSummary) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            telegramRepository.openOrCreatePrivateChat(userId)
                .onSuccess { onChatReady(it.toChatSummary()) }
                .onFailure { onError(it.message ?: "Unable to open Telegram chat.") }
        }
    }

    fun startTelegramCall(
        userId: Long,
        isVideo: Boolean,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            telegramRepository.startTelegramCall(userId = userId, isVideo = isVideo)
                .onFailure { onError(it.message ?: "Unable to start Telegram call.") }
        }
    }

    fun startTelegramCallByPhone(
        rawPhone: String,
        isVideo: Boolean,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            telegramRepository.startTelegramCallByPhone(rawPhone = rawPhone, isVideo = isVideo)
                .onFailure { onError(it.message ?: "Unable to place Telegram call to $rawPhone.") }
        }
    }
}
