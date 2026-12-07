package com.example.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.model.ChatSummary
import com.example.core.model.ThemePreference
import com.example.core.model.UserProfilePrefs
import com.example.core.security.SecureTokenStore
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibChat
import com.example.tdlib.TdLibConnectionState
import com.example.tdlib.TdLibEnvironmentProvider
import com.example.tdlib.TelegramAccountSummary
import com.example.tdlib.TelegramRepository
import com.example.upload.UploadEngine
import com.example.upload.UploadState
import com.example.upload.UploadTaskUi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DrawerUiState(
    val displayName: String = "BLACK MESSENGER",
    val secondaryLine: String = "Tap to sign in to Telegram",
    val telegramStatus: String = "Connecting",
    val profilePhotoPath: String? = null,
    val isTelegramReady: Boolean = false,
    val themePreference: ThemePreference = ThemePreference.DARK,
    val activeUploads: Int = 0,
    val totalUnreadCount: Int = 0,
    val accounts: List<TelegramAccountSummary> = emptyList(),
    val activeAccountId: String = TdLibEnvironmentProvider.DEFAULT_ACCOUNT_ID
)

@HiltViewModel
class DrawerViewModel @Inject constructor(
    private val tokenStore: SecureTokenStore,
    private val telegramRepository: TelegramRepository,
    private val uploadEngine: UploadEngine
) : ViewModel() {

    val uiState: StateFlow<DrawerUiState> = combine<Any?, DrawerUiState>(
        tokenStore.userProfilePrefsFlow,
        tokenStore.themePreferenceFlow,
        telegramRepository.authState,
        telegramRepository.connectionState,
        uploadEngine.uploadsFlow,
        telegramRepository.accounts,
        telegramRepository.activeAccountId,
        telegramRepository.chats
    ) { values ->
        val profile = values[0] as UserProfilePrefs
        val theme = values[1] as ThemePreference
        val tdAuth = values[2] as TdLibAuthState
        val conn = values[3] as TdLibConnectionState
        @Suppress("UNCHECKED_CAST")
        val uploads = values[4] as List<UploadTaskUi>
        @Suppress("UNCHECKED_CAST")
        val accounts = values[5] as List<TelegramAccountSummary>
        val activeAccountId = values[6] as String
        @Suppress("UNCHECKED_CAST")
        val chats = values[7] as List<TdLibChat>

        val ready = tdAuth as? TdLibAuthState.Ready
        val name = ready?.userDisplayName?.takeIf { it.isNotBlank() } ?: profile.displayName
        val secondary = when {
            ready?.phoneMasked?.isNotBlank() == true && ready.username != null -> "${ready.phoneMasked} · @${ready.username}"
            ready?.phoneMasked?.isNotBlank() == true -> ready.phoneMasked
            ready?.username != null -> "@${ready.username}"
            else -> "Tap to sign in to Telegram"
        }
        val status = if (ready != null) conn.label else "Sign in required"
        val unreadCount = chats.filter { !it.isArchived }.sumOf { it.unreadCount }

        DrawerUiState(
            displayName = name,
            secondaryLine = secondary,
            telegramStatus = status,
            profilePhotoPath = ready?.profilePhotoPath,
            isTelegramReady = ready != null,
            themePreference = theme,
            activeUploads = uploads.count {
                it.state == UploadState.UPLOADING || it.state == UploadState.QUEUED
            },
            totalUnreadCount = unreadCount,
            accounts = accounts,
            activeAccountId = activeAccountId
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DrawerUiState()
    )

    fun switchAccount(accountId: String) {
        viewModelScope.launch {
            telegramRepository.switchAccount(accountId)
        }
    }

    fun startAddAccount(onReadyToNavigate: () -> Unit) {
        viewModelScope.launch {
            telegramRepository.startAddAccount()
            onReadyToNavigate()
        }
    }

    fun removeAccount(accountId: String) {
        viewModelScope.launch {
            telegramRepository.removeAccount(accountId)
        }
    }

    fun toggleLightDark(isCurrentlyDark: Boolean) {
        viewModelScope.launch {
            tokenStore.setThemePreference(
                if (isCurrentlyDark) ThemePreference.LIGHT else ThemePreference.DARK
            )
        }
    }

    fun markOnboardingCompleted() {
        viewModelScope.launch {
            tokenStore.setOnboardingCompleted(true)
        }
    }

    fun openSavedMessages(
        onChatReady: (ChatSummary) -> Unit,
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            telegramRepository.openSavedMessages()
                .onSuccess { onChatReady(it.toChatSummary()) }
                .onFailure { onError(it.message ?: "Sign in to Telegram to open Saved Messages.") }
        }
    }
}
