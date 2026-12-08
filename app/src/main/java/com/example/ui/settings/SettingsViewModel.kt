package com.example.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.data.local.UploadDao
import com.example.core.model.ThemePreference
import com.example.core.model.UserProfilePrefs
import com.example.core.security.KeystoreCryptoManager
import com.example.core.security.SecureTokenStore
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibConnectionState
import com.example.tdlib.TdLibEnvironmentProvider
import com.example.tdlib.TelegramAccountSummary
import com.example.tdlib.TelegramRepository
import com.example.tdlib.formatByteSize
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

data class SettingsUiState(
    val themePreference: ThemePreference = ThemePreference.DARK,
    val profile: UserProfilePrefs = UserProfilePrefs(),
    val telegramDisplayName: String = "Yeasin Ali",
    val telegramUsername: String? = null,
    val telegramPhoneMasked: String? = null,
    val telegramBio: String = "",
    val telegramPhotoPath: String? = null,
    val tdLibConnected: Boolean = false,
    val tdLibSummary: String = "Sign in with your Telegram phone number to connect",
    val isKeystoreReady: Boolean = false,
    val storageUsageLabel: String = "Calculating...",
    val isUpdatingProfile: Boolean = false,
    val statusMessage: String? = null,
    val accounts: List<TelegramAccountSummary> = emptyList(),
    val activeAccountId: String = TdLibEnvironmentProvider.DEFAULT_ACCOUNT_ID
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val tokenStore: SecureTokenStore,
    private val telegramRepository: TelegramRepository,
    private val keystoreCryptoManager: KeystoreCryptoManager,
    private val uploadDao: UploadDao
) : ViewModel() {

    private val storageLabel = MutableStateFlow("Calculating...")
    private val isUpdatingProfile = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine<Any?, SettingsUiState>(
        tokenStore.themePreferenceFlow,
        tokenStore.userProfilePrefsFlow,
        telegramRepository.authState,
        telegramRepository.connectionState,
        storageLabel,
        isUpdatingProfile,
        statusMessage,
        telegramRepository.accounts,
        telegramRepository.activeAccountId
    ) { values ->
        val theme = values[0] as ThemePreference
        val localProfile = values[1] as UserProfilePrefs
        val tdState = values[2] as TdLibAuthState
        val tdConn = values[3] as TdLibConnectionState
        val storage = values[4] as String
        val updating = values[5] as Boolean
        val feedback = values[6] as String?
        @Suppress("UNCHECKED_CAST")
        val accounts = values[7] as List<TelegramAccountSummary>
        val activeAccountId = values[8] as String

        val ready = tdState as? TdLibAuthState.Ready
        val tdSummary = when (tdState) {
            is TdLibAuthState.Ready -> "${tdState.userDisplayName} (${tdState.phoneMasked}) · ${tdConn.label}"
            is TdLibAuthState.WaitCode -> "Awaiting Telegram OTP (${tdState.phoneNumberMasked})"
            is TdLibAuthState.WaitEmailAddress -> "Awaiting Telegram account email address"
            is TdLibAuthState.WaitEmailCode -> "Awaiting email verification code"
            is TdLibAuthState.WaitPassword -> "Awaiting Telegram 2FA Password"
            is TdLibAuthState.EnvironmentIncomplete -> "Telegram API credentials required"
            else -> "TDLib MTProto (${tdConn.label}) · Tap to sign in"
        }

        SettingsUiState(
            themePreference = theme,
            profile = localProfile,
            telegramDisplayName = ready?.userDisplayName ?: localProfile.displayName,
            telegramUsername = ready?.username,
            telegramPhoneMasked = ready?.phoneMasked,
            telegramBio = ready?.bio?.takeIf { it.isNotBlank() } ?: localProfile.bio,
            telegramPhotoPath = ready?.profilePhotoPath,
            tdLibConnected = ready != null,
            tdLibSummary = tdSummary,
            isKeystoreReady = keystoreCryptoManager.isKeystoreReady(),
            storageUsageLabel = storage,
            isUpdatingProfile = updating,
            statusMessage = feedback,
            accounts = accounts,
            activeAccountId = activeAccountId
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(isKeystoreReady = keystoreCryptoManager.isKeystoreReady())
    )

    init {
        refreshStorageStats()
    }

    fun setThemePreference(preference: ThemePreference) {
        viewModelScope.launch {
            tokenStore.setThemePreference(preference)
        }
    }

    fun updateProfile(firstName: String, lastName: String, bio: String) {
        val cleanFirst = firstName.trim()
        val cleanLast = lastName.trim()
        val cleanBio = bio.trim()
        val fullName = listOf(cleanFirst, cleanLast).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Yeasin Ali" }
        viewModelScope.launch {
            isUpdatingProfile.value = true
            tokenStore.updateProfile(fullName, cleanBio)
            if (telegramRepository.authState.value is TdLibAuthState.Ready) {
                telegramRepository.updateProfileNameAndBio(
                    firstName = cleanFirst.ifBlank { fullName },
                    lastName = cleanLast,
                    bio = cleanBio
                ).onSuccess {
                    statusMessage.value = "Telegram profile updated."
                }.onFailure { err ->
                    statusMessage.value = err.message ?: "Saved locally, but Telegram profile update failed."
                }
            } else {
                statusMessage.value = "Local profile updated."
            }
            isUpdatingProfile.value = false
        }
    }

    fun uploadProfilePhoto(uri: Uri) {
        viewModelScope.launch {
            if (telegramRepository.authState.value !is TdLibAuthState.Ready) {
                statusMessage.value = "Sign in to Telegram first to update your cloud profile photo."
                return@launch
            }
            isUpdatingProfile.value = true
            telegramRepository.uploadProfilePhotoFromUri(uri)
                .onSuccess { statusMessage.value = "Telegram profile photo updated." }
                .onFailure { err -> statusMessage.value = err.message ?: "Failed to upload profile photo." }
            isUpdatingProfile.value = false
        }
    }

    fun refreshStorageStats() {
        viewModelScope.launch {
            val formatted = withContext(Dispatchers.IO) {
                val bytes = dirSize(context.cacheDir) + dirSize(context.filesDir)
                "${formatByteSize(bytes)} in local app storage"
            }
            storageLabel.value = formatted
        }
    }

    fun clearLocalCache() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                context.cacheDir?.listFiles()?.forEach { it.deleteRecursively() }
            }
            refreshStorageStats()
            statusMessage.value = "Cleared temporary app cache."
        }
    }

    fun clearFinishedUploads() {
        viewModelScope.launch {
            uploadDao.clearFinishedUploads()
            statusMessage.value = "Cleared finished transfer history."
        }
    }

    fun replayOnboarding(onNavigateOnboarding: () -> Unit) {
        viewModelScope.launch {
            tokenStore.setOnboardingCompleted(false)
            onNavigateOnboarding()
        }
    }

    fun logoutTelegram() {
        viewModelScope.launch {
            telegramRepository.logOut()
                .onSuccess {
                    statusMessage.value = "Signed out of Telegram session on this device."
                }
                .onFailure { err ->
                    statusMessage.value = err.message ?: "Unable to log out right now."
                }
        }
    }

    fun switchAccount(accountId: String) {
        viewModelScope.launch {
            telegramRepository.switchAccount(accountId)
            statusMessage.value = "Switched active Telegram account."
        }
    }

    fun removeAccount(accountId: String) {
        viewModelScope.launch {
            telegramRepository.removeAccount(accountId)
            statusMessage.value = "Removed Telegram account from this device."
        }
    }

    fun dismissStatusMessage() {
        statusMessage.value = null
    }

    private fun dirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf { dirSize(it) } ?: 0L
    }
}
