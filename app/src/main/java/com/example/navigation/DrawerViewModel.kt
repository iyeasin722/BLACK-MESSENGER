package com.example.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.model.ThemePreference
import com.example.core.model.UserProfilePrefs
import com.example.core.security.SecureTokenStore
import com.example.data.black.BlackRepository
import com.example.tdlib.TdLibAuthState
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
    val displayName: String = "Yeasin Ali",
    val secondaryLine: String = "BLACK & Telegram Dual",
    val telegramStatus: String = "Telegram: Not signed in",
    val blackStatus: String = "BLACK: Signed out",
    val themePreference: ThemePreference = ThemePreference.DARK,
    val activeUploads: Int = 0
)

@HiltViewModel
class DrawerViewModel @Inject constructor(
    private val tokenStore: SecureTokenStore,
    private val blackRepository: BlackRepository,
    private val telegramRepository: TelegramRepository,
    private val uploadEngine: UploadEngine
) : ViewModel() {

    val uiState: StateFlow<DrawerUiState> = combine<Any?, DrawerUiState>(
        tokenStore.userProfilePrefsFlow,
        tokenStore.themePreferenceFlow,
        blackRepository.activeUsernameFlow,
        telegramRepository.authState,
        uploadEngine.uploadsFlow
    ) { values ->
        val profile = values[0] as UserProfilePrefs
        val theme = values[1] as ThemePreference
        val blackUser = values[2] as String?
        val tdAuth = values[3] as TdLibAuthState
        @Suppress("UNCHECKED_CAST")
        val uploads = values[4] as List<UploadTaskUi>

        val tgLine = when (tdAuth) {
            is TdLibAuthState.Ready -> tdAuth.phoneMasked.ifBlank { tdAuth.userDisplayName }
            else -> "Telegram: Setup / Sign in"
        }
        val blackLine = blackUser?.let { "@$it" } ?: "BLACK: Signed out"
        val secondary = when {
            tdAuth is TdLibAuthState.Ready && tdAuth.phoneMasked.isNotBlank() -> tdAuth.phoneMasked
            blackUser != null -> "@$blackUser"
            else -> "Powered by Yeasin XYZ"
        }

        DrawerUiState(
            displayName = profile.displayName,
            secondaryLine = secondary,
            telegramStatus = tgLine,
            blackStatus = blackLine,
            themePreference = theme,
            activeUploads = uploads.count {
                it.state == UploadState.UPLOADING || it.state == UploadState.QUEUED
            }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DrawerUiState()
    )

    fun toggleLightDark(isCurrentlyDark: Boolean) {
        viewModelScope.launch {
            tokenStore.setThemePreference(
                if (isCurrentlyDark) ThemePreference.LIGHT else ThemePreference.DARK
            )
        }
    }
}
