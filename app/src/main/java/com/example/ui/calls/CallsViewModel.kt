package com.example.ui.calls

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibCallCapabilityStatus
import com.example.tdlib.TdLibConnectionState
import com.example.tdlib.TelegramRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class CallsUiState(
    val isTelegramReady: Boolean = false,
    val accountLabel: String = "Sign in to Telegram",
    val connectionState: TdLibConnectionState = TdLibConnectionState.UNKNOWN,
    val telegramCapability: TdLibCallCapabilityStatus = TdLibCallCapabilityStatus()
)

@HiltViewModel
class CallsViewModel @Inject constructor(
    telegramRepository: TelegramRepository
) : ViewModel() {

    val uiState: StateFlow<CallsUiState> = combine(
        telegramRepository.authState,
        telegramRepository.connectionState,
        telegramRepository.callCapabilityStatus
    ) { auth, conn, capability ->
        val ready = auth as? TdLibAuthState.Ready
        CallsUiState(
            isTelegramReady = ready != null,
            accountLabel = ready?.let { "${it.userDisplayName} (${it.phoneMasked})" } ?: "Telegram sign-in required",
            connectionState = conn,
            telegramCapability = capability
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CallsUiState()
    )
}
