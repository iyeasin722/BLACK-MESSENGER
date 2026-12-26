package com.example.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.model.ChatMessage
import com.example.core.model.ChatSummary
import com.example.core.model.ThemePreference
import com.example.core.model.UserProfilePrefs
import com.example.core.security.AppLockManager
import com.example.core.security.AppLockUiState
import com.example.core.security.SecureTokenStore
import com.example.tdlib.ActiveCallUi
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibChat
import com.example.tdlib.TdLibConnectionState
import com.example.tdlib.TdLibEnvironmentProvider
import com.example.tdlib.TelegramAccountSummary
import com.example.tdlib.TelegramLinkResolution
import com.example.tdlib.TelegramRepository
import com.example.tdlib.TelegramWebAppLaunch
import com.example.upload.UploadEngine
import com.example.upload.UploadState
import com.example.upload.UploadTaskUi
import com.example.videoplayer.BlackVideoEngineManager
import com.example.videoplayer.BlackVideoItem
import com.example.videoplayer.VideoSourceType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.webrtc.VideoSink
import javax.inject.Inject

data class DrawerUiState(
    val displayName: String = "BLACK MESSENGER",
    val secondaryLine: String = "Sign in to Telegram",
    val telegramStatus: String = "Connecting",
    val profilePhotoPath: String? = null,
    val isTelegramReady: Boolean = false,
    val isPremium: Boolean = false,
    val authState: TdLibAuthState = TdLibAuthState.Uninitialized,
    val themePreference: ThemePreference = ThemePreference.DARK,
    val activeUploads: Int = 0,
    val totalUnreadCount: Int = 0,
    val accounts: List<TelegramAccountSummary> = emptyList(),
    val activeAccountId: String = TdLibEnvironmentProvider.DEFAULT_ACCOUNT_ID,
    val activeWebApp: TelegramWebAppLaunch? = null,
    val activeCall: ActiveCallUi? = null,
    val appLockState: AppLockUiState = AppLockUiState()
)

@HiltViewModel
class DrawerViewModel @Inject constructor(
    private val tokenStore: SecureTokenStore,
    private val telegramRepository: TelegramRepository,
    private val uploadEngine: UploadEngine,
    private val videoEngineManager: BlackVideoEngineManager,
    private val appLockManager: AppLockManager
) : ViewModel() {

    private val activeWebApp = MutableStateFlow<TelegramWebAppLaunch?>(null)

    val uiState: StateFlow<DrawerUiState> = combine<Any?, DrawerUiState>(
        tokenStore.userProfilePrefsFlow,
        tokenStore.themePreferenceFlow,
        telegramRepository.authState,
        telegramRepository.connectionState,
        uploadEngine.uploadsFlow,
        telegramRepository.accounts,
        telegramRepository.activeAccountId,
        telegramRepository.chats,
        activeWebApp,
        telegramRepository.activeCall,
        appLockManager.state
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
        val webLaunch = values[8] as TelegramWebAppLaunch?
        val currentCall = values[9] as ActiveCallUi?
        val appLock = values[10] as AppLockUiState

        val ready = tdAuth as? TdLibAuthState.Ready
        val name = ready?.userDisplayName?.takeIf { it.isNotBlank() } ?: profile.displayName
        val secondary = when {
            ready?.phoneMasked?.isNotBlank() == true && ready.username != null -> "${ready.phoneMasked} · @${ready.username}"
            ready?.phoneMasked?.isNotBlank() == true -> ready.phoneMasked
            ready?.username != null -> "@${ready.username}"
            else -> "Sign in to Telegram"
        }
        val status = if (ready != null) conn.label else "Sign in required"
        val unreadCount = chats.filter { !it.isArchived }.sumOf { it.unreadCount }

        DrawerUiState(
            displayName = name,
            secondaryLine = secondary,
            telegramStatus = status,
            profilePhotoPath = ready?.profilePhotoPath,
            isTelegramReady = ready != null,
            isPremium = ready?.isPremium == true,
            authState = tdAuth,
            themePreference = theme,
            activeUploads = uploads.count {
                it.state == UploadState.UPLOADING || it.state == UploadState.QUEUED
            },
            totalUnreadCount = unreadCount,
            accounts = accounts,
            activeAccountId = activeAccountId,
            activeWebApp = webLaunch,
            activeCall = currentCall,
            appLockState = appLock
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
        onReadyToNavigate()
        viewModelScope.launch {
            telegramRepository.startAddAccount()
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

    fun openMiniAppOrLink(
        rawInput: String,
        onOpenChat: (ChatSummary) -> Unit,
        onNotice: (String) -> Unit = {},
        onFallbackExternal: (String) -> Unit = {}
    ) {
        val clean = rawInput.trim()
        if (clean.isEmpty()) return
        val normalized = if (!clean.startsWith("@") &&
            !clean.contains("://") &&
            !clean.startsWith("t.me/", ignoreCase = true) &&
            !clean.startsWith("telegram.me/", ignoreCase = true)
        ) {
            "https://$clean"
        } else {
            clean
        }
        viewModelScope.launch {
            telegramRepository.resolveAndOpenTelegramLink(normalized).onSuccess { res ->
                when (res) {
                    is TelegramLinkResolution.OpenChat -> {
                        if (!res.notice.isNullOrBlank()) {
                            onNotice(res.notice)
                        }
                        onOpenChat(res.chat)
                    }
                    is TelegramLinkResolution.OpenWebApp -> activeWebApp.value = res.launch
                    is TelegramLinkResolution.OpenExternalUrl -> {
                        activeWebApp.value = TelegramWebAppLaunch(
                            launchId = 0L,
                            url = res.url,
                            title = res.url.removePrefix("https://").removePrefix("http://").substringBefore("/")
                        )
                    }
                    is TelegramLinkResolution.Notice -> onNotice(res.message)
                }
            }.onFailure { err ->
                val isTelegramTarget = normalized.startsWith("@") ||
                    normalized.startsWith("tg://", ignoreCase = true) ||
                    normalized.contains("t.me/", ignoreCase = true) ||
                    normalized.contains("telegram.me/", ignoreCase = true) ||
                    normalized.contains("telegram.dog/", ignoreCase = true)
                if (isTelegramTarget) {
                    onNotice(err.message ?: "Unable to open Telegram link inside BLACK MESSENGER.")
                } else if (normalized.startsWith("https://") || normalized.startsWith("http://")) {
                    activeWebApp.value = TelegramWebAppLaunch(
                        launchId = 0L,
                        url = normalized,
                        title = normalized.removePrefix("https://").removePrefix("http://").substringBefore("/")
                    )
                } else {
                    onFallbackExternal(normalized)
                }
            }
        }
    }

    fun sendWebAppData(data: String) {
        val current = activeWebApp.value
        val clean = data.trim()
        if (clean.isNotEmpty() && current != null && current.botUserId > 0L) {
            viewModelScope.launch {
                telegramRepository.openOrCreatePrivateChat(current.botUserId).onSuccess { chat ->
                    telegramRepository.sendTextMessage(chat.id, clean)
                }
                closeWebApp()
            }
        } else {
            closeWebApp()
        }
    }

    fun closeWebApp() {
        val current = activeWebApp.value
        activeWebApp.value = null
        if (current != null && current.launchId > 0L) {
            viewModelScope.launch {
                telegramRepository.closeBotWebApp(current.launchId)
            }
        }
    }

    fun acceptCall(callId: Int) {
        viewModelScope.launch {
            telegramRepository.acceptIncomingCall(callId)
        }
    }

    fun acceptCallVoiceOnly(callId: Int) {
        viewModelScope.launch {
            telegramRepository.acceptIncomingCallVoiceOnly(callId)
        }
    }

    fun endOrDeclineCall() {
        viewModelScope.launch {
            telegramRepository.endOrDeclineCall()
        }
    }

    fun toggleCallMute() = telegramRepository.toggleCallMute()

    fun toggleCallSpeaker() = telegramRepository.toggleCallSpeaker()

    fun toggleCallCamera() = telegramRepository.toggleCallCamera()

    fun switchCallCamera() = telegramRepository.switchCallCamera()

    fun attachCallVideoSinks(localSink: VideoSink?, remoteSink: VideoSink?) {
        telegramRepository.attachCallVideoSinks(localSink, remoteSink)
    }

    fun submitCallRating(callId: Int, rating: Int, comment: String) {
        viewModelScope.launch {
            telegramRepository.submitCallRating(callId, rating, comment)
        }
    }

    fun dismissCallOverlay() = telegramRepository.dismissCallOverlay()

    suspend fun verifyAndUnlockApp(pin: String): Boolean = appLockManager.verifyAndUnlock(pin)

    fun onAppBackgrounded() = appLockManager.onAppBackgrounded()

    fun openMessageVideoInPlayer(message: ChatMessage, chatTitle: String): String {
        val chatIdNum = message.chatId.toLongOrNull()
        val fileId = message.tdFileId
        val key = when {
            fileId != null && fileId > 0 -> "tg_${chatIdNum ?: 0L}_${message.numericId ?: message.id}_$fileId"
            !message.localFilePath.isNullOrBlank() -> "chat_local:${message.localFilePath}"
            else -> "msg:${message.chatId}:${message.id}"
        }
        val existingPath = message.localFilePath?.takeIf { java.io.File(it).exists() } ?: ""
        val item = BlackVideoItem(
            videoKey = key,
            sourceType = VideoSourceType.TELEGRAM_CHANNEL,
            title = message.attachmentName?.takeIf { it.isNotBlank() } ?: "Telegram Video",
            folderName = chatTitle.ifBlank { "Telegram Chat" },
            uriOrPath = existingPath,
            mimeType = message.attachmentMimeType ?: "video/mp4",
            durationMs = 0L,
            sizeBytes = message.attachmentSizeBytes ?: 0L,
            thumbnailPath = message.thumbnailLocalPath,
            telegramChatId = chatIdNum,
            telegramMessageId = message.numericId,
            telegramFileId = fileId,
            telegramChannelTitle = chatTitle,
            supportsStreaming = fileId != null && fileId > 0,
            isProtectedContent = message.hasProtectedContent,
            isOfflineSaved = false
        )
        videoEngineManager.openVideo(item)
        return key
    }
}
