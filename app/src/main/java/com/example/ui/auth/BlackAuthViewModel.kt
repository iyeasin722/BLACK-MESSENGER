package com.example.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.security.SecureTokenStore
import com.example.data.black.BlackRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BlackAuthUiState(
    val isRegisterMode: Boolean = false,
    val baseUrl: String = "https://api.blackmessenger.example.com",
    val username: String = "",
    val email: String = "",
    val displayName: String = "",
    val password: String = "",
    val signedInUsername: String? = null,
    val wsConnected: Boolean = false,
    val isSubmitting: Boolean = false,
    val statusMessage: String? = null,
    val isError: Boolean = false
)

@HiltViewModel
class BlackAuthViewModel @Inject constructor(
    private val blackRepository: BlackRepository,
    private val tokenStore: SecureTokenStore
) : ViewModel() {

    private val isRegisterMode = MutableStateFlow(false)
    private val baseUrlInput = MutableStateFlow("")
    private val username = MutableStateFlow("")
    private val email = MutableStateFlow("")
    private val displayName = MutableStateFlow("")
    private val password = MutableStateFlow("")
    private val isSubmitting = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val isError = MutableStateFlow(false)

    val uiState: StateFlow<BlackAuthUiState> = combine<Any?, BlackAuthUiState>(
        isRegisterMode,
        blackRepository.baseUrlFlow,
        baseUrlInput,
        username,
        email,
        displayName,
        password,
        blackRepository.activeUsernameFlow,
        blackRepository.wsConnectedFlow,
        isSubmitting,
        statusMessage,
        isError
    ) { values ->
        val storedUrl = values[1] as String
        val overrideUrl = values[2] as String
        BlackAuthUiState(
            isRegisterMode = values[0] as Boolean,
            baseUrl = overrideUrl.ifBlank { storedUrl },
            username = values[3] as String,
            email = values[4] as String,
            displayName = values[5] as String,
            password = values[6] as String,
            signedInUsername = values[7] as String?,
            wsConnected = values[8] as Boolean,
            isSubmitting = values[9] as Boolean,
            statusMessage = values[10] as String?,
            isError = values[11] as Boolean
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BlackAuthUiState()
    )

    fun setRegisterMode(register: Boolean) {
        isRegisterMode.value = register
        statusMessage.value = null
    }

    fun updateBaseUrl(value: String) {
        baseUrlInput.value = value
    }

    fun updateUsername(value: String) {
        username.value = value
    }

    fun updateEmail(value: String) {
        email.value = value
    }

    fun updateDisplayName(value: String) {
        displayName.value = value
    }

    fun updatePassword(value: String) {
        password.value = value
    }

    fun saveEndpointUrl() {
        viewModelScope.launch {
            val candidate = baseUrlInput.value.trim()
            runCatching { tokenStore.setBlackBaseUrl(candidate) }
                .onSuccess {
                    isError.value = false
                    statusMessage.value = "Updated HTTPS endpoint to $candidate"
                }
                .onFailure {
                    isError.value = true
                    statusMessage.value = it.message
                }
        }
    }

    fun submit() {
        val state = uiState.value
        if (state.username.isBlank() || state.password.length < 8) {
            isError.value = true
            statusMessage.value = "Enter a username and a password of at least 8 characters."
            return
        }
        viewModelScope.launch {
            isSubmitting.value = true
            statusMessage.value = null
            val result = if (state.isRegisterMode) {
                blackRepository.register(
                    username = state.username,
                    email = state.email,
                    displayName = state.displayName.ifBlank { state.username },
                    password = state.password
                )
            } else {
                blackRepository.login(
                    identifier = state.username,
                    password = state.password
                )
            }
            isSubmitting.value = false
            result.onSuccess { user ->
                isError.value = false
                password.value = ""
                statusMessage.value = "Authenticated @${user.username}. Tokens encrypted in Android Keystore."
            }.onFailure { err ->
                isError.value = true
                statusMessage.value = "Server request failed (${err.message}). Ensure BLACK Node.js backend is deployed at ${state.baseUrl}."
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            blackRepository.logout()
            isError.value = false
            statusMessage.value = "Signed out of BLACK Mode and cleared encrypted JWT session."
        }
    }
}
