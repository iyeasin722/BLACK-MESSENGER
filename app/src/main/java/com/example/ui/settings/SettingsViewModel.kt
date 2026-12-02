package com.example.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.data.local.ChatDao
import com.example.core.data.local.UploadDao
import com.example.core.model.ThemePreference
import com.example.core.model.UserProfilePrefs
import com.example.core.security.KeystoreCryptoManager
import com.example.core.security.SecureTokenStore
import com.example.data.black.BlackRepository
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibClientGateway
import com.example.tdlib.TdLibConnectionState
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
import java.util.Locale
import javax.inject.Inject

data class SettingsUiState(
    val themePreference: ThemePreference = ThemePreference.DARK,
    val profile: UserProfilePrefs = UserProfilePrefs(),
    val blackUsername: String? = null,
    val blackBaseUrl: String = "",
    val tdLibConnected: Boolean = false,
    val tdLibSummary: String = "Configure my.telegram.org api_id/api_hash & phone OTP state",
    val isKeystoreReady: Boolean = false,
    val storageUsageLabel: String = "Calculating...",
    val statusMessage: String? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val tokenStore: SecureTokenStore,
    private val blackRepository: BlackRepository,
    private val tdLibGateway: TdLibClientGateway,
    private val keystoreCryptoManager: KeystoreCryptoManager,
    private val chatDao: ChatDao,
    private val uploadDao: UploadDao
) : ViewModel() {

    private val storageLabel = MutableStateFlow("0.0 MB local cache")
    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine<Any?, SettingsUiState>(
        tokenStore.themePreferenceFlow,
        tokenStore.userProfilePrefsFlow,
        blackRepository.activeUsernameFlow,
        blackRepository.baseUrlFlow,
        tdLibGateway.authState,
        tdLibGateway.connectionState,
        storageLabel,
        statusMessage
    ) { values ->
        val theme = values[0] as ThemePreference
        val profile = values[1] as UserProfilePrefs
        val username = values[2] as String?
        val baseUrl = values[3] as String
        val tdState = values[4] as TdLibAuthState
        val tdConn = values[5] as TdLibConnectionState
        val storage = values[6] as String
        val feedback = values[7] as String?

        val tdSummary = when (tdState) {
            is TdLibAuthState.Ready -> "${tdState.userDisplayName} (${tdState.phoneMasked}) · ${tdConn.label}"
            is TdLibAuthState.WaitCode -> "Awaiting Telegram OTP (${tdState.phoneNumberMasked})"
            is TdLibAuthState.WaitPassword -> "Awaiting Telegram 2FA Password"
            is TdLibAuthState.EnvironmentIncomplete -> "API keys required (my.telegram.org)"
            else -> "TDLib MTProto (${tdConn.label}) · Tap to sign in"
        }

        SettingsUiState(
            themePreference = theme,
            profile = profile,
            blackUsername = username,
            blackBaseUrl = baseUrl,
            tdLibConnected = tdState is TdLibAuthState.Ready,
            tdLibSummary = tdSummary,
            isKeystoreReady = keystoreCryptoManager.isKeystoreReady(),
            storageUsageLabel = storage,
            statusMessage = feedback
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

    fun updateProfile(displayName: String, bio: String) {
        viewModelScope.launch {
            tokenStore.updateProfile(displayName, bio)
            statusMessage.value = "Profile updated locally."
        }
    }

    fun updatePrivacy(readReceipts: Boolean, privacyShield: Boolean) {
        viewModelScope.launch {
            tokenStore.updatePrivacySettings(readReceipts, privacyShield)
        }
    }

    fun updateNotifications(messageAlerts: Boolean, uploadAlerts: Boolean, inAppSounds: Boolean) {
        viewModelScope.launch {
            tokenStore.updateNotificationSettings(messageAlerts, uploadAlerts, inAppSounds)
        }
    }

    fun refreshStorageStats() {
        viewModelScope.launch {
            val formatted = withContext(Dispatchers.IO) {
                val bytes = dirSize(context.cacheDir) + dirSize(context.filesDir)
                val mb = bytes / (1024.0 * 1024.0)
                if (mb >= 1.0) String.format(Locale.US, "%.2f MB in app storage", mb)
                else String.format(Locale.US, "%.1f KB in app storage", bytes / 1024.0)
            }
            storageLabel.value = formatted
        }
    }

    fun clearLocalCache() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                context.cacheDir?.listFiles()?.forEach { it.deleteRecursively() }
                chatDao.clearAllChats()
                chatDao.clearAllMessages()
            }
            refreshStorageStats()
            statusMessage.value = "Cleared local Room message cache and app temp cache."
        }
    }

    fun clearFinishedUploads() {
        viewModelScope.launch {
            uploadDao.clearFinishedUploads()
            statusMessage.value = "Cleared completed and cancelled upload history."
        }
    }

    fun replayOnboarding(onNavigateOnboarding: () -> Unit) {
        viewModelScope.launch {
            tokenStore.setOnboardingCompleted(false)
            onNavigateOnboarding()
        }
    }

    fun logoutAllSessions() {
        viewModelScope.launch {
            blackRepository.logout()
            tdLibGateway.resetSession()
            statusMessage.value = "Signed out of BLACK & Telegram local sessions. Encrypted credentials cleared."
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
