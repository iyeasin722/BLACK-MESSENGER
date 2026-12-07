package com.example.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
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
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.Architecture
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Info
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.core.designsystem.BannerTone
import com.example.core.designsystem.BlackMastheadBar
import com.example.core.designsystem.BlackMonogramTile
import com.example.core.designsystem.HonestStatusChip
import com.example.core.designsystem.IntegrationBanner
import com.example.core.model.ThemePreference
import com.example.tdlib.TelegramAccountSummary
import com.example.ui.theme.BlackMessengerTheme
import com.example.ui.theme.LocalBlackExtendedColors
import com.example.ui.update.AppUpdateViewModel
import com.example.ui.update.SettingsSoftwareUpdateCard
import com.example.update.model.AppUpdateUiState

private enum class SettingsCategory(val label: String) {
    ALL("All"),
    UPDATES("Updates"),
    APPEARANCE("Appearance"),
    TELEGRAM("Telegram"),
    STORAGE("Storage")
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit = {},
    onOpenTelegramAuth: () -> Unit,
    onOpenPrivacySecurity: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenUploadManager: () -> Unit,
    onOpenArchitecture: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onAddAccount: () -> Unit = onOpenTelegramAuth,
    viewModel: SettingsViewModel = hiltViewModel(),
    updateViewModel: AppUpdateViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val updateState by updateViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        updateViewModel.refreshInstallPermission()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                updateViewModel.refreshInstallPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    SettingsContent(
        state = state,
        updateState = updateState,
        onBack = onBack,
        onThemeSelected = viewModel::setThemePreference,
        onUpdateProfile = viewModel::updateProfile,
        onDismissBanner = viewModel::dismissStatusMessage,
        onClearLocalCache = viewModel::clearLocalCache,
        onClearFinishedUploads = viewModel::clearFinishedUploads,
        onLogout = viewModel::logoutTelegram,
        onCheckForUpdates = updateViewModel::checkForUpdatesManual,
        onDownloadOrRetryUpdate = updateViewModel::startOrRetryDownload,
        onInstallUpdate = updateViewModel::installDownloadedApk,
        onGrantInstallPermission = {
            launchSettingsUnknownSources(
                context = context,
                launcher = unknownSourcesLauncher,
                primaryIntent = updateViewModel.createUnknownSourcesSettingsIntent()
            )
        },
        onOpenGitHubRepo = {
            openBrowserUrl(context, updateState.repoConfig.repositoryWebUrl)
        },
        onOpenDownloadInBrowser = {
            val fallbackUrl = updateState.activeUpdate?.manifest?.apkUrl
                ?.takeIf { it.startsWith("https://", ignoreCase = true) }
                ?: "https://iyeasin722.github.io/BLACK-MESSENGER/"
            openBrowserUrl(context, fallbackUrl)
        },
        onUpdateRepoSlug = { owner, repo ->
            updateViewModel.updateRepositoryConfig(
                owner = owner,
                repo = repo,
                branch = updateState.repoConfig.normalizedBranch
            )
        },
        onOpenTelegramAuth = onOpenTelegramAuth,
        onOpenPrivacySecurity = onOpenPrivacySecurity,
        onOpenStorage = onOpenStorage,
        onOpenNotifications = onOpenNotifications,
        onOpenUploadManager = onOpenUploadManager,
        onOpenArchitecture = onOpenArchitecture,
        onReplayOnboarding = { viewModel.replayOnboarding(onReplayOnboarding) },
        onAddAccount = onAddAccount,
        onSwitchAccount = viewModel::switchAccount,
        onRemoveAccount = viewModel::removeAccount
    )
}

@Composable
fun SettingsContent(
    state: SettingsUiState,
    updateState: AppUpdateUiState = AppUpdateUiState(),
    onBack: () -> Unit = {},
    onThemeSelected: (ThemePreference) -> Unit,
    onUpdateProfile: (String, String, String) -> Unit,
    onDismissBanner: () -> Unit = {},
    onClearLocalCache: () -> Unit,
    onClearFinishedUploads: () -> Unit,
    onLogout: () -> Unit,
    onCheckForUpdates: () -> Unit = {},
    onDownloadOrRetryUpdate: () -> Unit = {},
    onInstallUpdate: () -> Unit = {},
    onGrantInstallPermission: () -> Unit = {},
    onOpenGitHubRepo: () -> Unit = {},
    onOpenDownloadInBrowser: (() -> Unit)? = null,
    onUpdateRepoSlug: (String, String) -> Unit = { _, _ -> },
    onOpenTelegramAuth: () -> Unit,
    onOpenPrivacySecurity: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenUploadManager: () -> Unit,
    onOpenArchitecture: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onAddAccount: () -> Unit = onOpenTelegramAuth,
    onSwitchAccount: (String) -> Unit = {},
    onRemoveAccount: (String) -> Unit = {}
) {
    val ext = LocalBlackExtendedColors.current
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showLogoutConfirmDialog by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf(SettingsCategory.ALL) }

    Scaffold(
        containerColor = ext.voidBackground,
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                BlackMastheadBar(
                    title = "Settings",
                    subtitle = if (state.tdLibConnected) "online" else "Telegram Client",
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
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = "Edit Profile",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                )

                // Classic Telegram underlined filter tab strip
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ext.topBarSurface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SettingsCategory.entries.forEach { cat ->
                            val selected = selectedCategory == cat
                            Column(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { selectedCategory = cat }
                                    .padding(horizontal = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = cat.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) ext.cyanAccent else ext.subtleText,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .width(28.dp)
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                        .background(if (selected) ext.cyanAccent else Color.Transparent)
                                )
                            }
                        }
                    }
                    HorizontalDivider(thickness = 0.6.dp, color = ext.divider)
                }
            }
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
                contentPadding = PaddingValues(bottom = 36.dp)
            ) {
                // Classic Telegram Settings Account Header
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ext.topBarSurface)
                            .clickable { onOpenTelegramAuth() }
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        BlackMonogramTile(
                            name = state.telegramDisplayName,
                            sizeDp = 56,
                            photoPath = state.telegramPhotoPath
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = state.telegramDisplayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val sub = listOfNotNull(
                                state.telegramPhoneMasked?.takeIf { it.isNotBlank() },
                                state.telegramUsername?.takeIf { it.isNotBlank() }?.let { "@$it" }
                            ).joinToString(" · ").ifBlank { state.tdLibSummary }
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.cyanAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    SettingsDividerBand()
                }

                if (state.statusMessage != null) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                            IntegrationBanner(
                                title = "Settings Updated",
                                body = state.statusMessage,
                                tone = BannerTone.SECURITY,
                                onDismiss = onDismissBanner
                            )
                        }
                    }
                }

                if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.UPDATES) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            TelegramSectionTitle(title = "Software Updates")
                            Spacer(modifier = Modifier.height(8.dp))
                            SettingsSoftwareUpdateCard(
                                state = updateState,
                                onCheckForUpdates = onCheckForUpdates,
                                onDownloadOrRetry = onDownloadOrRetryUpdate,
                                onInstallUpdate = onInstallUpdate,
                                onGrantInstallPermission = onGrantInstallPermission,
                                onOpenGitHubRepo = onOpenGitHubRepo,
                                onUpdateRepoSlug = onUpdateRepoSlug,
                                onOpenDownloadInBrowser = onOpenDownloadInBrowser
                            )
                        }
                        SettingsDividerBand()
                    }
                }

                if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.APPEARANCE) {
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            TelegramSectionTitle(
                                title = "Appearance & Account",
                                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 6.dp)
                            )
                            Column(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFF7E57C2)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Outlined.Palette,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = "Visual Theme Mode",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Medium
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
                            }

                            HorizontalDivider(
                                modifier = Modifier.padding(start = 66.dp),
                                thickness = 0.6.dp,
                                color = ext.divider
                            )

                            SettingsLinkRow(
                                icon = Icons.AutoMirrored.Outlined.Send,
                                title = "Telegram Account (TDLib MTProto)",
                                subtitle = state.tdLibSummary,
                                badgeColor = ext.telegramAccent,
                                showDivider = false,
                                onClick = onOpenTelegramAuth
                            )
                        }
                        SettingsDividerBand()
                    }
                }

                if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.TELEGRAM) {
                    item {
                        TelegramMultiAccountSection(
                            accounts = state.accounts,
                            activeAccountId = state.activeAccountId,
                            onSwitchAccount = onSwitchAccount,
                            onRemoveAccount = onRemoveAccount,
                            onAddAccount = onAddAccount
                        )
                        SettingsDividerBand()
                    }
                }

                if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.TELEGRAM) {
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            TelegramSectionTitle(
                                title = "Telegram Controls",
                                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 4.dp)
                            )
                            SettingsLinkRow(
                                icon = Icons.Outlined.Security,
                                title = "Privacy and Security",
                                subtitle = if (state.isKeystoreReady) {
                                    "Phone visibility, active sessions, blocked accounts & Keystore AES-256-GCM"
                                } else {
                                    "Telegram privacy rules, active sessions & blocked users"
                                },
                                badgeColor = Color(0xFF4CAF50),
                                testTag = "settings_privacy_btn",
                                onClick = onOpenPrivacySecurity
                            )
                            SettingsLinkRow(
                                icon = Icons.Outlined.Notifications,
                                title = "Notifications and Sounds",
                                subtitle = "Private chats, groups, channels & local alert toggles",
                                badgeColor = Color(0xFFEF5350),
                                testTag = "settings_notifications_btn",
                                onClick = onOpenNotifications
                            )
                            SettingsLinkRow(
                                icon = Icons.Outlined.CloudUpload,
                                title = "Transfer Queue & Upload Engine",
                                subtitle = "Inspect TDLib MTProto media transfers & WorkManager queue",
                                badgeColor = Color(0xFF26A69A),
                                showDivider = false,
                                onClick = onOpenUploadManager
                            )
                        }
                        SettingsDividerBand()
                    }
                }

                if (selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.STORAGE) {
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            TelegramSectionTitle(
                                title = "Data and Storage",
                                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 4.dp)
                            )
                            SettingsLinkRow(
                                icon = Icons.Outlined.Storage,
                                title = "TDLib Cache & Storage Usage",
                                subtitle = state.storageUsageLabel,
                                badgeColor = Color(0xFF29B6F6),
                                testTag = "settings_storage_btn",
                                onClick = onOpenStorage
                            )
                            SettingsLinkRow(
                                icon = Icons.Outlined.DeleteSweep,
                                title = "Clear App Temp Cache",
                                subtitle = "Removes temporary staged media files",
                                badgeColor = Color(0xFFFFA726),
                                testTag = "settings_clear_cache_btn",
                                onClick = onClearLocalCache
                            )
                            SettingsLinkRow(
                                icon = Icons.Outlined.DeleteSweep,
                                title = "Clear Finished Transfer History",
                                subtitle = "Removes completed & cancelled queue records",
                                badgeColor = Color(0xFF78909C),
                                testTag = "settings_clear_uploads_btn",
                                showDivider = false,
                                onClick = onClearFinishedUploads
                            )
                        }
                        SettingsDividerBand()
                    }
                }

                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        TelegramSectionTitle(
                            title = "System Info & Session",
                            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 4.dp)
                        )
                        SettingsLinkRow(
                            icon = Icons.Outlined.Architecture,
                            title = "Architecture & Security Vault",
                            subtitle = "Kotlin MVVM, TDLib 1.8.70 MTProto, Keystore AES-256-GCM",
                            badgeColor = Color(0xFF5C6BC0),
                            onClick = onOpenArchitecture
                        )
                        SettingsLinkRow(
                            icon = Icons.Outlined.Replay,
                            title = "Replay Onboarding Tour",
                            subtitle = "View BLACK MESSENGER welcome & feature overview",
                            badgeColor = Color(0xFF42A5F5),
                            testTag = "settings_replay_onboarding_btn",
                            onClick = onReplayOnboarding
                        )
                        SettingsLinkRow(
                            icon = Icons.Outlined.Info,
                            title = stringResource(R.string.telegram_disclosure_title),
                            subtitle = stringResource(R.string.telegram_disclosure_body),
                            badgeColor = Color(0xFF26C6DA),
                            onClick = onOpenTelegramAuth
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("settings_logout_btn")
                                .clickable { showLogoutConfirmDialog = true }
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ext.danger.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = "Log out",
                                    tint = ext.danger,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = "Log Out of Telegram Session",
                                style = MaterialTheme.typography.bodyLarge,
                                color = ext.danger,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 18.dp, bottom = 12.dp),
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
        val parts = state.telegramDisplayName.trim().split(" ", limit = 2)
        var firstNameInput by remember(showEditProfileDialog, state.telegramDisplayName) {
            mutableStateOf(parts.getOrElse(0) { "" })
        }
        var lastNameInput by remember(showEditProfileDialog, state.telegramDisplayName) {
            mutableStateOf(parts.getOrElse(1) { "" })
        }
        var bioInput by remember(showEditProfileDialog, state.telegramBio) {
            mutableStateOf(state.telegramBio)
        }
        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            containerColor = ext.elevatedSurface,
            title = { Text(if (state.tdLibConnected) "Edit Telegram Profile" else "Edit Local Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = firstNameInput,
                        onValueChange = { firstNameInput = it },
                        label = { Text("First Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_name_input")
                    )
                    OutlinedTextField(
                        value = lastNameInput,
                        onValueChange = { lastNameInput = it },
                        label = { Text("Last Name (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = bioInput,
                        onValueChange = { bioInput = it },
                        label = { Text("Bio / About") },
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
                        onUpdateProfile(firstNameInput, lastNameInput, bioInput)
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
            title = { Text("Confirm Telegram Logout") },
            text = {
                Text(
                    "This will sign out your active Telegram TDLib session on this device. Cloud chats remain safely stored on Telegram servers. Continue?"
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

private fun launchSettingsUnknownSources(
    context: Context,
    launcher: ActivityResultLauncher<Intent>,
    primaryIntent: Intent
) {
    val appDetailsIntent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:${context.packageName}")
    )
    val securityIntent = Intent(Settings.ACTION_SECURITY_SETTINGS)
    val launched = runCatching { launcher.launch(primaryIntent); true }.getOrDefault(false) ||
        runCatching { launcher.launch(appDetailsIntent); true }.getOrDefault(false) ||
        runCatching { launcher.launch(securityIntent); true }.getOrDefault(false)
    if (!launched) {
        Toast.makeText(
            context,
            "Open Settings -> Apps -> BLACK MESSENGER -> Install unknown apps to allow updates.",
            Toast.LENGTH_LONG
        ).show()
    }
}

private fun openBrowserUrl(context: Context, url: String) {
    val opened = runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        true
    }.getOrDefault(false)
    if (!opened) {
        Toast.makeText(context, "No browser app found to open $url", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun SettingsDividerBand() {
    val ext = LocalBlackExtendedColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(10.dp)
            .background(if (ext.isDark) Color(0xFF070A0F) else ext.elevatedSurface)
    )
}

@Composable
private fun TelegramMultiAccountSection(
    accounts: List<TelegramAccountSummary>,
    activeAccountId: String,
    onSwitchAccount: (String) -> Unit,
    onRemoveAccount: (String) -> Unit,
    onAddAccount: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        TelegramSectionTitle(
            title = "Telegram Accounts (${accounts.size})",
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 6.dp)
        )
        accounts.forEach { account ->
            val isActive = account.accountId == activeAccountId
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable(enabled = !isActive) { onSwitchAccount(account.accountId) }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BlackMonogramTile(
                    name = account.displayName,
                    sizeDp = 42,
                    photoPath = account.profilePhotoPath
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = account.displayName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = listOfNotNull(
                        account.phoneMasked.takeIf { it.isNotBlank() },
                        account.username?.let { "@$it" }
                    ).joinToString(" · ").ifBlank { "Telegram TDLib session" }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isActive) ext.cyanAccent else ext.subtleText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isActive) {
                    HonestStatusChip(label = "ACTIVE", accentColor = ext.success)
                } else {
                    TextButton(onClick = { onSwitchAccount(account.accountId) }) {
                        Text("Switch", color = ext.cyanAccent)
                    }
                    IconButton(
                        onClick = { onRemoveAccount(account.accountId) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Remove ${account.displayName}",
                            tint = ext.subtleText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            HorizontalDivider(
                modifier = Modifier.padding(start = 72.dp),
                thickness = 0.6.dp,
                color = ext.divider
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            OutlinedButton(
                onClick = onAddAccount,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ext.cyanAccent),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("settings_add_account_btn")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = ext.cyanAccent, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Add Telegram Account", color = ext.cyanAccent, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun TelegramSectionTitle(
    title: String,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = ext.cyanAccent,
        fontWeight = FontWeight.Bold,
        modifier = modifier
    )
}

@Composable
private fun SettingsLinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeColor: Color,
    testTag: String? = null,
    showDivider: Boolean = true,
    onClick: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .minimumInteractiveComponentSize()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(badgeColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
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
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 66.dp),
                thickness = 0.6.dp,
                color = ext.divider
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsDarkPreview() {
    BlackMessengerTheme(themePreference = ThemePreference.DARK) {
        SettingsContent(
            state = SettingsUiState(
                tdLibConnected = true,
                telegramDisplayName = "Yeasin Ali",
                telegramUsername = "yeasin_ali",
                isKeystoreReady = true,
                storageUsageLabel = "1.42 MB in local app storage"
            ),
            onThemeSelected = {},
            onUpdateProfile = { _, _, _ -> },
            onClearLocalCache = {},
            onClearFinishedUploads = {},
            onLogout = {},
            onOpenTelegramAuth = {},
            onOpenPrivacySecurity = {},
            onOpenStorage = {},
            onOpenNotifications = {},
            onOpenUploadManager = {},
            onOpenArchitecture = {},
            onReplayOnboarding = {}
        )
    }
}
