package com.example.ui.profile

import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.designsystem.BannerTone
import com.example.core.designsystem.BlackMastheadBar
import com.example.core.designsystem.BlackMonogramTile
import com.example.core.designsystem.IntegrationBanner
import com.example.core.designsystem.SignalPulseDot
import com.example.core.model.ThemePreference
import com.example.tdlib.ProfileStoryMediaKind
import com.example.tdlib.TdLibAuthState
import com.example.tdlib.TdLibProfilePostsUi
import com.example.tdlib.TdLibProfileStoryUi
import com.example.ui.settings.PremiumAccountDialog
import com.example.ui.settings.SettingsUiState
import com.example.ui.settings.SettingsViewModel
import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.ui.theme.BlackMessengerTheme
import com.example.ui.theme.LocalBlackExtendedColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BlackProfileScreen(
    onBack: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenTelegramAuth: () -> Unit,
    onOpenPrivacySecurity: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenUploadManager: () -> Unit,
    onOpenCalls: () -> Unit,
    onOpenArchitecture: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onOpenLink: ((String) -> Unit)? = null,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.uploadProfilePhoto(uri)
        }
    }

    BlackProfileContent(
        state = state,
        onBack = onBack,
        onToggleLightDark = { isDark ->
            viewModel.setThemePreference(if (isDark) ThemePreference.LIGHT else ThemePreference.DARK)
        },
        onPickAvatarPhoto = {
            avatarPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        },
        onUpdateProfile = viewModel::updateProfile,
        onUpdateBirthdate = viewModel::updateBirthdate,
        onRefreshPosts = viewModel::loadOwnProfilePosts,
        onToggleStoryArchived = viewModel::toggleOwnStoryArchived,
        onDismissBanner = viewModel::dismissStatusMessage,
        onOpenSettings = onOpenSettings,
        onOpenTelegramAuth = onOpenTelegramAuth,
        onOpenPrivacySecurity = onOpenPrivacySecurity,
        onOpenStorage = onOpenStorage,
        onOpenNotifications = onOpenNotifications,
        onOpenUploadManager = onOpenUploadManager,
        onOpenCalls = onOpenCalls,
        onOpenArchitecture = onOpenArchitecture,
        onReplayOnboarding = { viewModel.replayOnboarding(onReplayOnboarding) },
        onOpenLink = onOpenLink
    )
}

@Composable
fun BlackProfileContent(
    state: SettingsUiState,
    onBack: () -> Unit = {},
    onToggleLightDark: (Boolean) -> Unit,
    onPickAvatarPhoto: () -> Unit,
    onUpdateProfile: (String, String, String) -> Unit,
    onUpdateBirthdate: (Int, Int, Int) -> Unit = { _, _, _ -> },
    onRefreshPosts: () -> Unit = {},
    onToggleStoryArchived: (TdLibProfileStoryUi) -> Unit = {},
    onDismissBanner: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenTelegramAuth: () -> Unit,
    onOpenPrivacySecurity: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenUploadManager: () -> Unit,
    onOpenCalls: () -> Unit,
    onOpenArchitecture: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onOpenLink: ((String) -> Unit)? = null
) {
    val ext = LocalBlackExtendedColors.current
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var showEditDialog by remember { mutableStateOf(false) }
    var showBirthdayDialog by remember { mutableStateOf(false) }
    var showQrPassDialog by remember { mutableStateOf(false) }
    var showPremiumDialog by remember { mutableStateOf(false) }
    var selectedPostsTab by remember { mutableIntStateOf(0) } // 0 = Posts, 1 = Archived Posts
    var inspectedStory by remember { mutableStateOf<TdLibProfileStoryUi?>(null) }

    Scaffold(
        containerColor = ext.voidBackground,
        topBar = {
            BlackMastheadBar(
                title = "Profile",
                showBack = true,
                onBack = onBack,
                backTestTag = "profile_back_btn",
                actions = {
                    IconButton(
                        onClick = { showEditDialog = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("profile_edit_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Edit Profile",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = { onToggleLightDark(ext.isDark) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("profile_theme_toggle_btn")
                    ) {
                        Icon(
                            imageVector = if (ext.isDark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                            contentDescription = if (ext.isDark) "Switch to light mode" else "Switch to dark mode",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("profile_settings_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Open Settings",
                            tint = ext.cyanAccent
                        )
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
                contentPadding = PaddingValues(bottom = 112.dp)
            ) {
                if (state.statusMessage != null) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            IntegrationBanner(
                                title = "Profile",
                                body = state.statusMessage,
                                tone = BannerTone.INFO,
                                onDismiss = onDismissBanner
                            )
                        }
                    }
                }

                // Classic Telegram Profile Header + 3-Action Bar
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ext.topBarSurface)
                            .padding(horizontal = 18.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(76.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .clip(CircleShape)
                                        .border(1.5.dp, ext.cyanAccent.copy(alpha = 0.6f), CircleShape)
                                        .testTag("profile_avatar_picker_btn")
                                        .clickable(enabled = !state.isUpdatingProfile) { onPickAvatarPhoto() }
                                ) {
                                    BlackMonogramTile(
                                        name = state.telegramDisplayName,
                                        sizeDp = 76,
                                        photoPath = state.telegramPhotoPath
                                    )
                                }
                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(26.dp)
                                        .clickable(enabled = !state.isUpdatingProfile) { onPickAvatarPhoto() },
                                    shape = CircleShape,
                                    color = ext.cyanAccent,
                                    shadowElevation = 2.dp
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (state.isUpdatingProfile) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(13.dp),
                                                strokeWidth = 2.dp,
                                                color = if (ext.isDark) Color(0xFF061018) else Color.White
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Filled.CameraAlt,
                                                contentDescription = "Update profile photo",
                                                tint = if (ext.isDark) Color(0xFF061018) else Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = state.telegramDisplayName,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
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
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = if (state.tdLibConnected) "online" else "not signed in",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (state.tdLibConnected) ext.cyanAccent else ext.subtleText
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ProfileQuickActionTile(
                                icon = Icons.Filled.CameraAlt,
                                label = "Set Photo",
                                accent = ext.cyanAccent,
                                modifier = Modifier.weight(1f).testTag("profile_quick_photo_btn"),
                                onClick = onPickAvatarPhoto
                            )
                            ProfileQuickActionTile(
                                icon = Icons.Filled.Edit,
                                label = "Edit Info",
                                accent = ext.cyanAccent,
                                modifier = Modifier.weight(1f).testTag("profile_quick_edit_btn"),
                                onClick = { showEditDialog = true }
                            )
                            ProfileQuickActionTile(
                                icon = Icons.Filled.Settings,
                                label = "Settings",
                                accent = ext.cyanAccent,
                                modifier = Modifier.weight(1f).testTag("profile_quick_settings_btn"),
                                onClick = onOpenSettings
                            )
                        }
                    }
                    SectionSeparatorBand()
                }

                // Classic Telegram Info Section
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ext.voidBackground)
                    ) {
                        Text(
                            text = "Info",
                            style = MaterialTheme.typography.titleSmall,
                            color = ext.cyanAccent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 6.dp)
                        )
                        ProfileInfoRow(
                            primary = state.telegramPhoneMasked?.takeIf { it.isNotBlank() } ?: "Phone hidden",
                            label = "Mobile"
                        )
                        HorizontalDivider(modifier = Modifier.padding(start = 18.dp), thickness = 0.6.dp, color = ext.divider)
                        val userIdText = if (state.telegramUserId > 0L) "#${state.telegramUserId}" else "Not signed in"
                        ProfileInfoRow(
                            primary = userIdText,
                            label = if (state.telegramUserId > 0L) "User ID · Tap to copy" else "User ID",
                            primaryColor = if (state.telegramUserId > 0L) ext.cyanAccent else MaterialTheme.colorScheme.onSurface,
                            testTag = "profile_user_id_row",
                            onClick = if (state.telegramUserId > 0L) {
                                {
                                    clipboardManager.setText(AnnotatedString(state.telegramUserId.toString()))
                                    Toast.makeText(context, "Copied User ID: ${state.telegramUserId}", Toast.LENGTH_SHORT).show()
                                }
                            } else null
                        )
                        HorizontalDivider(modifier = Modifier.padding(start = 18.dp), thickness = 0.6.dp, color = ext.divider)
                        val usernameText = state.telegramUsername?.takeIf { it.isNotBlank() }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                ProfileInfoRow(
                                    primary = usernameText?.let { "@$it" } ?: "Not set",
                                    label = if (usernameText != null) "Username · Tap to copy link" else "Username",
                                    primaryColor = if (usernameText != null) ext.cyanAccent else MaterialTheme.colorScheme.onSurface,
                                    testTag = "profile_username_row",
                                    onClick = usernameText?.let { uname ->
                                        {
                                            clipboardManager.setText(AnnotatedString("https://t.me/$uname"))
                                            Toast.makeText(context, "Copied https://t.me/$uname", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                )
                            }
                            if (usernameText != null || state.telegramUserId > 0L) {
                                IconButton(
                                    onClick = { showQrPassDialog = true },
                                    modifier = Modifier
                                        .padding(end = 8.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("profile_qr_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.QrCode2,
                                        contentDescription = "Show Telegram QR Pass",
                                        tint = ext.cyanAccent
                                    )
                                }
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(start = 18.dp), thickness = 0.6.dp, color = ext.divider)
                        val bioDisplay = state.telegramBio.ifBlank { "Your App. Telegram's Infrastructure." }
                        ProfileClickableBioRow(
                            bio = bioDisplay,
                            linkColor = ext.cyanAccent,
                            onOpenLink = { rawUrl ->
                                if (onOpenLink != null) {
                                    onOpenLink(rawUrl)
                                } else {
                                    val resolved = when {
                                        rawUrl.startsWith("@") -> "https://t.me/${rawUrl.removePrefix("@")}"
                                        rawUrl.startsWith("http://") || rawUrl.startsWith("https://") -> rawUrl
                                        else -> "https://$rawUrl"
                                    }
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(resolved))
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }.onFailure {
                                        Toast.makeText(context, "No browser app found for $resolved", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        )
                        HorizontalDivider(modifier = Modifier.padding(start = 18.dp), thickness = 0.6.dp, color = ext.divider)
                        ProfileInfoRow(
                            primary = state.telegramBirthdateLabel ?: "Not set · Tap to set",
                            label = "Birthday & Age",
                            primaryColor = if (state.telegramBirthdateLabel != null) MaterialTheme.colorScheme.onSurface else ext.cyanAccent,
                            testTag = "profile_birthday_row",
                            onClick = { showBirthdayDialog = true }
                        )
                        HorizontalDivider(modifier = Modifier.padding(start = 18.dp), thickness = 0.6.dp, color = ext.divider)

                        // Telegram Session Status Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("profile_telegram_auth_card")
                                .clickable { onOpenTelegramAuth() }
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ext.telegramAccent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Telegram TDLib",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (state.tdLibConnected) "Telegram Account Connected" else "Sign In to Telegram",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = state.tdLibSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.subtleText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            SignalPulseDot(
                                color = if (state.tdLibConnected) ext.success else ext.warning,
                                isActive = state.tdLibConnected
                            )
                        }
                    }
                    SectionSeparatorBand()
                }

                // Telegram Profile Posts | Archived Posts Section
                item {
                    ProfileStoriesTabsSection(
                        postsUi = state.profilePosts,
                        selectedTab = selectedPostsTab,
                        isSignedIn = state.tdLibConnected,
                        onSelectTab = { selectedPostsTab = it },
                        onRefresh = onRefreshPosts,
                        onInspectStory = { inspectedStory = it }
                    )
                    SectionSeparatorBand()
                }

                // Classic Telegram Settings-style Navigation Rows
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ext.voidBackground)
                    ) {
                        Text(
                            text = "Account & Controls",
                            style = MaterialTheme.typography.titleSmall,
                            color = ext.cyanAccent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 4.dp)
                        )
                        ProfileMenuRow(
                            icon = Icons.Filled.Notifications,
                            title = "Notifications and Sounds",
                            subtitle = "Private chats, groups, channels & alerts",
                            badgeColor = Color(0xFFEF5350),
                            onClick = onOpenNotifications,
                            testTag = "profile_module_notifications"
                        )
                        ProfileMenuRow(
                            icon = Icons.Filled.Security,
                            title = "Privacy and Security",
                            subtitle = if (state.isKeystoreReady) "Blocked users, sessions & Keystore AES-256-GCM" else "Privacy rules & sessions",
                            badgeColor = Color(0xFF4CAF50),
                            onClick = onOpenPrivacySecurity,
                            testTag = "profile_module_privacy"
                        )
                        ProfileMenuRow(
                            icon = Icons.Filled.Storage,
                            title = "Data and Storage",
                            subtitle = state.storageUsageLabel,
                            badgeColor = Color(0xFF29B6F6),
                            onClick = onOpenStorage,
                            testTag = "profile_module_storage"
                        )
                        ProfileMenuRow(
                            icon = Icons.Filled.Star,
                            title = "Premium Account",
                            subtitle = when {
                                !state.tdLibConnected -> "Sign in with Telegram to sync Premium status"
                                state.telegramIsPremium -> "Active · 4 GB uploads & verified star badge"
                                else -> "Standard account · Synced via TDLib"
                            },
                            badgeColor = ext.warning,
                            onClick = { showPremiumDialog = true },
                            testTag = "profile_module_premium"
                        )
                        ProfileMenuRow(
                            icon = Icons.Filled.Settings,
                            title = "Settings & APK Updates",
                            subtitle = "Theme, GitHub release updater & logout",
                            badgeColor = Color(0xFF7E57C2),
                            onClick = onOpenSettings,
                            testTag = "profile_module_settings",
                            showDivider = false
                        )
                    }
                    SectionSeparatorBand()
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ext.voidBackground)
                    ) {
                        ProfileMenuRow(
                            icon = Icons.Filled.CloudUpload,
                            title = "Transfer Queue",
                            subtitle = "TDLib media uploads, downloads & ETA",
                            badgeColor = Color(0xFF26A69A),
                            onClick = onOpenUploadManager,
                            testTag = "profile_module_transfers"
                        )
                        ProfileMenuRow(
                            icon = Icons.Filled.Call,
                            title = "Telegram Calls & Dialer",
                            subtitle = "In-app Telegram voice & video calls (NTgCalls)",
                            badgeColor = Color(0xFFFFA726),
                            onClick = onOpenCalls,
                            testTag = "profile_module_calls"
                        )
                        ProfileMenuRow(
                            icon = Icons.Filled.Architecture,
                            title = "Architecture & Security Vault",
                            subtitle = "TDLib 1.8.70 MTProto & Keystore layers",
                            badgeColor = Color(0xFF5C6BC0),
                            onClick = onOpenArchitecture,
                            testTag = "profile_module_arch"
                        )
                        ProfileMenuRow(
                            icon = Icons.Filled.Replay,
                            title = "Replay Onboarding Tour",
                            subtitle = "Review BLACK MESSENGER setup overview",
                            badgeColor = Color(0xFF78909C),
                            onClick = onReplayOnboarding,
                            testTag = "profile_module_onboarding",
                            showDivider = false
                        )
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        val parts = state.telegramDisplayName.trim().split(" ", limit = 2)
        var firstNameInput by remember(showEditDialog, state.telegramDisplayName) {
            mutableStateOf(parts.getOrElse(0) { "" })
        }
        var lastNameInput by remember(showEditDialog, state.telegramDisplayName) {
            mutableStateOf(parts.getOrElse(1) { "" })
        }
        var bioInput by remember(showEditDialog, state.telegramBio) {
            mutableStateOf(state.telegramBio)
        }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = ext.elevatedSurface,
            title = { Text(if (state.tdLibConnected) "Edit Telegram Profile" else "Edit Local Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = firstNameInput,
                        onValueChange = { firstNameInput = it },
                        label = { Text("First Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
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
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateProfile(firstNameInput, lastNameInput, bioInput)
                        showEditDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.cyanAccent,
                        contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White
                    )
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text("Cancel", color = ext.subtleText)
                }
            }
        )
    }

    if (showBirthdayDialog) {
        BirthdayEditorDialog(
            initialBirthdate = state.telegramBirthdate,
            onSave = { day, month, year ->
                showBirthdayDialog = false
                onUpdateBirthdate(day, month, year)
            },
            onClear = {
                showBirthdayDialog = false
                onUpdateBirthdate(0, 0, 0)
            },
            onDismiss = { showBirthdayDialog = false }
        )
    }

    if (showQrPassDialog) {
        val shareHandle = state.telegramUsername?.takeIf { it.isNotBlank() }?.let { "https://t.me/$it" }
            ?: "tg://user?id=${state.telegramUserId}"
        TelegramQrPassDialog(
            displayName = state.telegramDisplayName,
            handleLabel = state.telegramUsername?.let { "@$it" } ?: "ID #${state.telegramUserId}",
            shareUrl = shareHandle,
            onCopy = {
                clipboardManager.setText(AnnotatedString(shareHandle))
                Toast.makeText(context, "Copied $shareHandle", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showQrPassDialog = false }
        )
    }

    inspectedStory?.let { story ->
        ProfileStoryViewerDialog(
            story = story,
            canToggleArchive = story.canTogglePosted && state.tdLibConnected,
            onToggleArchive = {
                inspectedStory = null
                onToggleStoryArchived(story)
            },
            onDismiss = { inspectedStory = null }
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
                onOpenTelegramAuth()
            },
            onDismiss = { showPremiumDialog = false }
        )
    }
}

@Composable
private fun SectionSeparatorBand() {
    val ext = LocalBlackExtendedColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(10.dp)
            .background(if (ext.isDark) Color(0xFF070A0F) else ext.elevatedSurface)
    )
}

@Composable
private fun ProfileQuickActionTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .minimumInteractiveComponentSize()
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        color = ext.cardSurface,
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ProfileInfoRow(
    primary: String,
    label: String,
    primaryColor: Color = MaterialTheme.colorScheme.onSurface,
    testTag: String? = null,
    onClick: (() -> Unit)? = null
) {
    val ext = LocalBlackExtendedColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .then(
                if (onClick != null) {
                    Modifier.clickable { onClick() }
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = primary,
            style = MaterialTheme.typography.bodyLarge,
            color = primaryColor
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = ext.subtleText
        )
    }
}

@Composable
private fun ProfileStoriesTabsSection(
    postsUi: TdLibProfilePostsUi,
    selectedTab: Int,
    isSignedIn: Boolean,
    onSelectTab: (Int) -> Unit,
    onRefresh: () -> Unit,
    onInspectStory: (TdLibProfileStoryUi) -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val items = if (selectedTab == 0) postsUi.posted else postsUi.archived
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ext.voidBackground)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProfilePostsTabChip(
                    label = "Posts (${postsUi.posted.size})",
                    selected = selectedTab == 0,
                    testTag = "profile_tab_posts",
                    onClick = { onSelectTab(0) }
                )
                ProfilePostsTabChip(
                    label = "Archived Posts (${postsUi.archived.size})",
                    selected = selectedTab == 1,
                    testTag = "profile_tab_archived",
                    onClick = { onSelectTab(1) }
                )
            }
            if (isSignedIn) {
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("profile_posts_refresh_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh profile posts",
                        tint = ext.cyanAccent
                    )
                }
            }
        }

        if (postsUi.isLoading) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = ext.cyanAccent)
                Spacer(modifier = Modifier.width(10.dp))
                Text("Loading profile stories...", style = MaterialTheme.typography.bodySmall, color = ext.subtleText)
            }
        } else if (items.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = ext.cardSurface,
                border = BorderStroke(1.dp, ext.cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (selectedTab == 0) Icons.Filled.PhotoLibrary else Icons.Filled.Archive,
                        contentDescription = null,
                        tint = ext.subtleText,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = if (!isSignedIn) {
                            "Sign in to sync your Telegram profile posts and archives"
                        } else if (selectedTab == 0) {
                            "No profile posts yet"
                        } else {
                            "No archived posts yet"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = if (selectedTab == 0) {
                            "Stories saved to your profile page on Telegram appear here."
                        } else {
                            "Archived Telegram stories only visible to you appear here."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.subtleText
                    )
                }
            }
        } else {
            val rows = items.chunked(3)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { story ->
                            ProfileStoryTile(
                                story = story,
                                modifier = Modifier.weight(1f),
                                onClick = { onInspectStory(story) }
                            )
                        }
                        repeat((3 - rowItems.size).coerceAtLeast(0)) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfilePostsTabChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        color = if (selected) ext.cyanAccent.copy(alpha = 0.16f) else ext.cardSurface,
        border = BorderStroke(1.dp, if (selected) ext.cyanAccent else ext.cardBorder)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) ext.cyanAccent else ext.subtleText,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
internal fun ProfileStoryTile(
    story: TdLibProfileStoryUi,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    Surface(
        modifier = modifier
            .aspectRatio(0.78f)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .testTag("story_tile_${story.storyId}"),
        shape = RoundedCornerShape(12.dp),
        color = ext.cardSurface,
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val localFile = story.previewLocalPath?.let { File(it) }?.takeIf { it.exists() }
            if (localFile != null) {
                AsyncImage(
                    model = localFile,
                    contentDescription = story.caption.ifBlank { "Profile story #${story.storyId}" },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ext.elevatedSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (story.mediaKind == ProfileStoryMediaKind.VIDEO) Icons.Filled.PlayArrow else Icons.Filled.PhotoLibrary,
                        contentDescription = null,
                        tint = ext.cyanAccent,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            if (story.mediaKind == ProfileStoryMediaKind.VIDEO) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                    shape = CircleShape,
                    color = ext.voidBackground.copy(alpha = 0.72f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Video story",
                        tint = Color.White,
                        modifier = Modifier
                            .padding(4.dp)
                            .size(14.dp)
                    )
                }
            }
            if (story.caption.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .background(ext.voidBackground.copy(alpha = 0.72f))
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = story.caption,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun BirthdayEditorDialog(
    initialBirthdate: TdLibAuthState.BirthdateValue?,
    onSave: (day: Int, month: Int, year: Int) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val onAccent = if (ext.isDark) Color(0xFF05070A) else Color.White
    var dayText by remember(initialBirthdate) { mutableStateOf(initialBirthdate?.day?.takeIf { it > 0 }?.toString() ?: "") }
    var monthText by remember(initialBirthdate) { mutableStateOf(initialBirthdate?.month?.takeIf { it > 0 }?.toString() ?: "") }
    var yearText by remember(initialBirthdate) { mutableStateOf(initialBirthdate?.year?.takeIf { it > 0 }?.toString() ?: "") }

    val dayVal = dayText.trim().toIntOrNull() ?: 0
    val monthVal = monthText.trim().toIntOrNull() ?: 0
    val yearVal = yearText.trim().toIntOrNull() ?: 0
    val isValid = dayVal in 1..31 && monthVal in 1..12 && (yearText.isBlank() || yearVal in 1900..2025)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.elevatedSurface,
        icon = { Icon(Icons.Filled.Cake, contentDescription = null, tint = ext.cyanAccent) },
        title = { Text("Set Telegram Birthday", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Enter your day, month, and optional birth year to display your birthday and age on Telegram.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.subtleText
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dayText,
                        onValueChange = { if (it.length <= 2) dayText = it.filter(Char::isDigit) },
                        label = { Text("Day (1-31)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("birthday_day_input")
                    )
                    OutlinedTextField(
                        value = monthText,
                        onValueChange = { if (it.length <= 2) monthText = it.filter(Char::isDigit) },
                        label = { Text("Month (1-12)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("birthday_month_input")
                    )
                }
                OutlinedTextField(
                    value = yearText,
                    onValueChange = { if (it.length <= 4) yearText = it.filter(Char::isDigit) },
                    label = { Text("Birth Year (e.g. 2002, optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("birthday_year_input")
                )
                if (initialBirthdate != null) {
                    TextButton(
                        onClick = onClear,
                        modifier = Modifier.testTag("birthday_clear_btn")
                    ) {
                        Text("Remove Birthday", color = ext.danger)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(dayVal, monthVal, yearVal) },
                enabled = isValid,
                colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent, contentColor = onAccent),
                modifier = Modifier.testTag("birthday_save_btn")
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = ext.subtleText)
            }
        }
    )
}

@Composable
internal fun TelegramQrPassDialog(
    displayName: String,
    handleLabel: String,
    shareUrl: String,
    onCopy: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val onAccent = if (ext.isDark) Color(0xFF05070A) else Color.White
    val matrixColor = ext.cyanAccent
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.elevatedSurface,
        title = { Text(displayName, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ext.voidBackground,
                    border = BorderStroke(1.dp, ext.cyanAccent.copy(alpha = 0.4f)),
                    modifier = Modifier.size(164.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    ) {
                        val grid = 11
                        val cell = size.width / grid
                        val hashSeed = shareUrl.hashCode()
                        for (r in 0 until grid) {
                            for (c in 0 until grid) {
                                val isFinder = (r < 3 && c < 3) || (r < 3 && c >= grid - 3) || (r >= grid - 3 && c < 3)
                                val bit = ((hashSeed ushr ((r * 7 + c * 13) and 31)) and 1) == 1 || (r + c) % 3 == 0
                                if (isFinder || bit) {
                                    drawRect(
                                        color = matrixColor,
                                        topLeft = Offset(c * cell + 1f, r * cell + 1f),
                                        size = Size(cell - 2f, cell - 2f)
                                    )
                                }
                            }
                        }
                    }
                }
                Text(handleLabel, style = MaterialTheme.typography.titleMedium, color = ext.cyanAccent, fontWeight = FontWeight.Bold)
                Text(shareUrl, style = MaterialTheme.typography.bodySmall, color = ext.subtleText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        confirmButton = {
            Button(
                onClick = onCopy,
                colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent, contentColor = onAccent)
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy Link")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = ext.subtleText)
            }
        }
    )
}

@Composable
internal fun ProfileStoryViewerDialog(
    story: TdLibProfileStoryUi,
    canToggleArchive: Boolean,
    onToggleArchive: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val dateLabel = remember(story.dateSec) {
        if (story.dateSec <= 0) "Telegram Story" else SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.getDefault()).format(Date(story.dateSec.toLong() * 1000L))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.elevatedSurface,
        title = {
            Text(
                text = if (story.isPostedToProfile) "Profile Post" else "Archived Post",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            val context = LocalContext.current
            val videoFile = remember(story.storyId, story.videoLocalPath) {
                story.videoLocalPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
            }
            var videoError by remember(story.storyId) { mutableStateOf<String?>(null) }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val localFile = story.previewLocalPath?.let { File(it) }?.takeIf { it.exists() }
                if (story.isUnsupported || story.mediaKind == ProfileStoryMediaKind.UNSUPPORTED) {
                    Text(
                        text = if (story.isLive) "Live story stream cannot be played here." else "Unsupported or restricted Telegram story.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.subtleText
                    )
                } else if (story.mediaKind == ProfileStoryMediaKind.VIDEO && videoFile != null && videoError == null) {
                    val exoPlayer = remember(videoFile.absolutePath) {
                        ExoPlayer.Builder(context).build().apply {
                            addListener(object : Player.Listener {
                                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                                    videoError = error.localizedMessage ?: "Unable to play profile video."
                                }
                            })
                            setMediaItem(MediaItem.fromUri(Uri.fromFile(videoFile)))
                            repeatMode = Player.REPEAT_MODE_ONE
                            prepare()
                            playWhenReady = true
                        }
                    }
                    DisposableEffect(videoFile.absolutePath) {
                        onDispose { exoPlayer.release() }
                    }
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                player = exoPlayer
                                useController = true
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .testTag("profile_story_video_player")
                    )
                } else if (localFile != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = localFile,
                            contentDescription = story.caption,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (story.mediaKind == ProfileStoryMediaKind.VIDEO) {
                            if (videoError != null) {
                                Text(videoError ?: "Video error", style = MaterialTheme.typography.labelMedium, color = Color.White)
                            } else {
                                CircularProgressIndicator(color = ext.cyanAccent)
                            }
                        }
                    }
                } else if (videoError != null) {
                    Text(videoError ?: "Unable to play video", style = MaterialTheme.typography.bodySmall, color = ext.danger)
                }
                Text(dateLabel, style = MaterialTheme.typography.labelMedium, color = ext.cyanAccent)
                if (story.caption.isNotBlank()) {
                    Text(story.caption, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            if (canToggleArchive) {
                OutlinedButton(
                    onClick = onToggleArchive,
                    border = BorderStroke(1.dp, ext.cyanAccent),
                    modifier = Modifier.testTag("story_toggle_archive_btn")
                ) {
                    Icon(
                        imageVector = if (story.isPostedToProfile) Icons.Filled.Archive else Icons.Filled.Unarchive,
                        contentDescription = null,
                        tint = ext.cyanAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (story.isPostedToProfile) "Archive Post" else "Post to Profile",
                        color = ext.cyanAccent
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = ext.subtleText)
            }
        }
    )
}

@Composable
private fun ProfileClickableBioRow(
    bio: String,
    linkColor: Color,
    onOpenLink: (String) -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val baseColor = MaterialTheme.colorScheme.onSurface
    val annotated = remember(bio, linkColor, baseColor) {
        buildAnnotatedString {
            append(bio)
            val linkStyle = TextLinkStyles(
                style = SpanStyle(
                    color = linkColor,
                    textDecoration = TextDecoration.Underline,
                    fontWeight = FontWeight.Medium
                )
            )
            val pattern = Regex("""(https?://[^\s]+|t\.me/[A-Za-z0-9_+./-]+|@[A-Za-z0-9_]{3,})""")
            pattern.findAll(bio).forEachIndexed { idx, match ->
                val target = match.value
                addLink(
                    LinkAnnotation.Clickable(
                        tag = "profile_bio_link_$idx",
                        styles = linkStyle,
                        linkInteractionListener = { onOpenLink(target) }
                    ),
                    match.range.first,
                    match.range.last + 1
                )
            }
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = annotated,
            style = MaterialTheme.typography.bodyLarge.copy(color = baseColor)
        )
        Text(
            text = "Bio",
            style = MaterialTheme.typography.bodySmall,
            color = ext.subtleText
        )
    }
}

@Composable
private fun ProfileMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeColor: Color,
    onClick: () -> Unit,
    testTag: String,
    showDivider: Boolean = true
) {
    val ext = LocalBlackExtendedColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag(testTag)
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
                Icon(icon, contentDescription = title, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 68.dp),
                thickness = 0.6.dp,
                color = ext.divider
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun BlackProfileDarkPreview() {
    BlackMessengerTheme(themePreference = ThemePreference.DARK) {
        BlackProfileContent(
            state = SettingsUiState(
                tdLibConnected = true,
                telegramDisplayName = "Yeasin Ali",
                telegramUsername = "yeasin_ali",
                isKeystoreReady = true,
                storageUsageLabel = "1.42 MB in local app storage"
            ),
            onToggleLightDark = {},
            onPickAvatarPhoto = {},
            onUpdateProfile = { _, _, _ -> },
            onOpenSettings = {},
            onOpenTelegramAuth = {},
            onOpenPrivacySecurity = {},
            onOpenStorage = {},
            onOpenNotifications = {},
            onOpenUploadManager = {},
            onOpenCalls = {},
            onOpenArchitecture = {},
            onReplayOnboarding = {}
        )
    }
}
