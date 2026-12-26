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
import com.example.tdlib.CountryCodeCatalog
import com.example.tdlib.CountryDialEntry
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibConnectionState
import com.example.tdlib.TdLibDtoMappers
import com.example.tdlib.TdLibEnvironmentProvider
import com.example.tdlib.TdLibProfilePostsUi
import com.example.tdlib.TdLibProfileStoryUi
import com.example.tdlib.TelegramAccountSummary
import com.example.tdlib.TelegramRepository
import com.example.tdlib.formatByteSize
import com.example.tdlib.parseTdLibAuthError
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import javax.inject.Inject

private data class SettingsAuthFormState(
    val selectedCountry: CountryDialEntry = CountryCodeCatalog.defaultCountry,
    val phoneInput: String = "",
    val otpInput: String = "",
    val twoFactorPasswordInput: String = "",
    val emailInput: String = "",
    val emailCodeInput: String = "",
    val regFirstNameInput: String = "",
    val regLastNameInput: String = "",
    val resendCountdownSec: Int = 0,
    val isAuthSubmitting: Boolean = false,
    val authErrorMessage: String? = null
)

data class SettingsUiState(
    val themePreference: ThemePreference = ThemePreference.DARK,
    val profile: UserProfilePrefs = UserProfilePrefs(),
    val telegramDisplayName: String = "Yeasin Ali",
    val telegramUserId: Long = 0L,
    val telegramUsername: String? = null,
    val telegramPhoneMasked: String? = null,
    val telegramBio: String = "",
    val telegramPhotoPath: String? = null,
    val telegramIsPremium: Boolean = false,
    val telegramBirthdate: TdLibAuthState.BirthdateValue? = null,
    val telegramBirthdateLabel: String? = null,
    val profilePosts: TdLibProfilePostsUi = TdLibProfilePostsUi(),
    val tdLibConnected: Boolean = false,
    val tdLibSummary: String = "Sign in with your Telegram phone number to connect",
    val tdAuthState: TdLibAuthState = TdLibAuthState.Uninitialized,
    val tdConnectionLabel: String = TdLibConnectionState.UNKNOWN.label,
    val selectedCountry: CountryDialEntry = CountryCodeCatalog.defaultCountry,
    val phoneInput: String = "",
    val otpInput: String = "",
    val twoFactorPasswordInput: String = "",
    val emailInput: String = "",
    val emailCodeInput: String = "",
    val regFirstNameInput: String = "",
    val regLastNameInput: String = "",
    val resendCountdownSec: Int = 0,
    val isAuthSubmitting: Boolean = false,
    val authErrorMessage: String? = null,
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

    private val selectedCountry = MutableStateFlow(CountryCodeCatalog.defaultCountry)
    private val phoneInput = MutableStateFlow("")
    private val otpInput = MutableStateFlow("")
    private val twoFactorPasswordInput = MutableStateFlow("")
    private val emailInput = MutableStateFlow("")
    private val emailCodeInput = MutableStateFlow("")
    private val regFirstNameInput = MutableStateFlow("")
    private val regLastNameInput = MutableStateFlow("")
    private val resendCountdown = MutableStateFlow(0)
    private val isAuthSubmitting = MutableStateFlow(false)
    private val authErrorMessage = MutableStateFlow<String?>(null)

    private var otpCountdownJob: Job? = null
    private var observedAccountId: String? = null

    private val authFormStateFlow = combine<Any?, SettingsAuthFormState>(
        selectedCountry,
        phoneInput,
        otpInput,
        twoFactorPasswordInput,
        emailInput,
        emailCodeInput,
        regFirstNameInput,
        regLastNameInput,
        resendCountdown,
        isAuthSubmitting,
        authErrorMessage
    ) { values ->
        SettingsAuthFormState(
            selectedCountry = values[0] as CountryDialEntry,
            phoneInput = values[1] as String,
            otpInput = values[2] as String,
            twoFactorPasswordInput = values[3] as String,
            emailInput = values[4] as String,
            emailCodeInput = values[5] as String,
            regFirstNameInput = values[6] as String,
            regLastNameInput = values[7] as String,
            resendCountdownSec = values[8] as Int,
            isAuthSubmitting = values[9] as Boolean,
            authErrorMessage = values[10] as String?
        )
    }

    val uiState: StateFlow<SettingsUiState> = combine<Any?, SettingsUiState>(
        tokenStore.themePreferenceFlow,
        tokenStore.userProfilePrefsFlow,
        telegramRepository.authState,
        telegramRepository.connectionState,
        storageLabel,
        isUpdatingProfile,
        statusMessage,
        telegramRepository.accounts,
        telegramRepository.activeAccountId,
        telegramRepository.ownProfilePosts,
        authFormStateFlow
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
        val ownPosts = values[9] as TdLibProfilePostsUi
        val authForm = values[10] as SettingsAuthFormState

        val ready = tdState as? TdLibAuthState.Ready
        val tdSummary = when (tdState) {
            is TdLibAuthState.Ready -> "${tdState.userDisplayName} (${tdState.phoneMasked}) · ${tdConn.label}"
            is TdLibAuthState.WaitPhoneNumber -> "Enter Telegram phone number to sign in"
            is TdLibAuthState.WaitCode -> "Awaiting verification code via ${tdState.deliveryMethod} (${tdState.phoneNumberMasked})"
            is TdLibAuthState.WaitEmailAddress -> "Awaiting Telegram account email address"
            is TdLibAuthState.WaitEmailCode -> "Awaiting email verification code"
            is TdLibAuthState.WaitRegistration -> "Complete Telegram account registration"
            is TdLibAuthState.WaitPassword -> "Awaiting Telegram 2FA Password"
            is TdLibAuthState.EnvironmentIncomplete -> "Telegram API credentials required"
            else -> "TDLib MTProto (${tdConn.label}) · Sign in below"
        }

        SettingsUiState(
            themePreference = theme,
            profile = localProfile,
            telegramDisplayName = ready?.userDisplayName ?: localProfile.displayName,
            telegramUserId = ready?.userId ?: 0L,
            telegramUsername = ready?.username,
            telegramPhoneMasked = ready?.phoneMasked,
            telegramBio = ready?.bio?.takeIf { it.isNotBlank() } ?: localProfile.bio,
            telegramPhotoPath = ready?.profilePhotoPath,
            telegramIsPremium = ready?.isPremium == true,
            telegramBirthdate = ready?.birthdate,
            telegramBirthdateLabel = ready?.birthdateLabel,
            profilePosts = ownPosts,
            tdLibConnected = ready != null,
            tdLibSummary = tdSummary,
            tdAuthState = tdState,
            tdConnectionLabel = tdConn.label,
            selectedCountry = authForm.selectedCountry,
            phoneInput = authForm.phoneInput,
            otpInput = authForm.otpInput,
            twoFactorPasswordInput = authForm.twoFactorPasswordInput,
            emailInput = authForm.emailInput,
            emailCodeInput = authForm.emailCodeInput,
            regFirstNameInput = authForm.regFirstNameInput,
            regLastNameInput = authForm.regLastNameInput,
            resendCountdownSec = authForm.resendCountdownSec,
            isAuthSubmitting = authForm.isAuthSubmitting,
            authErrorMessage = authForm.authErrorMessage,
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
        viewModelScope.launch { telegramRepository.initializeClient() }
        viewModelScope.launch {
            telegramRepository.activeAccountId.collect { acctId ->
                val prev = observedAccountId
                observedAccountId = acctId
                if (prev != null && prev != acctId) {
                    resetAuthFormState()
                }
            }
        }
        viewModelScope.launch {
            var lastLoadedUserId = 0L
            telegramRepository.authState.collect { auth ->
                if (auth is TdLibAuthState.WaitCode) {
                    startResendCountdown(auth.timeoutSec.coerceAtLeast(0))
                } else {
                    otpCountdownJob?.cancel()
                    resendCountdown.value = 0
                }
                val ready = auth as? TdLibAuthState.Ready
                if (ready != null && ready.userId != 0L && ready.userId != lastLoadedUserId) {
                    lastLoadedUserId = ready.userId
                    authErrorMessage.value = null
                    telegramRepository.loadOwnProfilePosts()
                } else if (ready == null) {
                    lastLoadedUserId = 0L
                }
            }
        }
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

    fun updateBirthdate(day: Int, month: Int, year: Int) {
        viewModelScope.launch {
            if (telegramRepository.authState.value !is TdLibAuthState.Ready) {
                statusMessage.value = "Sign in to Telegram first to set your birthday."
                return@launch
            }
            isUpdatingProfile.value = true
            telegramRepository.updateBirthdate(day, month, year)
                .onSuccess {
                    statusMessage.value = if (day in 1..31 && month in 1..12) {
                        "Telegram birthday updated."
                    } else {
                        "Telegram birthday cleared."
                    }
                }
                .onFailure { err ->
                    statusMessage.value = err.message ?: "Unable to update birthday."
                }
            isUpdatingProfile.value = false
        }
    }

    fun loadOwnProfilePosts() {
        viewModelScope.launch {
            if (telegramRepository.authState.value is TdLibAuthState.Ready) {
                telegramRepository.loadOwnProfilePosts()
            }
        }
    }

    fun toggleOwnStoryArchived(story: TdLibProfileStoryUi) {
        viewModelScope.launch {
            telegramRepository.toggleStoryArchived(
                chatId = story.chatId,
                storyId = story.storyId,
                currentlyPosted = story.isPostedToProfile
            ).onSuccess {
                statusMessage.value = if (story.isPostedToProfile) {
                    "Moved post to Archived Posts."
                } else {
                    "Restored post to Profile Posts."
                }
            }.onFailure { err ->
                statusMessage.value = err.message ?: "Unable to update story archive state."
            }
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
            uploadDao.clearFinishedUploadsForAccount(telegramRepository.activeAccountId.value)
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

    fun selectAuthCountry(entry: CountryDialEntry) {
        selectedCountry.value = entry
        authErrorMessage.value = null
    }

    fun updateAuthPhone(value: String) {
        phoneInput.value = value
        authErrorMessage.value = null
    }

    fun updateAuthOtp(value: String) {
        val waitCode = telegramRepository.authState.value as? TdLibAuthState.WaitCode
        otpInput.value = if (waitCode?.isTextCode == true) {
            value.filter { it.isLetterOrDigit() || it == ' ' || it == '-' }.take(64)
        } else if (waitCode != null && waitCode.codeLength == 0) {
            value.filter { it.isDigit() }.take(20)
        } else {
            val maxLen = waitCode?.codeLength?.takeIf { it in 4..8 } ?: 8
            value.filter { it.isDigit() }.take(maxLen)
        }
        authErrorMessage.value = null
    }

    fun updateAuthPassword(value: String) {
        twoFactorPasswordInput.value = value
        authErrorMessage.value = null
    }

    fun updateAuthEmail(value: String) {
        emailInput.value = value.trim()
        authErrorMessage.value = null
    }

    fun updateAuthEmailCode(value: String) {
        emailCodeInput.value = value.filter { it.isLetterOrDigit() }.take(10)
        authErrorMessage.value = null
    }

    fun updateAuthRegistrationFirstName(value: String) {
        regFirstNameInput.value = value
        authErrorMessage.value = null
    }

    fun updateAuthRegistrationLastName(value: String) {
        regLastNameInput.value = value
        authErrorMessage.value = null
    }

    fun dismissAuthError() {
        authErrorMessage.value = null
    }

    fun submitTelegramPhoneNumber() {
        val formatted = CountryCodeCatalog.validateAndFormatE164(selectedCountry.value, phoneInput.value)
        val e164 = formatted.getOrElse { err ->
            authErrorMessage.value = err.message
            return
        }
        viewModelScope.launch {
            isAuthSubmitting.value = true
            authErrorMessage.value = null

            val current = telegramRepository.authState.value
            if (current is TdLibAuthState.Uninitialized ||
                current is TdLibAuthState.WaitTdlibParameters ||
                current is TdLibAuthState.Closed ||
                current is TdLibAuthState.Error
            ) {
                telegramRepository.initializeClient(
                    forceRestart = current is TdLibAuthState.Closed || current is TdLibAuthState.Error
                )
                withTimeoutOrNull(8_000L) {
                    telegramRepository.authState.first { state ->
                        state !is TdLibAuthState.Uninitialized &&
                            state !is TdLibAuthState.WaitTdlibParameters
                    }
                }
            }

            when (val settled = telegramRepository.authState.value) {
                is TdLibAuthState.EnvironmentIncomplete -> {
                    isAuthSubmitting.value = false
                    authErrorMessage.value = settled.detail
                    return@launch
                }
                is TdLibAuthState.Error -> {
                    isAuthSubmitting.value = false
                    authErrorMessage.value = settled.message
                    return@launch
                }
                is TdLibAuthState.Ready -> {
                    isAuthSubmitting.value = false
                    return@launch
                }
                TdLibAuthState.Uninitialized,
                TdLibAuthState.WaitTdlibParameters -> {
                    isAuthSubmitting.value = false
                    authErrorMessage.value = "Still connecting to Telegram TDLib. Please check your connection and try again."
                    return@launch
                }
                else -> Unit
            }

            val res = telegramRepository.submitPhoneNumber(e164)
            isAuthSubmitting.value = false
            res.onFailure { applyAuthError(it) }
        }
    }

    fun submitTelegramOtp() {
        viewModelScope.launch {
            isAuthSubmitting.value = true
            authErrorMessage.value = null
            val res = telegramRepository.submitAuthenticationCode(otpInput.value)
            isAuthSubmitting.value = false
            res.onSuccess {
                otpInput.value = ""
            }.onFailure { applyAuthError(it) }
        }
    }

    fun resendTelegramOtp() {
        val waitCode = telegramRepository.authState.value as? TdLibAuthState.WaitCode
        if (waitCode != null && !waitCode.canResend) {
            authErrorMessage.value = TdLibDtoMappers.formatNoResendExplanation(waitCode.deliveryMethod)
            return
        }
        if (resendCountdown.value > 0) return
        viewModelScope.launch {
            isAuthSubmitting.value = true
            authErrorMessage.value = null
            val res = telegramRepository.resendAuthenticationCode()
            isAuthSubmitting.value = false
            res.onSuccess {
                val nextMethod = waitCode?.nextDeliveryMethod
                statusMessage.value = if (!nextMethod.isNullOrBlank()) {
                    "Requested a new verification code via $nextMethod."
                } else {
                    "Requested a new Telegram verification code."
                }
            }.onFailure { applyAuthError(it) }
        }
    }

    fun editTelegramPhoneNumber() {
        viewModelScope.launch {
            authErrorMessage.value = null
            otpInput.value = ""
            telegramRepository.restartPendingPhoneLogin()
        }
    }

    fun submitTelegramEmail() {
        val email = emailInput.value.trim()
        if (!email.contains("@") || !email.contains(".")) {
            authErrorMessage.value = "Please enter a valid email address."
            return
        }
        viewModelScope.launch {
            isAuthSubmitting.value = true
            authErrorMessage.value = null
            val res = telegramRepository.submitAuthEmailAddress(email)
            isAuthSubmitting.value = false
            res.onFailure { applyAuthError(it) }
        }
    }

    fun submitTelegramEmailCode() {
        val code = emailCodeInput.value.trim()
        if (code.isEmpty()) {
            authErrorMessage.value = "Enter the verification code sent to your email."
            return
        }
        viewModelScope.launch {
            isAuthSubmitting.value = true
            authErrorMessage.value = null
            val res = telegramRepository.submitAuthEmailCode(code)
            isAuthSubmitting.value = false
            res.onSuccess { emailCodeInput.value = "" }
                .onFailure { applyAuthError(it) }
        }
    }

    fun submitTelegramRegistration() {
        if (regFirstNameInput.value.trim().isEmpty()) {
            authErrorMessage.value = "First name is required to register a Telegram account."
            return
        }
        viewModelScope.launch {
            isAuthSubmitting.value = true
            authErrorMessage.value = null
            val res = telegramRepository.registerUser(regFirstNameInput.value, regLastNameInput.value)
            isAuthSubmitting.value = false
            res.onFailure { applyAuthError(it) }
        }
    }

    fun submitTelegramTwoFactorPassword() {
        viewModelScope.launch {
            isAuthSubmitting.value = true
            authErrorMessage.value = null
            val res = telegramRepository.submitTwoFactorPassword(twoFactorPasswordInput.value)
            isAuthSubmitting.value = false
            res.onSuccess { twoFactorPasswordInput.value = "" }
                .onFailure { applyAuthError(it) }
        }
    }

    fun restartTdLibAuthSession() {
        viewModelScope.launch {
            authErrorMessage.value = null
            telegramRepository.initializeClient(forceRestart = true)
        }
    }

    fun startAddTelegramAccountInSettings() {
        viewModelScope.launch {
            resetAuthFormState()
            telegramRepository.startAddAccount()
        }
    }

    fun cancelAddTelegramAccountInSettings() {
        viewModelScope.launch {
            resetAuthFormState()
            telegramRepository.cancelPendingAddAccount()
        }
    }

    fun dismissStatusMessage() {
        statusMessage.value = null
    }

    private fun startResendCountdown(seconds: Int) {
        otpCountdownJob?.cancel()
        resendCountdown.value = seconds.coerceAtLeast(0)
        if (seconds <= 0) return
        otpCountdownJob = viewModelScope.launch {
            while (resendCountdown.value > 0) {
                delay(1_000L)
                resendCountdown.value = (resendCountdown.value - 1).coerceAtLeast(0)
            }
        }
    }

    private fun resetAuthFormState() {
        phoneInput.value = ""
        otpInput.value = ""
        twoFactorPasswordInput.value = ""
        emailInput.value = ""
        emailCodeInput.value = ""
        regFirstNameInput.value = ""
        regLastNameInput.value = ""
        authErrorMessage.value = null
    }

    private fun applyAuthError(t: Throwable?) {
        val parsed = parseTdLibAuthError(t?.message)
        authErrorMessage.value = parsed.userMessage
        if (parsed.retryAfterSeconds > 0) {
            startResendCountdown(parsed.retryAfterSeconds)
        }
    }

    private fun dirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf { dirSize(it) } ?: 0L
    }
}
