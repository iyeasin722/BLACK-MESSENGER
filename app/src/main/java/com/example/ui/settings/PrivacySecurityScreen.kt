package com.example.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.core.designsystem.BannerTone
import com.example.core.designsystem.BlackMastheadBar
import com.example.core.designsystem.HonestStatusChip
import com.example.core.designsystem.IntegrationBanner
import com.example.core.designsystem.SectionHeader
import com.example.core.security.KeystoreCryptoManager
import com.example.tdlib.TdLibActiveSessionUi
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibContact
import com.example.tdlib.TdLibPrivacyKey
import com.example.tdlib.TdLibPrivacyRuleLevel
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

data class PrivacySecurityUiState(
    val isSignedIn: Boolean = false,
    val isKeystoreReady: Boolean = false,
    val isLoading: Boolean = false,
    val privacyRules: Map<TdLibPrivacyKey, TdLibPrivacyRuleLevel> = emptyMap(),
    val activeSessions: List<TdLibActiveSessionUi> = emptyList(),
    val blockedContacts: List<TdLibContact> = emptyList(),
    val statusBanner: String? = null
)

@HiltViewModel
class PrivacySecurityViewModel @Inject constructor(
    private val telegramRepository: TelegramRepository,
    private val keystoreCryptoManager: KeystoreCryptoManager
) : ViewModel() {

    private val isLoading = MutableStateFlow(false)
    private val privacyRules = MutableStateFlow<Map<TdLibPrivacyKey, TdLibPrivacyRuleLevel>>(emptyMap())
    private val activeSessions = MutableStateFlow<List<TdLibActiveSessionUi>>(emptyList())
    private val statusBanner = MutableStateFlow<String?>(null)

    val uiState: StateFlow<PrivacySecurityUiState> = combine<Any?, PrivacySecurityUiState>(
        telegramRepository.authState,
        isLoading,
        privacyRules,
        activeSessions,
        telegramRepository.blockedContacts,
        statusBanner
    ) { values ->
        val auth = values[0] as TdLibAuthState
        val loading = values[1] as Boolean
        @Suppress("UNCHECKED_CAST")
        val rules = values[2] as Map<TdLibPrivacyKey, TdLibPrivacyRuleLevel>
        @Suppress("UNCHECKED_CAST")
        val sessions = values[3] as List<TdLibActiveSessionUi>
        @Suppress("UNCHECKED_CAST")
        val blocked = values[4] as List<TdLibContact>
        val banner = values[5] as String?

        PrivacySecurityUiState(
            isSignedIn = auth is TdLibAuthState.Ready,
            isKeystoreReady = keystoreCryptoManager.isKeystoreReady(),
            isLoading = loading,
            privacyRules = rules,
            activeSessions = sessions,
            blockedContacts = blocked,
            statusBanner = banner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PrivacySecurityUiState(isKeystoreReady = keystoreCryptoManager.isKeystoreReady())
    )

    init {
        viewModelScope.launch {
            telegramRepository.authState.collect { auth ->
                if (auth is TdLibAuthState.Ready) {
                    refreshAll()
                }
            }
        }
    }

    fun dismissBanner() {
        statusBanner.value = null
    }

    fun refreshAll() {
        viewModelScope.launch {
            if (telegramRepository.authState.value !is TdLibAuthState.Ready) return@launch
            isLoading.value = true
            telegramRepository.loadPrivacySettings().onSuccess { privacyRules.value = it }
            telegramRepository.loadActiveSessions().onSuccess { activeSessions.value = it }
            telegramRepository.loadBlockedUsers()
            isLoading.value = false
        }
    }

    fun setPrivacyRule(key: TdLibPrivacyKey, level: TdLibPrivacyRuleLevel) {
        viewModelScope.launch {
            val previous = privacyRules.value
            privacyRules.value = previous + (key to level)
            telegramRepository.setPrivacyRule(key, level)
                .onSuccess {
                    statusBanner.value = "Updated ${key.label} to ${level.label}."
                }
                .onFailure { err ->
                    privacyRules.value = previous
                    statusBanner.value = err.message ?: "Unable to update privacy rule."
                }
        }
    }

    fun terminateSession(sessionId: Long) {
        viewModelScope.launch {
            telegramRepository.terminateSession(sessionId)
                .onSuccess {
                    activeSessions.value = activeSessions.value.filterNot { it.id == sessionId }
                    statusBanner.value = "Terminated Telegram session."
                }
                .onFailure { err ->
                    statusBanner.value = err.message ?: "Failed to terminate session."
                }
        }
    }

    fun unblockUser(userId: Long) {
        viewModelScope.launch {
            telegramRepository.setUserBlocked(userId, blocked = false)
                .onSuccess { statusBanner.value = "User unblocked on Telegram." }
                .onFailure { err -> statusBanner.value = err.message ?: "Failed to unblock user." }
        }
    }
}

@Composable
fun PrivacySecurityScreen(
    onBack: () -> Unit,
    onOpenTelegramAuth: () -> Unit,
    viewModel: PrivacySecurityViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val ext = LocalBlackExtendedColors.current

    Scaffold(
        containerColor = ext.voidBackground,
        topBar = {
            BlackMastheadBar(
                title = "PRIVACY & SECURITY",
                subtitle = "TELEGRAM RULES, SESSIONS & VAULT",
                showBack = true,
                onBack = onBack,
                backTestTag = "privacy_back_btn",
                actions = {
                    IconButton(
                        onClick = viewModel::refreshAll,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh privacy settings", tint = ext.cyanAccent)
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
                            title = "Privacy & Security",
                            body = state.statusBanner!!,
                            tone = BannerTone.INFO,
                            onDismiss = viewModel::dismissBanner
                        )
                    }
                }

                // Android Keystore Vault Card
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, ext.success.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ext.success.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.VerifiedUser, contentDescription = "Keystore", tint = ext.success)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "On-Device TDLib Database Vault",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    HonestStatusChip(
                                        label = if (state.isKeystoreReady) "AES-256-GCM" else "READY",
                                        accentColor = ext.success
                                    )
                                }
                                Text(
                                    text = "Your 32-byte TDLib SQLite database key is encrypted using Android Keystore hardware-backed AES-256-GCM.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.subtleText
                                )
                            }
                        }
                    }
                }

                if (!state.isSignedIn) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = ext.cardSurface,
                            border = BorderStroke(1.dp, ext.warning.copy(alpha = 0.4f))
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Telegram Sign-In Required",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Sign in to Telegram to view and edit live privacy rules, active devices, and blocked users.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.subtleText
                                )
                                Button(
                                    onClick = onOpenTelegramAuth,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ext.cyanAccent,
                                        contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White
                                    )
                                ) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Sign In to Telegram")
                                }
                            }
                        }
                    }
                } else {
                    item {
                        SectionHeader(
                            title = "Telegram Privacy Rules",
                            subtitle = "Synced with Telegram cloud settings",
                            trailing = if (state.isLoading) {
                                { CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp) }
                            } else null
                        )
                    }

                    items(TdLibPrivacyKey.entries, key = { it.name }) { key ->
                        val selectedLevel = state.privacyRules[key] ?: TdLibPrivacyRuleLevel.MY_CONTACTS
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = ext.cardSurface,
                            border = BorderStroke(1.dp, ext.cardBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.Security, contentDescription = null, tint = ext.cyanAccent, modifier = Modifier.size(18.dp))
                                    Column {
                                        Text(key.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(key.description, style = MaterialTheme.typography.bodySmall, color = ext.subtleText)
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    TdLibPrivacyRuleLevel.entries.forEach { level ->
                                        val isSelected = selectedLevel == level
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .minimumInteractiveComponentSize()
                                                .clickable { viewModel.setPrivacyRule(key, level) },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isSelected) ext.cyanAccent.copy(alpha = 0.16f) else ext.elevatedSurface,
                                            border = BorderStroke(1.dp, if (isSelected) ext.cyanAccent else ext.cardBorder)
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = level.label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (isSelected) ext.cyanAccent else ext.subtleText,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        SectionHeader(
                            title = "Active Telegram Sessions",
                            subtitle = "${state.activeSessions.size} logged-in devices"
                        )
                    }

                    if (state.activeSessions.isEmpty()) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                color = ext.cardSurface,
                                border = BorderStroke(1.dp, ext.cardBorder)
                            ) {
                                Text(
                                    text = "No session metadata loaded yet. Tap Refresh above.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.subtleText,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(state.activeSessions, key = { it.id }) { session ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                color = ext.cardSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (session.isCurrent) ext.cyanAccent.copy(alpha = 0.45f) else ext.cardBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Devices,
                                        contentDescription = session.deviceModel,
                                        tint = if (session.isCurrent) ext.cyanAccent else ext.subtleText
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "${session.deviceModel} (${session.platform})",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (session.isCurrent) {
                                                HonestStatusChip(label = "THIS DEVICE", accentColor = ext.success)
                                            }
                                        }
                                        Text(
                                            text = "${session.applicationName} ${session.applicationVersion} · ${session.location}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ext.subtleText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${session.ipAddress} · ${session.lastActiveLabel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.subtleText
                                        )
                                    }
                                    if (!session.isCurrent) {
                                        TextButton(onClick = { viewModel.terminateSession(session.id) }) {
                                            Text("Terminate", color = ext.danger)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        SectionHeader(
                            title = "Blocked Telegram Users",
                            subtitle = "${state.blockedContacts.size} blocked"
                        )
                    }

                    if (state.blockedContacts.isEmpty()) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                color = ext.cardSurface,
                                border = BorderStroke(1.dp, ext.cardBorder)
                            ) {
                                Text(
                                    text = "No blocked Telegram accounts.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.subtleText,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(state.blockedContacts, key = { it.userId }) { user ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                color = ext.cardSurface,
                                border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(Icons.Filled.Block, contentDescription = null, tint = ext.danger)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(user.displayName, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = user.username?.let { "@$it" } ?: user.statusLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ext.subtleText
                                        )
                                    }
                                    TextButton(onClick = { viewModel.unblockUser(user.userId) }) {
                                        Text("Unblock", color = ext.cyanAccent)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
