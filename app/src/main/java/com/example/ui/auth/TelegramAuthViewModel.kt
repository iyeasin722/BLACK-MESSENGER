package com.example.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibConnectionState
import com.example.tdlib.TdLibEnvironmentReport
import com.example.tdlib.TelegramRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TelegramAuthUiState(
    val authState: TdLibAuthState = TdLibAuthState.Uninitialized,
    val connectionState: TdLibConnectionState = TdLibConnectionState.UNKNOWN,
    val environment: TdLibEnvironmentReport? = null,
    val countryCodeInput: String = "+880",
    val phoneInput: String = "",
    val otpInput: String = "",
    val firstNameInput: String = "",
    val lastNameInput: String = "",
    val passwordInput: String = "",
    val isSubmitting: Boolean = false,
    val feedbackMessage: String? = null
) {
    fun buildE164Phone(): String {
        val rawPhone = phoneInput.trim().replace(Regex("[\\s()-]"), "")
        if (rawPhone.startsWith("+")) return rawPhone
        val cc = countryCodeInput.trim().let {
            if (it.startsWith("+")) it else "+$it"
        }.replace(Regex("[^+0-9]"), "")
        val digits = rawPhone.replace(Regex("[^0-9]"), "")
        return "$cc$digits"
    }
}

@HiltViewModel
class TelegramAuthViewModel @Inject constructor(
    private val telegramRepository: TelegramRepository
) : ViewModel() {

    private val countryCodeInput = MutableStateFlow("+880")
    private val phoneInput = MutableStateFlow("")
    private val otpInput = MutableStateFlow("")
    private val firstNameInput = MutableStateFlow("")
    private val lastNameInput = MutableStateFlow("")
    private val passwordInput = MutableStateFlow("")
    private val isSubmitting = MutableStateFlow(false)
    private val feedback = MutableStateFlow<String?>(null)

    val uiState: StateFlow<TelegramAuthUiState> = combine<Any?, TelegramAuthUiState>(
        telegramRepository.authState,
        telegramRepository.connectionState,
        telegramRepository.environmentReport,
        countryCodeInput,
        phoneInput,
        otpInput,
        firstNameInput,
        lastNameInput,
        passwordInput,
        isSubmitting,
        feedback
    ) { values ->
        TelegramAuthUiState(
            authState = values[0] as TdLibAuthState,
            connectionState = values[1] as TdLibConnectionState,
            environment = values[2] as TdLibEnvironmentReport,
            countryCodeInput = values[3] as String,
            phoneInput = values[4] as String,
            otpInput = values[5] as String,
            firstNameInput = values[6] as String,
            lastNameInput = values[7] as String,
            passwordInput = values[8] as String,
            isSubmitting = values[9] as Boolean,
            feedbackMessage = values[10] as String?
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TelegramAuthUiState()
    )

    init {
        viewModelScope.launch { telegramRepository.initializeClient() }
    }

    fun updateCountryCode(value: String) {
        countryCodeInput.value = value
    }

    fun updatePhone(value: String) {
        phoneInput.value = value
    }

    fun updateOtp(value: String) {
        otpInput.value = value
    }

    fun updateFirstName(value: String) {
        firstNameInput.value = value
    }

    fun updateLastName(value: String) {
        lastNameInput.value = value
    }

    fun updatePassword(value: String) {
        passwordInput.value = value
    }

    fun recheckEnvironment() {
        viewModelScope.launch {
            feedback.value = null
            telegramRepository.initializeClient(forceRestart = true)
        }
    }

    fun submitPhone() {
        val e164 = uiState.value.buildE164Phone()
        viewModelScope.launch {
            isSubmitting.value = true
            feedback.value = null
            val res = telegramRepository.submitPhoneNumber(e164)
            isSubmitting.value = false
            res.onFailure { feedback.value = it.message }
        }
    }

    fun submitOtp() {
        viewModelScope.launch {
            isSubmitting.value = true
            feedback.value = null
            val res = telegramRepository.submitAuthenticationCode(otpInput.value)
            isSubmitting.value = false
            res.onSuccess { otpInput.value = "" }
                .onFailure { feedback.value = it.message }
        }
    }

    fun resendCode() {
        viewModelScope.launch {
            isSubmitting.value = true
            feedback.value = null
            val res = telegramRepository.resendAuthenticationCode()
            isSubmitting.value = false
            feedback.value = res.fold(
                onSuccess = { "Requested a new Telegram verification code." },
                onFailure = { it.message }
            )
        }
    }

    fun submitRegistration() {
        viewModelScope.launch {
            isSubmitting.value = true
            feedback.value = null
            val res = telegramRepository.registerUser(firstNameInput.value, lastNameInput.value)
            isSubmitting.value = false
            res.onFailure { feedback.value = it.message }
        }
    }

    fun submitPassword() {
        viewModelScope.launch {
            isSubmitting.value = true
            feedback.value = null
            val res = telegramRepository.submitTwoFactorPassword(passwordInput.value)
            isSubmitting.value = false
            res.onSuccess { passwordInput.value = "" }
                .onFailure { feedback.value = it.message }
        }
    }

    fun logout() {
        viewModelScope.launch {
            isSubmitting.value = true
            feedback.value = null
            val res = telegramRepository.logOut()
            isSubmitting.value = false
            otpInput.value = ""
            passwordInput.value = ""
            res.onFailure { feedback.value = it.message }
        }
    }
}
