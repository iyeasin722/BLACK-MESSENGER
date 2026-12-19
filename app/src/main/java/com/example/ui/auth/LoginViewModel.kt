package com.example.ui.auth

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tdlib.CountryCodeCatalog
import com.example.tdlib.CountryDialEntry
import com.example.tdlib.TdLibAuthError
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibConnectionState
import com.example.tdlib.TdLibDtoMappers
import com.example.tdlib.TdLibEnvironmentReport
import com.example.tdlib.TelegramAccountSummary
import com.example.tdlib.TelegramRepository
import com.example.tdlib.parseTdLibAuthError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/**
 * Shared UI state backing the unified Telegram TDLib authentication flow (Login & Onboarding).
 */
data class TelegramAuthUiState(
    val authState: TdLibAuthState = TdLibAuthState.Uninitialized,
    val connectionState: TdLibConnectionState = TdLibConnectionState.UNKNOWN,
    val environment: TdLibEnvironmentReport? = null,
    val selectedCountry: CountryDialEntry = CountryCodeCatalog.defaultCountry,
    val phoneInput: String = "",
    val otpInput: String = "",
    val resendCountdownSec: Int = 0,
    val firstNameInput: String = "",
    val lastNameInput: String = "",
    val passwordInput: String = "",
    val isRecoveryMode: Boolean = false,
    val recoveryEmailPattern: String? = null,
    val recoveryCodeInput: String = "",
    val newRecoveryPasswordInput: String = "",
    val newRecoveryHintInput: String = "",
    val isSubmitting: Boolean = false,
    val feedbackMessage: String? = null,
    val lastAuthError: TdLibAuthError? = null,
    val accounts: List<TelegramAccountSummary> = emptyList(),
    val activeAccountId: String = com.example.tdlib.TdLibEnvironmentProvider.DEFAULT_ACCOUNT_ID,
    val emailInput: String = "",
    val emailCodeInput: String = "",
    val pendingRegistrationPhotoUri: Uri? = null
) {
    val formattedPreviewE164: String
        get() = CountryCodeCatalog.validateAndFormatE164(selectedCountry, phoneInput)
            .getOrElse { "${selectedCountry.dialCode}${phoneInput.trim()}" }
}

/**
 * Unified ViewModel driving Telegram TDLib authentication across LoginScreen and OnboardingScreen:
 * WaitTdlibParameters -> WaitPhoneNumber -> WaitCode -> WaitRegistration / WaitPassword -> Ready.
 */
@HiltViewModel
class LoginViewModel @Inject constructor(
    private val telegramRepository: TelegramRepository
) : ViewModel() {

    private val selectedCountry = MutableStateFlow(CountryCodeCatalog.defaultCountry)
    private val phoneInput = MutableStateFlow("")
    private val otpInput = MutableStateFlow("")
    private val resendCountdown = MutableStateFlow(0)
    private val firstNameInput = MutableStateFlow("")
    private val lastNameInput = MutableStateFlow("")
    private val passwordInput = MutableStateFlow("")
    private val isRecoveryMode = MutableStateFlow(false)
    private val recoveryPattern = MutableStateFlow<String?>(null)
    private val recoveryCodeInput = MutableStateFlow("")
    private val newRecoveryPasswordInput = MutableStateFlow("")
    private val newRecoveryHintInput = MutableStateFlow("")
    private val isSubmitting = MutableStateFlow(false)
    private val feedback = MutableStateFlow<String?>(null)
    private val lastAuthError = MutableStateFlow<TdLibAuthError?>(null)
    private val emailInput = MutableStateFlow("")
    private val emailCodeInput = MutableStateFlow("")
    private val pendingRegistrationPhotoUri = MutableStateFlow<Uri?>(null)

    private var countdownJob: Job? = null
    private var observedAccountId: String? = null

    val uiState: StateFlow<TelegramAuthUiState> = combine<Any?, TelegramAuthUiState>(
        telegramRepository.authState,
        telegramRepository.connectionState,
        telegramRepository.environmentReport,
        selectedCountry,
        phoneInput,
        otpInput,
        resendCountdown,
        firstNameInput,
        lastNameInput,
        passwordInput,
        isRecoveryMode,
        recoveryPattern,
        recoveryCodeInput,
        newRecoveryPasswordInput,
        newRecoveryHintInput,
        isSubmitting,
        feedback,
        lastAuthError,
        telegramRepository.accounts,
        telegramRepository.activeAccountId,
        emailInput,
        emailCodeInput,
        pendingRegistrationPhotoUri
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        TelegramAuthUiState(
            authState = values[0] as TdLibAuthState,
            connectionState = values[1] as TdLibConnectionState,
            environment = values[2] as TdLibEnvironmentReport,
            selectedCountry = values[3] as CountryDialEntry,
            phoneInput = values[4] as String,
            otpInput = values[5] as String,
            resendCountdownSec = values[6] as Int,
            firstNameInput = values[7] as String,
            lastNameInput = values[8] as String,
            passwordInput = values[9] as String,
            isRecoveryMode = values[10] as Boolean,
            recoveryEmailPattern = values[11] as String?,
            recoveryCodeInput = values[12] as String,
            newRecoveryPasswordInput = values[13] as String,
            newRecoveryHintInput = values[14] as String,
            isSubmitting = values[15] as Boolean,
            feedbackMessage = values[16] as String?,
            lastAuthError = values[17] as TdLibAuthError?,
            accounts = values[18] as List<TelegramAccountSummary>,
            activeAccountId = values[19] as String,
            emailInput = values[20] as String,
            emailCodeInput = values[21] as String,
            pendingRegistrationPhotoUri = values[22] as Uri?
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TelegramAuthUiState()
    )

    init {
        viewModelScope.launch { telegramRepository.initializeClient() }
        viewModelScope.launch {
            telegramRepository.activeAccountId.collect { acctId ->
                val prev = observedAccountId
                observedAccountId = acctId
                if (prev != null && prev != acctId) {
                    resetTransientFormState()
                }
            }
        }
        viewModelScope.launch {
            telegramRepository.authState.collect { st ->
                if (st is TdLibAuthState.WaitCode) {
                    startResendCountdown(st.timeoutSec.coerceAtLeast(0))
                } else {
                    countdownJob?.cancel()
                    resendCountdown.value = 0
                    if (otpInput.value.isNotEmpty()) {
                        otpInput.value = ""
                    }
                }
                if (st !is TdLibAuthState.WaitPassword) {
                    isRecoveryMode.value = false
                    if (passwordInput.value.isNotEmpty()) passwordInput.value = ""
                    if (recoveryCodeInput.value.isNotEmpty()) recoveryCodeInput.value = ""
                    if (newRecoveryPasswordInput.value.isNotEmpty()) newRecoveryPasswordInput.value = ""
                    if (newRecoveryHintInput.value.isNotEmpty()) newRecoveryHintInput.value = ""
                }
                if (st is TdLibAuthState.Ready) {
                    val queuedUri = pendingRegistrationPhotoUri.value
                    if (queuedUri != null) {
                        pendingRegistrationPhotoUri.value = null
                        val uploadRes = telegramRepository.uploadProfilePhotoFromUri(queuedUri)
                        if (uploadRes.isFailure) {
                            feedback.value = parseTdLibAuthError(uploadRes.exceptionOrNull()?.message).userMessage
                        }
                    }
                }
            }
        }
    }

    fun selectCountry(entry: CountryDialEntry) {
        selectedCountry.value = entry
        feedback.value = null
        lastAuthError.value = null
    }

    fun updatePhone(value: String) {
        val resolved = CountryCodeCatalog.resolveCountryFromPastedE164(value, selectedCountry.value)
        if (resolved != null) {
            selectedCountry.value = resolved.first
            phoneInput.value = resolved.second
        } else {
            phoneInput.value = value
        }
        feedback.value = null
        lastAuthError.value = null
    }

    fun updateOtp(value: String) {
        val waitCode = telegramRepository.authState.value as? TdLibAuthState.WaitCode
        otpInput.value = if (waitCode?.isTextCode == true) {
            value.filter { it.isLetterOrDigit() || it == ' ' || it == '-' }.take(64)
        } else if (waitCode != null && waitCode.codeLength == 0) {
            value.filter { it.isDigit() }.take(20)
        } else {
            val maxLen = waitCode?.codeLength?.takeIf { it in 4..8 } ?: 8
            value.filter { it.isDigit() }.take(maxLen)
        }
        feedback.value = null
        lastAuthError.value = null
    }

    fun updateEmail(value: String) {
        emailInput.value = value.trim()
        feedback.value = null
        lastAuthError.value = null
    }

    fun updateEmailCode(value: String) {
        emailCodeInput.value = value.filter { it.isLetterOrDigit() }.take(10)
        feedback.value = null
        lastAuthError.value = null
    }

    fun updateFirstName(value: String) {
        firstNameInput.value = value
        feedback.value = null
        lastAuthError.value = null
    }

    fun updateLastName(value: String) {
        lastNameInput.value = value
        feedback.value = null
        lastAuthError.value = null
    }

    fun updatePassword(value: String) {
        passwordInput.value = value
        feedback.value = null
        lastAuthError.value = null
    }

    fun updateRecoveryCode(value: String) {
        recoveryCodeInput.value = value.trim()
    }

    fun updateNewRecoveryPassword(value: String) {
        newRecoveryPasswordInput.value = value
    }

    fun updateNewRecoveryHint(value: String) {
        newRecoveryHintInput.value = value
    }

    fun exitRecoveryMode() {
        isRecoveryMode.value = false
        feedback.value = null
    }

    fun recheckEnvironment() {
        viewModelScope.launch {
            feedback.value = null
            lastAuthError.value = null
            telegramRepository.initializeClient(forceRestart = true)
        }
    }

    fun editPhoneNumber() {
        viewModelScope.launch {
            feedback.value = null
            lastAuthError.value = null
            otpInput.value = ""
            telegramRepository.restartPendingPhoneLogin()
        }
    }

    fun startAddAccount() {
        viewModelScope.launch {
            resetTransientFormState()
            telegramRepository.startAddAccount()
        }
    }

    fun switchAccount(accountId: String) {
        viewModelScope.launch {
            feedback.value = null
            lastAuthError.value = null
            telegramRepository.switchAccount(accountId)
        }
    }

    fun removeAccount(accountId: String) {
        viewModelScope.launch {
            feedback.value = null
            telegramRepository.removeAccount(accountId)
        }
    }

    /**
     * Alias for callers (e.g. OnboardingScreen) that submit the phone number via TDLib.
     */
    fun submitPhone() = onNextClicked()

    /**
     * Triggered by the 'Next' button on LoginScreen.
     * Validates the phone number, ensures TDLib parameters have been initialized,
     * and dispatches setAuthenticationPhoneNumber(e164) to TDLib.
     */
    fun onNextClicked() {
        val formattedResult = CountryCodeCatalog.validateAndFormatE164(
            selectedCountry.value,
            phoneInput.value
        )
        val e164 = formattedResult.getOrElse { err ->
            feedback.value = err.message
            return
        }

        viewModelScope.launch {
            isSubmitting.value = true
            feedback.value = null
            lastAuthError.value = null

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
                    isSubmitting.value = false
                    feedback.value = settled.detail
                    return@launch
                }
                is TdLibAuthState.Error -> {
                    isSubmitting.value = false
                    feedback.value = settled.message
                    return@launch
                }
                is TdLibAuthState.Ready -> {
                    isSubmitting.value = false
                    return@launch
                }
                TdLibAuthState.Uninitialized,
                TdLibAuthState.WaitTdlibParameters -> {
                    isSubmitting.value = false
                    feedback.value = "Still connecting to Telegram TDLib. Please check your connection and tap Next again."
                    return@launch
                }
                else -> Unit
            }

            val res = telegramRepository.submitPhoneNumber(e164)
            isSubmitting.value = false
            res.onFailure { applyError(it) }
        }
    }

    fun submitOtp() {
        viewModelScope.launch {
            isSubmitting.value = true
            feedback.value = null
            lastAuthError.value = null
            val res = telegramRepository.submitAuthenticationCode(otpInput.value)
            isSubmitting.value = false
            res.onSuccess { otpInput.value = "" }
                .onFailure { err ->
                    otpInput.value = ""
                    applyError(err)
                }
        }
    }

    fun resendCode() {
        val waitCode = telegramRepository.authState.value as? TdLibAuthState.WaitCode
        if (waitCode != null && !waitCode.canResend) {
            feedback.value = TdLibDtoMappers.formatNoResendExplanation(waitCode.deliveryMethod)
            return
        }
        if (resendCountdown.value > 0) return
        viewModelScope.launch {
            isSubmitting.value = true
            feedback.value = null
            lastAuthError.value = null
            val res = telegramRepository.resendAuthenticationCode()
            isSubmitting.value = false
            res.onSuccess {
                val nextMethod = waitCode?.nextDeliveryMethod
                feedback.value = if (!nextMethod.isNullOrBlank()) {
                    "Requested a new verification code via $nextMethod."
                } else {
                    "Requested a new Telegram verification code."
                }
            }.onFailure { applyError(it) }
        }
    }

    fun submitEmail() {
        val email = emailInput.value.trim()
        if (!email.contains("@") || !email.contains(".")) {
            feedback.value = "Please enter a valid email address."
            return
        }
        viewModelScope.launch {
            isSubmitting.value = true
            feedback.value = null
            lastAuthError.value = null
            val res = telegramRepository.submitAuthEmailAddress(email)
            isSubmitting.value = false
            res.onFailure { applyError(it) }
        }
    }

    fun submitEmailCode() {
        val code = emailCodeInput.value.trim()
        if (code.isEmpty()) {
            feedback.value = "Enter the verification code sent to your email."
            return
        }
        viewModelScope.launch {
            isSubmitting.value = true
            feedback.value = null
            lastAuthError.value = null
            val res = telegramRepository.submitAuthEmailCode(code)
            isSubmitting.value = false
            res.onSuccess { emailCodeInput.value = "" }
                .onFailure { applyError(it) }
        }
    }

    fun submitRegistration() {
        if (firstNameInput.value.trim().isEmpty()) {
            feedback.value = "First name is required to register a Telegram account."
            return
        }
        viewModelScope.launch {
            isSubmitting.value = true
            feedback.value = null
            lastAuthError.value = null
            val res = telegramRepository.registerUser(firstNameInput.value, lastNameInput.value)
            isSubmitting.value = false
            res.onFailure { applyError(it) }
        }
    }

    fun uploadRegistrationProfilePhoto(uri: Uri) {
        if (telegramRepository.authState.value !is TdLibAuthState.Ready) {
            pendingRegistrationPhotoUri.value = uri
            feedback.value = "Photo selected — it will upload automatically once your account finishes signing up."
            lastAuthError.value = null
            return
        }
        viewModelScope.launch {
            isSubmitting.value = true
            feedback.value = null
            val res = telegramRepository.uploadProfilePhotoFromUri(uri)
            isSubmitting.value = false
            feedback.value = res.fold(
                onSuccess = { "Profile photo uploaded to Telegram." },
                onFailure = { parseTdLibAuthError(it.message).userMessage }
            )
        }
    }

    fun submitPassword() {
        viewModelScope.launch {
            isSubmitting.value = true
            feedback.value = null
            lastAuthError.value = null
            val res = telegramRepository.submitTwoFactorPassword(passwordInput.value)
            isSubmitting.value = false
            res.onSuccess { passwordInput.value = "" }
                .onFailure { err ->
                    passwordInput.value = ""
                    applyError(err)
                }
        }
    }

    fun startPasswordRecovery() {
        viewModelScope.launch {
            isSubmitting.value = true
            feedback.value = null
            val res = telegramRepository.requestPasswordRecovery()
            isSubmitting.value = false
            res.onSuccess { pattern ->
                recoveryPattern.value = pattern
                isRecoveryMode.value = true
                feedback.value = "Recovery code sent to ${pattern.ifBlank { "your recovery email" }}."
            }.onFailure { applyError(it) }
        }
    }

    fun submitPasswordRecovery() {
        val code = recoveryCodeInput.value.trim()
        if (code.isEmpty()) {
            feedback.value = "Enter the recovery code from your email."
            return
        }
        viewModelScope.launch {
            isSubmitting.value = true
            feedback.value = null
            val checkRes = telegramRepository.checkPasswordRecoveryCode(code)
            if (checkRes.isFailure) {
                isSubmitting.value = false
                applyError(checkRes.exceptionOrNull())
                return@launch
            }
            val resetRes = telegramRepository.recoverPassword(
                code = code,
                newPassword = newRecoveryPasswordInput.value,
                newHint = newRecoveryHintInput.value
            )
            isSubmitting.value = false
            resetRes.onSuccess {
                isRecoveryMode.value = false
                recoveryCodeInput.value = ""
                newRecoveryPasswordInput.value = ""
                newRecoveryHintInput.value = ""
            }.onFailure { applyError(it) }
        }
    }

    fun logout() {
        viewModelScope.launch {
            isSubmitting.value = true
            feedback.value = null
            lastAuthError.value = null
            val res = telegramRepository.logOut()
            isSubmitting.value = false
            otpInput.value = ""
            passwordInput.value = ""
            res.onFailure { applyError(it) }
        }
    }

    fun cancelPendingAddAccount() {
        viewModelScope.launch {
            telegramRepository.cancelPendingAddAccount()
        }
    }

    private fun startResendCountdown(seconds: Int) {
        countdownJob?.cancel()
        resendCountdown.value = seconds.coerceAtLeast(0)
        if (seconds <= 0) return
        countdownJob = viewModelScope.launch {
            while (resendCountdown.value > 0) {
                delay(1000L)
                resendCountdown.value = (resendCountdown.value - 1).coerceAtLeast(0)
            }
        }
    }

    private fun resetTransientFormState() {
        phoneInput.value = ""
        otpInput.value = ""
        firstNameInput.value = ""
        lastNameInput.value = ""
        passwordInput.value = ""
        isRecoveryMode.value = false
        recoveryPattern.value = null
        recoveryCodeInput.value = ""
        newRecoveryPasswordInput.value = ""
        newRecoveryHintInput.value = ""
        emailInput.value = ""
        emailCodeInput.value = ""
        pendingRegistrationPhotoUri.value = null
        feedback.value = null
        lastAuthError.value = null
    }

    private fun applyError(t: Throwable?) {
        val parsed = parseTdLibAuthError(t?.message)
        lastAuthError.value = parsed
        feedback.value = parsed.userMessage
        if (parsed.retryAfterSeconds > 0) {
            startResendCountdown(parsed.retryAfterSeconds)
        }
    }
}
