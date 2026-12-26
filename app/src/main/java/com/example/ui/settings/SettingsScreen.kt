package com.example.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Architecture
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Laptop
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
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
import com.example.core.designsystem.BlackMonogramTile
import com.example.core.designsystem.HonestStatusChip
import com.example.core.designsystem.IntegrationBanner
import com.example.core.model.ThemePreference
import com.example.tdlib.CountryDialEntry
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TelegramAccountSummary
import com.example.ui.theme.BlackMessengerTheme
import com.example.ui.theme.LocalBlackExtendedColors
import com.example.ui.update.AppUpdateViewModel
import com.example.ui.update.SettingsSoftwareUpdateCard
import com.example.update.model.AppUpdateUiState
import java.util.Locale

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
    onOpenCalls: () -> Unit = {},
    onAddAccount: (() -> Unit)? = null,
    onOpenCloudSync: () -> Unit = {},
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
        onOpenCalls = onOpenCalls,
        onOpenArchitecture = onOpenArchitecture,
        onReplayOnboarding = { viewModel.replayOnboarding(onReplayOnboarding) },
        onAddAccount = onAddAccount ?: viewModel::startAddTelegramAccountInSettings,
        onSwitchAccount = viewModel::switchAccount,
        onRemoveAccount = viewModel::removeAccount,
        onOpenCloudSync = onOpenCloudSync,
        onSelectAuthCountry = viewModel::selectAuthCountry,
        onAuthPhoneChange = viewModel::updateAuthPhone,
        onSubmitAuthPhone = viewModel::submitTelegramPhoneNumber,
        onAuthOtpChange = viewModel::updateAuthOtp,
        onSubmitAuthOtp = viewModel::submitTelegramOtp,
        onResendAuthOtp = viewModel::resendTelegramOtp,
        onEditAuthPhone = viewModel::editTelegramPhoneNumber,
        onAuthEmailChange = viewModel::updateAuthEmail,
        onSubmitAuthEmail = viewModel::submitTelegramEmail,
        onAuthEmailCodeChange = viewModel::updateAuthEmailCode,
        onSubmitAuthEmailCode = viewModel::submitTelegramEmailCode,
        onAuthFirstNameChange = viewModel::updateAuthRegistrationFirstName,
        onAuthLastNameChange = viewModel::updateAuthRegistrationLastName,
        onSubmitAuthRegistration = viewModel::submitTelegramRegistration,
        onAuthPasswordChange = viewModel::updateAuthPassword,
        onSubmitAuthPassword = viewModel::submitTelegramTwoFactorPassword,
        onRestartAuthSession = viewModel::restartTdLibAuthSession,
        onCancelAddAccount = viewModel::cancelAddTelegramAccountInSettings,
        onDismissAuthError = viewModel::dismissAuthError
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
    onOpenCalls: () -> Unit = {},
    onOpenArchitecture: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onAddAccount: () -> Unit = onOpenTelegramAuth,
    onSwitchAccount: (String) -> Unit = {},
    onRemoveAccount: (String) -> Unit = {},
    onOpenCloudSync: () -> Unit = {},
    onSelectAuthCountry: (CountryDialEntry) -> Unit = {},
    onAuthPhoneChange: (String) -> Unit = {},
    onSubmitAuthPhone: () -> Unit = {},
    onAuthOtpChange: (String) -> Unit = {},
    onSubmitAuthOtp: () -> Unit = {},
    onResendAuthOtp: () -> Unit = {},
    onEditAuthPhone: () -> Unit = {},
    onAuthEmailChange: (String) -> Unit = {},
    onSubmitAuthEmail: () -> Unit = {},
    onAuthEmailCodeChange: (String) -> Unit = {},
    onSubmitAuthEmailCode: () -> Unit = {},
    onAuthFirstNameChange: (String) -> Unit = {},
    onAuthLastNameChange: (String) -> Unit = {},
    onSubmitAuthRegistration: () -> Unit = {},
    onAuthPasswordChange: (String) -> Unit = {},
    onSubmitAuthPassword: () -> Unit = {},
    onRestartAuthSession: () -> Unit = {},
    onCancelAddAccount: () -> Unit = {},
    onDismissAuthError: () -> Unit = {}
) {
    val ext = LocalBlackExtendedColors.current
    val context = LocalContext.current
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showLogoutConfirmDialog by remember { mutableStateOf(false) }
    var showQrPassDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showPremiumDialog by remember { mutableStateOf(false) }
    var showChatThemeSelector by remember { mutableStateOf(false) }
    var isSearchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }

    BackHandler(enabled = isSearchActive) {
        isSearchActive = false
        searchQuery = ""
    }

    val canvasBackground = if (ext.isDark) ext.voidBackground else Color(0xFFF2F4F7)
    val groupCardSurface = if (ext.isDark) ext.cardSurface else Color.White
    val pillSurface = if (ext.isDark) ext.elevatedSurface else Color.White
    val pillBorder = BorderStroke(0.8.dp, ext.cardBorder.copy(alpha = 0.7f))

    val queryTrimmed = searchQuery.trim()
    fun matches(vararg terms: String): Boolean =
        queryTrimmed.isEmpty() || terms.any { it.contains(queryTrimmed, ignoreCase = true) }

    val showAccountRow = matches("Account", "Number", "Username", "Bio", state.telegramDisplayName)
    val showChatSettingsRow = matches("Chat Settings", "Wallpaper", "Night Mode", "Theme", "Dark", "Light")
    val showPrivacyRow = matches("Privacy", "Security", "Last Seen", "Keystore", "Blocked")
    val showNotificationsRow = matches("Notifications", "Sounds", "Calls", "Badges")
    val showStorageRow = matches("Data", "Storage", "Media download", "Cache", state.storageUsageLabel)
    val showFoldersRow = matches("Chat Folders", "Transfers", "Upload", "Queue")
    val showCloudSyncRow = matches("Cloud", "Vault", "Sync", "Firebase", "Mini App", "Bookmark")
    val showDevicesRow = matches("Devices", "Connected devices", "Sessions")
    val showCallsRow = matches("Calls", "Dialer", "Contacts", "Voice")
    val showPremiumRow = matches("Premium", "Star", "4 GB", "Badge", "Subscription", "Account")
    val showLanguageRow = matches("Language", "English", Locale.getDefault().displayLanguage)
    val hasPrimaryRows = showAccountRow || showChatSettingsRow || showPrivacyRow ||
        showNotificationsRow || showStorageRow || showFoldersRow || showCloudSyncRow ||
        showDevicesRow || showCallsRow || showPremiumRow || showLanguageRow

    val showClearCacheRow = matches("Clear App Temp Cache", "Storage", "Cache")
    val showClearUploadsRow = matches("Clear Finished Transfer History", "Uploads", "Queue")
    val showArchitectureRow = matches("Architecture", "Security Vault", "TDLib", "Info")
    val showReplayTourRow = matches("Replay Onboarding", "Tour", "Welcome")
    val showDisclosureRow = matches("Telegram", "Disclosure", "Client")
    val showLogoutRow = matches("Log Out", "Sign Out", "Session")
    val hasSystemRows = showClearCacheRow || showClearUploadsRow || showArchitectureRow ||
        showReplayTourRow || showDisclosureRow || showLogoutRow

    Scaffold(
        containerColor = canvasBackground,
        topBar = {
            SettingsFloatingTopBar(
                displayName = state.telegramDisplayName,
                isConnected = state.tdLibConnected,
                isSearchActive = isSearchActive,
                searchQuery = searchQuery,
                pillSurface = pillSurface,
                pillBorder = pillBorder,
                onQrClick = { showQrPassDialog = true },
                onBackClick = onBack,
                onSearchToggle = { isSearchActive = true },
                onSearchChange = { searchQuery = it },
                onCloseSearch = {
                    isSearchActive = false
                    searchQuery = ""
                },
                menuExpanded = menuExpanded,
                onOpenMenu = { menuExpanded = true },
                onDismissMenu = { menuExpanded = false },
                onEditProfile = {
                    menuExpanded = false
                    showEditProfileDialog = true
                },
                onCheckUpdates = {
                    menuExpanded = false
                    onCheckForUpdates()
                },
                onLogoutMenu = {
                    menuExpanded = false
                    showLogoutConfirmDialog = true
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(canvasBackground),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (state.statusMessage != null) {
                    item {
                        IntegrationBanner(
                            title = "Settings Updated",
                            body = state.statusMessage,
                            tone = BannerTone.SECURITY,
                            onDismiss = onDismissBanner
                        )
                    }
                }

                // Profile, TDLib Phone/OTP Authentication & Multi-Account Identity Card
                if (queryTrimmed.isEmpty() || matches("Account", "Switch", "Add", "Phone", "OTP", "Sign In", "Login", "Telegram", state.telegramDisplayName)) {
                    item {
                        SettingsGroupCard(surfaceColor = groupCardSurface) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (state.tdLibConnected) {
                                            showEditProfileDialog = true
                                        } else {
                                            onOpenTelegramAuth()
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                BlackMonogramTile(
                                    name = state.telegramDisplayName,
                                    sizeDp = 54,
                                    photoPath = state.telegramPhotoPath
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            text = state.telegramDisplayName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (state.telegramIsPremium) {
                                            Icon(
                                                imageVector = Icons.Filled.Star,
                                                contentDescription = "Telegram Premium account",
                                                tint = ext.warning,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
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
                                IconButton(
                                    onClick = { showEditProfileDialog = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("settings_edit_profile_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = "Edit Profile",
                                        tint = ext.cyanAccent
                                    )
                                }
                            }

                            if (state.tdAuthState !is TdLibAuthState.Ready) {
                                HorizontalDivider(thickness = 0.6.dp, color = ext.divider)
                                SettingsTelegramAuthSection(
                                    state = state,
                                    onSelectCountry = onSelectAuthCountry,
                                    onPhoneChange = onAuthPhoneChange,
                                    onSubmitPhone = onSubmitAuthPhone,
                                    onOtpChange = onAuthOtpChange,
                                    onSubmitOtp = onSubmitAuthOtp,
                                    onResendOtp = onResendAuthOtp,
                                    onEditPhone = onEditAuthPhone,
                                    onEmailChange = onAuthEmailChange,
                                    onSubmitEmail = onSubmitAuthEmail,
                                    onEmailCodeChange = onAuthEmailCodeChange,
                                    onSubmitEmailCode = onSubmitAuthEmailCode,
                                    onFirstNameChange = onAuthFirstNameChange,
                                    onLastNameChange = onAuthLastNameChange,
                                    onSubmitRegistration = onSubmitAuthRegistration,
                                    onPasswordChange = onAuthPasswordChange,
                                    onSubmitPassword = onSubmitAuthPassword,
                                    onRestartSession = onRestartAuthSession,
                                    onCancelAddAccount = onCancelAddAccount,
                                    onDismissAuthError = onDismissAuthError,
                                    onOpenFullAuth = onOpenTelegramAuth
                                )
                            } else if (state.accounts.isNotEmpty() || state.tdLibConnected) {
                                HorizontalDivider(thickness = 0.6.dp, color = ext.divider)
                                TelegramMultiAccountSection(
                                    accounts = state.accounts,
                                    activeAccountId = state.activeAccountId,
                                    onSwitchAccount = onSwitchAccount,
                                    onRemoveAccount = onRemoveAccount,
                                    onAddAccount = onAddAccount
                                )
                            }
                        }
                    }
                }

                // Main Telegram Grouped Settings Card (Matches Screenshot Style)
                if (hasPrimaryRows) {
                    item {
                        SettingsGroupCard(surfaceColor = groupCardSurface) {
                            if (showAccountRow) {
                                SettingsCircleRow(
                                    icon = Icons.Outlined.Person,
                                    title = "Account",
                                    subtitle = buildString {
                                        append("Number, Username, Bio")
                                        state.telegramUsername?.takeIf { it.isNotBlank() }?.let {
                                            append(" · @$it")
                                        }
                                    },
                                    badgeColor = Color(0xFF1E88E5),
                                    showDivider = showChatSettingsRow || showPrivacyRow || showNotificationsRow || showStorageRow || showFoldersRow || showDevicesRow || showCallsRow || showLanguageRow,
                                    onClick = { showEditProfileDialog = true }
                                )
                            }
                            if (showChatSettingsRow) {
                                SettingsCircleRow(
                                    icon = Icons.AutoMirrored.Outlined.Chat,
                                    title = "Chat Settings",
                                    subtitle = "Theme: ${state.themePreference.label}, Night Mode, Appearance",
                                    badgeColor = Color(0xFFF59E0B),
                                    showDivider = showChatThemeSelector || showPrivacyRow || showNotificationsRow || showStorageRow || showFoldersRow || showDevicesRow || showCallsRow || showLanguageRow,
                                    onClick = { showChatThemeSelector = !showChatThemeSelector }
                                )
                                AnimatedVisibility(visible = showChatThemeSelector || queryTrimmed.isNotEmpty()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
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
                                        if (showPrivacyRow || showNotificationsRow || showStorageRow || showFoldersRow || showDevicesRow || showCallsRow || showLanguageRow) {
                                            HorizontalDivider(thickness = 0.6.dp, color = ext.divider)
                                        }
                                    }
                                }
                            }
                            if (showPrivacyRow) {
                                SettingsCircleRow(
                                    icon = Icons.Outlined.Key,
                                    title = "Privacy & Security",
                                    subtitle = if (state.isKeystoreReady) {
                                        "Last Seen, Blocked Users, Keystore AES-256-GCM"
                                    } else {
                                        "Last Seen, Privacy Rules, Blocked Users"
                                    },
                                    badgeColor = Color(0xFF4CAF50),
                                    testTag = "settings_privacy_btn",
                                    showDivider = showNotificationsRow || showStorageRow || showFoldersRow || showDevicesRow || showCallsRow || showLanguageRow,
                                    onClick = onOpenPrivacySecurity
                                )
                            }
                            if (showNotificationsRow) {
                                SettingsCircleRow(
                                    icon = Icons.AutoMirrored.Outlined.VolumeUp,
                                    title = "Notifications",
                                    subtitle = "Sounds, Calls, Badges",
                                    badgeColor = Color(0xFFEF5350),
                                    testTag = "settings_notifications_btn",
                                    showDivider = showStorageRow || showFoldersRow || showDevicesRow || showCallsRow || showLanguageRow,
                                    onClick = onOpenNotifications
                                )
                            }
                            if (showStorageRow) {
                                SettingsCircleRow(
                                    icon = Icons.Outlined.PieChart,
                                    title = "Data and Storage",
                                    subtitle = state.storageUsageLabel,
                                    badgeColor = Color(0xFF3F51B5),
                                    testTag = "settings_storage_btn",
                                    showDivider = showFoldersRow || showDevicesRow || showCallsRow || showLanguageRow,
                                    onClick = onOpenStorage
                                )
                            }
                            if (showFoldersRow) {
                                SettingsCircleRow(
                                    icon = Icons.Outlined.Folder,
                                    title = "Transfer Queue & Media",
                                    subtitle = "TDLib MTProto uploads, downloads & WorkManager",
                                    badgeColor = Color(0xFF039BE5),
                                    showDivider = showCloudSyncRow || showDevicesRow || showCallsRow || showLanguageRow,
                                    onClick = onOpenUploadManager
                                )
                            }
                            if (showCloudSyncRow) {
                                SettingsCircleRow(
                                    icon = Icons.Outlined.CloudDone,
                                    title = "Cloud Vault & Mini Apps Sync",
                                    subtitle = "Google-backed bookmarks & pinned Mini Apps",
                                    badgeColor = Color(0xFF00BFA5),
                                    testTag = "settings_cloud_sync_btn",
                                    showDivider = showDevicesRow || showCallsRow || showLanguageRow,
                                    onClick = onOpenCloudSync
                                )
                            }
                            if (showDevicesRow) {
                                SettingsCircleRow(
                                    icon = Icons.Outlined.Laptop,
                                    title = "Devices",
                                    subtitle = "Manage connected Telegram sessions",
                                    badgeColor = Color(0xFF00ACC1),
                                    showDivider = showCallsRow || showLanguageRow,
                                    onClick = onOpenPrivacySecurity
                                )
                            }
                            if (showCallsRow) {
                                SettingsCircleRow(
                                    icon = Icons.Outlined.Call,
                                    title = "Calls & Dialer",
                                    subtitle = "Phone dialer, Telegram links & voice shortcuts",
                                    badgeColor = Color(0xFFFB8C00),
                                    showDivider = showPremiumRow || showLanguageRow,
                                    onClick = onOpenCalls
                                )
                            }
                            if (showPremiumRow) {
                                SettingsCircleRow(
                                    icon = Icons.Filled.Star,
                                    title = "Premium Account",
                                    subtitle = when {
                                        !state.tdLibConnected -> "Sign in with Telegram to sync Premium status"
                                        state.telegramIsPremium -> "Active · 4 GB uploads & verified star badge"
                                        else -> "Standard account · Synced via TDLib"
                                    },
                                    badgeColor = ext.warning,
                                    testTag = "settings_premium_btn",
                                    showDivider = showLanguageRow,
                                    onClick = { showPremiumDialog = true }
                                )
                            }
                            if (showLanguageRow) {
                                SettingsCircleRow(
                                    icon = Icons.Outlined.Language,
                                    title = "Language",
                                    subtitle = Locale.getDefault().displayLanguage.ifBlank { "English" },
                                    badgeColor = Color(0xFF8E24AA),
                                    showDivider = false,
                                    onClick = { showLanguageDialog = true }
                                )
                            }
                        }
                    }
                }

                // Software Updates Card
                if (queryTrimmed.isEmpty() || matches("Update", "APK", "GitHub", "Release", "Version")) {
                    item {
                        SettingsGroupCard(surfaceColor = groupCardSurface) {
                            Box(modifier = Modifier.padding(14.dp)) {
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
                        }
                    }
                }

                // System & Cache Maintenance Grouped Card
                if (hasSystemRows) {
                    item {
                        SettingsGroupCard(surfaceColor = groupCardSurface) {
                            if (showClearCacheRow) {
                                SettingsCircleRow(
                                    icon = Icons.Outlined.DeleteSweep,
                                    title = "Clear App Temp Cache",
                                    subtitle = "Removes temporary staged media files",
                                    badgeColor = Color(0xFFFFA726),
                                    testTag = "settings_clear_cache_btn",
                                    showDivider = showClearUploadsRow || showArchitectureRow || showReplayTourRow || showDisclosureRow || showLogoutRow,
                                    onClick = onClearLocalCache
                                )
                            }
                            if (showClearUploadsRow) {
                                SettingsCircleRow(
                                    icon = Icons.Outlined.DeleteSweep,
                                    title = "Clear Finished Transfer History",
                                    subtitle = "Removes completed & cancelled queue records",
                                    badgeColor = Color(0xFF78909C),
                                    testTag = "settings_clear_uploads_btn",
                                    showDivider = showArchitectureRow || showReplayTourRow || showDisclosureRow || showLogoutRow,
                                    onClick = onClearFinishedUploads
                                )
                            }
                            if (showArchitectureRow) {
                                SettingsCircleRow(
                                    icon = Icons.Outlined.Architecture,
                                    title = "Architecture & Security Vault",
                                    subtitle = "Kotlin MVVM, TDLib 1.8.70 MTProto, Keystore AES-256-GCM",
                                    badgeColor = Color(0xFF5C6BC0),
                                    showDivider = showReplayTourRow || showDisclosureRow || showLogoutRow,
                                    onClick = onOpenArchitecture
                                )
                            }
                            if (showReplayTourRow) {
                                SettingsCircleRow(
                                    icon = Icons.Outlined.Replay,
                                    title = "Replay Onboarding Tour",
                                    subtitle = "View BLACK MESSENGER welcome & feature overview",
                                    badgeColor = Color(0xFF42A5F5),
                                    testTag = "settings_replay_onboarding_btn",
                                    showDivider = showDisclosureRow || showLogoutRow,
                                    onClick = onReplayOnboarding
                                )
                            }
                            if (showDisclosureRow) {
                                SettingsCircleRow(
                                    icon = Icons.Outlined.Info,
                                    title = stringResource(R.string.telegram_disclosure_title),
                                    subtitle = stringResource(R.string.telegram_disclosure_body),
                                    badgeColor = Color(0xFF26C6DA),
                                    showDivider = showLogoutRow,
                                    onClick = onOpenTelegramAuth
                                )
                            }
                            if (showLogoutRow) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("settings_logout_btn")
                                        .clickable { showLogoutConfirmDialog = true }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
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
                    }
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 8.dp),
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

    if (showQrPassDialog) {
        TelegramQrPassDialog(
            state = state,
            onDismiss = { showQrPassDialog = false }
        )
    }

    if (showLanguageDialog) {
        val currentLocale = Locale.getDefault().displayLanguage.ifBlank { "English" }
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            containerColor = ext.elevatedSurface,
            title = { Text("App Language") },
            text = {
                Text(
                    "BLACK MESSENGER currently uses your system language ($currentLocale). " +
                        "You can change the per-app language in Android System Settings on supported devices."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLanguageDialog = false
                        openAppLocaleSettings(context)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.cyanAccent,
                        contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White
                    )
                ) {
                    Text("System Language")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLanguageDialog = false }) {
                    Text("Close", color = ext.subtleText)
                }
            }
        )
    }

    if (showPremiumDialog) {
        PremiumAccountDialog(
            displayName = state.telegramDisplayName,
            isSignedIn = state.tdLibConnected,
            isPremium = state.telegramIsPremium,
            premiumAccountsCount = state.accounts.count { it.isPremium },
            onOpenAddAccount = {
                showPremiumDialog = false
                onAddAccount()
            },
            onDismiss = { showPremiumDialog = false }
        )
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

@Composable
private fun SettingsFloatingTopBar(
    displayName: String,
    isConnected: Boolean,
    isSearchActive: Boolean,
    searchQuery: String,
    pillSurface: Color,
    pillBorder: BorderStroke,
    onQrClick: () -> Unit,
    onBackClick: () -> Unit,
    onSearchToggle: () -> Unit,
    onSearchChange: (String) -> Unit,
    onCloseSearch: () -> Unit,
    menuExpanded: Boolean,
    onOpenMenu: () -> Unit,
    onDismissMenu: () -> Unit,
    onEditProfile: () -> Unit,
    onCheckUpdates: () -> Unit,
    onLogoutMenu: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (isSearchActive) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = CircleShape,
                color = pillSurface,
                border = pillBorder,
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onCloseSearch,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Close search",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        singleLine = true,
                        cursorBrush = SolidColor(ext.cyanAccent),
                        textStyle = TextStyle(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = MaterialTheme.typography.bodyLarge.fontSize
                        ),
                        decorationBox = { innerTextField ->
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search settings...",
                                    color = ext.subtleText,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                            innerTextField()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_search_input")
                    )
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear search",
                                tint = ext.subtleText
                            )
                        }
                    }
                }
            }
        } else {
            Surface(
                shape = CircleShape,
                color = pillSurface,
                border = pillBorder,
                shadowElevation = 4.dp
            ) {
                IconButton(
                    onClick = onQrClick,
                    modifier = Modifier
                        .size(46.dp)
                        .testTag("settings_qr_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.QrCode2,
                        contentDescription = "Profile QR Code",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = if (isConnected) displayName else "Telegram Client",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.subtleText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = CircleShape,
                color = pillSurface,
                border = pillBorder,
                shadowElevation = 4.dp
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onSearchToggle,
                        modifier = Modifier
                            .size(46.dp)
                            .testTag("settings_search_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Search settings",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Box {
                        IconButton(
                            onClick = onOpenMenu,
                            modifier = Modifier
                                .size(46.dp)
                                .testTag("settings_more_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "More options",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = onDismissMenu
                        ) {
                            DropdownMenuItem(
                                text = { Text("Edit Profile") },
                                onClick = onEditProfile
                            )
                            DropdownMenuItem(
                                text = { Text("Check for Updates") },
                                onClick = onCheckUpdates
                            )
                            DropdownMenuItem(
                                text = { Text("Back") },
                                modifier = Modifier.testTag("settings_back_btn"),
                                onClick = {
                                    onDismissMenu()
                                    onBackClick()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Log Out", color = ext.danger) },
                                onClick = onLogoutMenu
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsGroupCard(
    surfaceColor: Color,
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = surfaceColor,
        border = if (ext.isDark) BorderStroke(0.8.dp, ext.cardBorder) else null,
        shadowElevation = if (ext.isDark) 0.dp else 1.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
private fun SettingsCircleRow(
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
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(badgeColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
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

@Composable
private fun TelegramQrPassDialog(
    state: SettingsUiState,
    onDismiss: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val handle = state.telegramUsername?.takeIf { it.isNotBlank() }
    val shareLink = if (handle != null) {
        "https://t.me/$handle"
    } else {
        "https://iyeasin722.github.io/BLACK-MESSENGER/"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.elevatedSurface,
        title = { Text("Telegram Profile Card") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BlackMonogramTile(
                    name = state.telegramDisplayName,
                    sizeDp = 64,
                    photoPath = state.telegramPhotoPath
                )
                Text(
                    text = state.telegramDisplayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = handle?.let { "@$it" } ?: (state.telegramPhoneMasked ?: "BLACK MESSENGER"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.cyanAccent,
                    fontWeight = FontWeight.SemiBold
                )
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.size(164.dp)
                ) {
                    DeterministicProfileMatrix(
                        seedText = shareLink,
                        accent = ext.cyanAccent,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp)
                    )
                }
                Text(
                    text = shareLink,
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.subtleText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(shareLink))
                            Toast.makeText(context, "Copied $shareLink", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy")
                    }
                    Button(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "Connect with ${state.telegramDisplayName}: $shareLink")
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(sendIntent, "Share Telegram Profile"))
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.cyanAccent,
                            contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = ext.cyanAccent)
            }
        }
    )
}

@Composable
private fun DeterministicProfileMatrix(
    seedText: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val grid = 13
        val cell = size.minDimension / grid
        val ink = Color(0xFF111827)

        fun drawFinder(col: Int, row: Int) {
            val left = col * cell
            val top = row * cell
            drawRoundRect(
                color = ink,
                topLeft = Offset(left, top),
                size = Size(cell * 4, cell * 4),
                cornerRadius = CornerRadius(cell * 0.7f, cell * 0.7f)
            )
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(left + cell * 0.7f, top + cell * 0.7f),
                size = Size(cell * 2.6f, cell * 2.6f),
                cornerRadius = CornerRadius(cell * 0.4f, cell * 0.4f)
            )
            drawRoundRect(
                color = accent,
                topLeft = Offset(left + cell * 1.3f, top + cell * 1.3f),
                size = Size(cell * 1.4f, cell * 1.4f),
                cornerRadius = CornerRadius(cell * 0.3f, cell * 0.3f)
            )
        }

        drawFinder(0, 0)
        drawFinder(grid - 4, 0)
        drawFinder(0, grid - 4)

        var hash = seedText.hashCode()
        for (r in 0 until grid) {
            for (c in 0 until grid) {
                val inTopLeft = r < 5 && c < 5
                val inTopRight = r < 5 && c >= grid - 5
                val inBottomLeft = r >= grid - 5 && c < 5
                if (inTopLeft || inTopRight || inBottomLeft) continue
                hash = hash * 1664525 + 1013904223 + r * 31 + c * 17
                if ((hash and 1) == 0) {
                    drawRoundRect(
                        color = ink,
                        topLeft = Offset(c * cell + cell * 0.12f, r * cell + cell * 0.12f),
                        size = Size(cell * 0.76f, cell * 0.76f),
                        cornerRadius = CornerRadius(cell * 0.25f, cell * 0.25f)
                    )
                }
            }
        }
    }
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
        Text(
            text = "Telegram Accounts (${accounts.size})",
            style = MaterialTheme.typography.titleSmall,
            color = ext.cyanAccent,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
        )
        accounts.forEach { account ->
            val isActive = account.accountId == activeAccountId
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable(enabled = !isActive) { onSwitchAccount(account.accountId) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BlackMonogramTile(
                    name = account.displayName,
                    sizeDp = 40,
                    photoPath = account.profilePhotoPath
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = account.displayName,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (account.isPremium) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = "Premium account",
                                tint = ext.warning,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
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
                modifier = Modifier.padding(start = 68.dp),
                thickness = 0.6.dp,
                color = ext.divider
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            OutlinedButton(
                onClick = onAddAccount,
                shape = RoundedCornerShape(14.dp),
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

private fun openAppLocaleSettings(context: Context) {
    val opened = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        runCatching {
            val intent = Intent(Settings.ACTION_APP_LOCALE_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    } else {
        false
    }
    if (!opened) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_LOCALE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure {
            Toast.makeText(context, "Change language in Android System Settings.", Toast.LENGTH_SHORT).show()
        }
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

@Preview(showBackground = true)
@Composable
private fun SettingsLightPreview() {
    BlackMessengerTheme(themePreference = ThemePreference.LIGHT) {
        SettingsContent(
            state = SettingsUiState(
                tdLibConnected = true,
                telegramDisplayName = "MD YEASIN ALI",
                telegramUsername = "iyeasin7224",
                telegramPhoneMasked = "+880••••18",
                isKeystoreReady = true,
                storageUsageLabel = "98.68 MB in local app storage"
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
