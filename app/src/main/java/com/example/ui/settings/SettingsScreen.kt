package com.example.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Architecture
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.core.designsystem.BannerTone
import com.example.core.designsystem.BlackMastheadBar
import com.example.core.designsystem.IntegrationBanner
import com.example.core.designsystem.SectionHeader
import com.example.core.model.ThemePreference
import com.example.ui.theme.BlackMessengerTheme
import com.example.ui.theme.LocalBlackExtendedColors
import com.example.ui.update.AppUpdateViewModel
import com.example.ui.update.SettingsSoftwareUpdateCard
import com.example.update.model.AppUpdateUiState

private enum class SettingsCategory(val label: String) {
    ALL("All"),
    UPDATES("Updates"),
    APPEARANCE("Appearance"),
    SECURITY("Security"),
    ALERTS("Alerts"),
    STORAGE("Storage")
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit = {},
    onOpenBlackAuth: () -> Unit,
    onOpenTelegramAuth: () -> Unit,
    onOpenUploadManager: () -> Unit,
    onOpenArchitecture: () -> Unit,
    onReplayOnboarding: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
    updateViewModel: AppUpdateViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val updateState by updateViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        updateViewModel.refreshInstallPermission()
    }

    SettingsContent(
        state = state,
        updateState = updateState,
        onBack = onBack,
        onThemeSelected = viewModel::setThemePreference,
        onUpdateProfile = viewModel::updateProfile,
        onUpdatePrivacy = viewModel::updatePrivacy,
        onUpdateNotifications = viewModel::updateNotifications,
        onClearLocalCache = viewModel::clearLocalCache,
        onClearFinishedUploads = viewModel::clearFinishedUploads,
        onLogout = viewModel::logoutAllSessions,
        onCheckForUpdates = updateViewModel::checkForUpdatesManual,
        onDownloadOrRetryUpdate = updateViewModel::startOrRetryDownload,
        onInstallUpdate = updateViewModel::installDownloadedApk,
        onGrantInstallPermission = {
            unknownSourcesLauncher.launch(updateViewModel.createUnknownSourcesSettingsIntent())
        },
        onOpenGitHubRepo = {
            val url = updateState.repoConfig.repositoryWebUrl
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
        },
        onUpdateRepoSlug = updateViewModel::updateRepositoryConfig,
        onOpenBlackAuth = onOpenBlackAuth,
        onOpenTelegramAuth = onOpenTelegramAuth,
        onOpenUploadManager = onOpenUploadManager,
        onOpenArchitecture = onOpenArchitecture,
        onReplayOnboarding = { viewModel.replayOnboarding(onReplayOnboarding) }
    )
}

@Composable
fun SettingsContent(
    state: SettingsUiState,
    updateState: AppUpdateUiState = AppUpdateUiState(),
    onBack: () -> Unit = {},
    onThemeSelected: (ThemePreference) -> Unit,
    onUpdateProfile: (String, String) -> Unit,
    onUpdatePrivacy: (Boolean, Boolean) -> Unit,
    onUpdateNotifications: (Boolean, Boolean, Boolean) -> Unit,
    onClearLocalCache: () -> Unit,
    onClearFinishedUploads: () -> Unit,
    onLogout: () -> Unit,
    onCheckForUpdates: () -> Unit = {},
    onDownloadOrRetryUpdate: () -> Unit = {},
    onInstallUpdate: () -> Unit = {},
    onGrantInstallPermission: () -> Unit = {},
    onOpenGitHubRepo: () -> Unit = {},
    onUpdateRepoSlug: (String, String) -> Unit = { _, _ -> },
    onOpenBlackAuth: () -> Unit,
    onOpenTelegramAuth: () -> Unit,
    onOpenUploadManager: () -> Unit,
    onOpenArchitecture: () -> Unit,
    onReplayOnboarding: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showLogoutConfirmDialog by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf(SettingsCategory.ALL) }

    Scaffold(
        containerColor = ext.voidBackground,
        topBar = {
            BlackMastheadBar(
                title = "BLACK SETTINGS",
                subtitle = "SYSTEM CONFIGURATION & VAULT",
                showBack = true,
                onBack = onBack,
                backTestTag = "settings_back_btn",
                actions = {
                    IconButton(
                        onClick = { showEditProfileDialog = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_edit_profile_btn")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit Profile", tint = ext.cyanAccent)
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Category Filter Capsules
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SettingsCategory.entries.forEach { cat ->
                            val selected = selectedCategory == cat
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .minimumInteractiveComponentSize()
                                    .clickable { selectedCategory = cat },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) ext.cyanAccent.copy(alpha = 0.16f) else ext.cardSurface,
                                border = BorderStroke(1.dp, if (selected) ext.cyanAccent else ext.cardBorder)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = cat.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) ext.cyanAccent else ext.subtleText,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.statusMessage != null) {
                    item {
                        IntegrationBanner(
                            title = "Settings Updated",
                            body = state.statusMessage,
                            tone = BannerTone.SECURITY
                        )
                    }
                }

                if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.UPDATES) {
                    item {
                        SectionHeader(title = "Software Updates (GitHub Releases)")
                        Spacer(modifier = Modifier.padding(top = 6.dp))
                        SettingsSoftwareUpdateCard(
                            state = updateState,
                            onCheckForUpdates = onCheckForUpdates,
                            onDownloadOrRetry = onDownloadOrRetryUpdate,
                            onInstallUpdate = onInstallUpdate,
                            onGrantInstallPermission = onGrantInstallPermission,
                            onOpenGitHubRepo = onOpenGitHubRepo,
                            onUpdateRepoSlug = onUpdateRepoSlug
                        )
                    }
                }

                if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.APPEARANCE) {
                    item {
                        SectionHeader(title = "Appearance & Engine Sessions")
                        Spacer(modifier = Modifier.padding(top = 6.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = ext.cardSurface,
                            border = BorderStroke(1.dp, ext.cardBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Outlined.Palette, contentDescription = null, tint = ext.cyanAccent)
                                    Text(
                                        text = "Visual Theme Mode",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ThemePreference.entries.forEach { pref ->
                                        val selected = state.themePreference == pref
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .minimumInteractiveComponentSize()
                                                .testTag("theme_chip_${pref.name.lowercase()}")
                                                .clickable { onThemeSelected(pref) },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (selected) ext.cyanAccent.copy(alpha = 0.16f) else ext.elevatedSurface,
                                            border = BorderStroke(1.dp, if (selected) ext.cyanAccent else ext.cardBorder)
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(vertical = 10.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = pref.label,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (selected) ext.cyanAccent else ext.subtleText,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            }
                                        }
                                    }
                                }

                                HorizontalDivider(thickness = 0.5.dp, color = ext.divider)

                                SettingsLinkRow(
                                    icon = Icons.Outlined.AlternateEmail,
                                    title = state.blackUsername?.let { "@$it" } ?: "BLACK Mode Account",
                                    subtitle = state.blackUsername?.let { "Connected to ${state.blackBaseUrl}" }
                                        ?: "Tap to sign in or register (${state.blackBaseUrl})",
                                    onClick = onOpenBlackAuth
                                )
                                HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                                SettingsLinkRow(
                                    icon = Icons.AutoMirrored.Outlined.Send,
                                    title = "Telegram Mode (TDLib MTProto)",
                                    subtitle = state.tdLibSummary,
                                    onClick = onOpenTelegramAuth
                                )
                            }
                        }
                    }
                }

                if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.ALERTS) {
                    item {
                        SectionHeader(title = "Signal Alerts & Audio")
                        Spacer(modifier = Modifier.padding(top = 6.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = ext.cardSurface,
                            border = BorderStroke(1.dp, ext.cardBorder)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                                SettingsSwitchRow(
                                    icon = Icons.Outlined.Notifications,
                                    title = "Incoming Message Alerts",
                                    subtitle = "Show banners for Telegram & BLACK chats",
                                    checked = state.profile.messageAlertsEnabled,
                                    onCheckedChange = { enabled ->
                                        onUpdateNotifications(
                                            enabled,
                                            state.profile.uploadNotificationsEnabled,
                                            state.profile.inAppSoundsEnabled
                                        )
                                    },
                                    testTag = "notif_messages_switch"
                                )
                                HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                                SettingsSwitchRow(
                                    icon = Icons.Outlined.CloudUpload,
                                    title = "Upload Progress Alerts",
                                    subtitle = "Report resumable Transfer Engine completions",
                                    checked = state.profile.uploadNotificationsEnabled,
                                    onCheckedChange = { enabled ->
                                        onUpdateNotifications(
                                            state.profile.messageAlertsEnabled,
                                            enabled,
                                            state.profile.inAppSoundsEnabled
                                        )
                                    },
                                    testTag = "notif_uploads_switch"
                                )
                                HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                                SettingsSwitchRow(
                                    icon = Icons.Outlined.Notifications,
                                    title = "In-App Sounds",
                                    subtitle = "Subtle feedback when sending drafts",
                                    checked = state.profile.inAppSoundsEnabled,
                                    onCheckedChange = { enabled ->
                                        onUpdateNotifications(
                                            state.profile.messageAlertsEnabled,
                                            state.profile.uploadNotificationsEnabled,
                                            enabled
                                        )
                                    },
                                    testTag = "notif_sounds_switch"
                                )
                            }
                        }
                    }
                }

                if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.SECURITY) {
                    item {
                        SectionHeader(title = "Privacy & Keystore Security")
                        Spacer(modifier = Modifier.padding(top = 6.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = ext.cardSurface,
                            border = BorderStroke(1.dp, ext.cardBorder)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                                SettingsSwitchRow(
                                    icon = Icons.Outlined.Security,
                                    title = "Send Read Receipts (BLACK Mode)",
                                    subtitle = "Share message read status on BLACK chats",
                                    checked = state.profile.readReceiptsEnabled,
                                    onCheckedChange = { enabled ->
                                        onUpdatePrivacy(enabled, state.profile.privacyShieldEnabled)
                                    },
                                    testTag = "privacy_read_receipts_switch"
                                )
                                HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                                SettingsSwitchRow(
                                    icon = Icons.Outlined.Lock,
                                    title = "Privacy Shield",
                                    subtitle = if (state.isKeystoreReady) {
                                        "Keystore AES-256-GCM active · Hide recents preview"
                                    } else {
                                        "Keep token & session screens shielded"
                                    },
                                    checked = state.profile.privacyShieldEnabled,
                                    onCheckedChange = { enabled ->
                                        onUpdatePrivacy(state.profile.readReceiptsEnabled, enabled)
                                    },
                                    testTag = "privacy_shield_switch"
                                )
                            }
                        }
                    }
                }

                if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.STORAGE) {
                    item {
                        SectionHeader(title = "Data & Local Cache")
                        Spacer(modifier = Modifier.padding(top = 6.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = ext.cardSurface,
                            border = BorderStroke(1.dp, ext.cardBorder)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                                SettingsLinkRow(
                                    icon = Icons.Outlined.Storage,
                                    title = "Storage Usage",
                                    subtitle = state.storageUsageLabel,
                                    onClick = onOpenUploadManager
                                )
                                HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                                SettingsLinkRow(
                                    icon = Icons.Outlined.DeleteSweep,
                                    title = "Clear Local Message & Temp Cache",
                                    subtitle = "Clears Room cached messages and temp files",
                                    testTag = "settings_clear_cache_btn",
                                    onClick = onClearLocalCache
                                )
                                HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                                SettingsLinkRow(
                                    icon = Icons.Outlined.DeleteSweep,
                                    title = "Clear Finished Transfer History",
                                    subtitle = "Removes completed & cancelled queue items",
                                    testTag = "settings_clear_uploads_btn",
                                    onClick = onClearFinishedUploads
                                )
                            }
                        }
                    }
                }

                item {
                    SectionHeader(title = "System Info & Session Control")
                    Spacer(modifier = Modifier.padding(top = 6.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, ext.cardBorder)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                            SettingsLinkRow(
                                icon = Icons.Outlined.Architecture,
                                title = "Architecture, Schema & Security",
                                subtitle = "Kotlin MVVM, TDLib MTProto, Node.js REST/WSS & PostgreSQL",
                                onClick = onOpenArchitecture
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                            SettingsLinkRow(
                                icon = Icons.Outlined.Replay,
                                title = "Replay Onboarding Tour",
                                subtitle = "View Telegram & BLACK dual-engine introduction",
                                testTag = "settings_replay_onboarding_btn",
                                onClick = onReplayOnboarding
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                            SettingsLinkRow(
                                icon = Icons.Outlined.Info,
                                title = stringResource(R.string.telegram_disclosure_title),
                                subtitle = stringResource(R.string.telegram_disclosure_body),
                                onClick = onOpenTelegramAuth
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("settings_logout_btn")
                                    .clickable { showLogoutConfirmDialog = true }
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = "Log out",
                                    tint = ext.danger,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Text(
                                    text = "Log Out of Active Sessions",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ext.danger,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${stringResource(R.string.app_name)} for Android v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.subtleText
                        )
                        Text(
                            text = "Owner: ${stringResource(R.string.project_owner)} · ${stringResource(R.string.brand_tagline)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.subtleText
                        )
                    }
                }
            }
        }
    }

    if (showEditProfileDialog) {
        var nameInput by remember { mutableStateOf(state.profile.displayName) }
        var bioInput by remember { mutableStateOf(state.profile.bio) }
        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            containerColor = ext.elevatedSurface,
            title = { Text("Edit Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_name_input")
                    )
                    OutlinedTextField(
                        value = bioInput,
                        onValueChange = { bioInput = it },
                        label = { Text("Bio / Status") },
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_bio_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateProfile(nameInput, bioInput)
                        showEditProfileDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.cyanAccent,
                        contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White
                    ),
                    modifier = Modifier.testTag("edit_profile_save_btn")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) {
                    Text("Cancel", color = ext.subtleText)
                }
            }
        )
    }

    if (showLogoutConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirmDialog = false },
            containerColor = ext.elevatedSurface,
            title = { Text("Confirm Logout") },
            text = {
                Text(
                    "This will clear your encrypted BLACK Mode JWT session tokens and sign out any active Telegram TDLib session on this device. Continue?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutConfirmDialog = false
                        onLogout()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.danger, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_logout_btn")
                ) {
                    Text("Log Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirmDialog = false }) {
                    Text("Cancel", color = ext.subtleText)
                }
            }
        )
    }
}

@Composable
private fun SettingsLinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String? = null,
    onClick: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .minimumInteractiveComponentSize()
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ext.cyanAccent,
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ext.subtleText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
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
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ext.cyanAccent,
            modifier = Modifier.size(21.dp)
        )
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

@Preview(showBackground = true)
@Composable
private fun SettingsDarkPreview() {
    BlackMessengerTheme(themePreference = ThemePreference.DARK) {
        SettingsContent(
            state = SettingsUiState(
                blackUsername = "yeasin_ali",
                blackBaseUrl = "https://api.blackmessenger.example.com",
                isKeystoreReady = true,
                storageUsageLabel = "1.42 MB in app storage"
            ),
            onThemeSelected = {},
            onUpdateProfile = { _, _ -> },
            onUpdatePrivacy = { _, _ -> },
            onUpdateNotifications = { _, _, _ -> },
            onClearLocalCache = {},
            onClearFinishedUploads = {},
            onLogout = {},
            onOpenBlackAuth = {},
            onOpenTelegramAuth = {},
            onOpenUploadManager = {},
            onOpenArchitecture = {},
            onReplayOnboarding = {}
        )
    }
}
