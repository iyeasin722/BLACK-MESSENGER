package com.example.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.core.designsystem.BannerTone
import com.example.core.designsystem.BlackMastheadBar
import com.example.core.designsystem.IntegrationBanner
import com.example.core.designsystem.SectionHeader
import com.example.core.model.UserProfilePrefs
import com.example.core.security.SecureTokenStore
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibNotificationScope
import com.example.tdlib.TdLibScopeNotificationConfig
import com.example.tdlib.TelegramRepository
import com.example.ui.theme.LocalBlackExtendedColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class NotificationSettingsUiState(
    val isSignedIn: Boolean = false,
    val isLoading: Boolean = false,
    val scopes: Map<TdLibNotificationScope, TdLibScopeNotificationConfig> = emptyMap(),
    val localPrefs: UserProfilePrefs = UserProfilePrefs(),
    val statusBanner: String? = null
)

@HiltViewModel
class NotificationSettingsViewModel @Inject constructor(
    private val telegramRepository: TelegramRepository,
    private val tokenStore: SecureTokenStore
) : ViewModel() {

    private val isLoading = MutableStateFlow(false)
    private val scopes = MutableStateFlow<Map<TdLibNotificationScope, TdLibScopeNotificationConfig>>(emptyMap())
    private val statusBanner = MutableStateFlow<String?>(null)

    val uiState: StateFlow<NotificationSettingsUiState> = combine(
        telegramRepository.authState,
        isLoading,
        scopes,
        tokenStore.userProfilePrefsFlow,
        statusBanner
    ) { auth, loading, scopeMap, prefs, banner ->
        NotificationSettingsUiState(
            isSignedIn = auth is TdLibAuthState.Ready,
            isLoading = loading,
            scopes = scopeMap,
            localPrefs = prefs,
            statusBanner = banner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NotificationSettingsUiState()
    )

    init {
        viewModelScope.launch {
            telegramRepository.authState.collect { auth ->
                if (auth is TdLibAuthState.Ready) {
                    refreshScopes()
                }
            }
        }
    }

    fun dismissBanner() {
        statusBanner.value = null
    }

    fun refreshScopes() {
        viewModelScope.launch {
            if (telegramRepository.authState.value !is TdLibAuthState.Ready) return@launch
            isLoading.value = true
            telegramRepository.loadScopeNotifications()
                .onSuccess { scopes.value = it }
                .onFailure { err -> statusBanner.value = err.message }
            isLoading.value = false
        }
    }

    fun updateScope(updated: TdLibScopeNotificationConfig) {
        viewModelScope.launch {
            val prev = scopes.value
            scopes.value = prev + (updated.scope to updated)
            telegramRepository.updateScopeNotification(updated)
                .onSuccess { statusBanner.value = "Updated ${updated.scope.label} notifications." }
                .onFailure { err ->
                    scopes.value = prev
                    statusBanner.value = err.message ?: "Failed to update notification scope."
                }
        }
    }

    fun updateLocalPrefs(messageAlerts: Boolean, uploadAlerts: Boolean, inAppSounds: Boolean) {
        viewModelScope.launch {
            tokenStore.updateNotificationSettings(messageAlerts, uploadAlerts, inAppSounds)
        }
    }
}

@Composable
fun NotificationSettingsScreen(
    onBack: () -> Unit,
    viewModel: NotificationSettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val ext = LocalBlackExtendedColors.current

    Scaffold(
        containerColor = ext.voidBackground,
        topBar = {
            BlackMastheadBar(
                title = "NOTIFICATIONS",
                subtitle = "TELEGRAM SCOPES & LOCAL ALERTS",
                showBack = true,
                onBack = onBack,
                backTestTag = "notifications_back_btn",
                actions = {
                    IconButton(
                        onClick = viewModel::refreshScopes,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh notification settings", tint = ext.cyanAccent)
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(ext.voidBackground),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.statusBanner != null) {
                    item {
                        IntegrationBanner(
                            title = "Notifications",
                            body = state.statusBanner!!,
                            tone = BannerTone.INFO,
                            onDismiss = viewModel::dismissBanner
                        )
                    }
                }

                item {
                    SectionHeader(title = "Local Client Preferences")
                }

                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, ext.cardBorder)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                            NotificationSwitchRow(
                                icon = Icons.Filled.Notifications,
                                title = "Incoming Message Banners",
                                subtitle = "Show foreground alerts for Telegram chats",
                                checked = state.localPrefs.messageAlertsEnabled,
                                onCheckedChange = {
                                    viewModel.updateLocalPrefs(
                                        messageAlerts = it,
                                        uploadAlerts = state.localPrefs.uploadNotificationsEnabled,
                                        inAppSounds = state.localPrefs.inAppSoundsEnabled
                                    )
                                },
                                testTag = "notif_messages_switch"
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                            NotificationSwitchRow(
                                icon = Icons.Filled.CloudUpload,
                                title = "Transfer Engine Alerts",
                                subtitle = "Report completed media uploads & downloads",
                                checked = state.localPrefs.uploadNotificationsEnabled,
                                onCheckedChange = {
                                    viewModel.updateLocalPrefs(
                                        messageAlerts = state.localPrefs.messageAlertsEnabled,
                                        uploadAlerts = it,
                                        inAppSounds = state.localPrefs.inAppSoundsEnabled
                                    )
                                },
                                testTag = "notif_uploads_switch"
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                            NotificationSwitchRow(
                                icon = Icons.Filled.VolumeUp,
                                title = "In-App Sounds",
                                subtitle = "Play feedback tones when sending messages",
                                checked = state.localPrefs.inAppSoundsEnabled,
                                onCheckedChange = {
                                    viewModel.updateLocalPrefs(
                                        messageAlerts = state.localPrefs.messageAlertsEnabled,
                                        uploadAlerts = state.localPrefs.uploadNotificationsEnabled,
                                        inAppSounds = it
                                    )
                                },
                                testTag = "notif_sounds_switch"
                            )
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "Telegram Scope Settings",
                        subtitle = if (state.isSignedIn) "Synced per chat category via TDLib" else "Sign in to Telegram to edit cloud scopes",
                        trailing = if (state.isLoading) {
                            { CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp) }
                        } else null
                    )
                }

                if (state.isSignedIn) {
                    items(TdLibNotificationScope.entries, key = { it.name }) { scope ->
                        val cfg = state.scopes[scope] ?: TdLibScopeNotificationConfig(
                            scope = scope,
                            isMuted = false,
                            showPreview = true,
                            disablePinned = false,
                            disableMentions = false
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = ext.cardSurface,
                            border = BorderStroke(1.dp, ext.cardBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = scope.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ext.cyanAccent,
                                    fontWeight = FontWeight.Bold
                                )
                                ScopeToggleRow(
                                    label = "Enable Notifications",
                                    checked = !cfg.isMuted,
                                    onCheckedChange = { enabled ->
                                        viewModel.updateScope(cfg.copy(isMuted = !enabled))
                                    }
                                )
                                ScopeToggleRow(
                                    label = "Message Preview",
                                    checked = cfg.showPreview,
                                    onCheckedChange = { preview ->
                                        viewModel.updateScope(cfg.copy(showPreview = preview))
                                    }
                                )
                                ScopeToggleRow(
                                    label = "Pinned Message Alerts",
                                    checked = !cfg.disablePinned,
                                    onCheckedChange = { pinned ->
                                        viewModel.updateScope(cfg.copy(disablePinned = !pinned))
                                    }
                                )
                                ScopeToggleRow(
                                    label = "Mention Alerts",
                                    checked = !cfg.disableMentions,
                                    onCheckedChange = { mentions ->
                                        viewModel.updateScope(cfg.copy(disableMentions = !mentions))
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val ext = LocalBlackExtendedColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = ext.cyanAccent, modifier = Modifier.size(21.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ext.subtleText)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun ScopeToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
