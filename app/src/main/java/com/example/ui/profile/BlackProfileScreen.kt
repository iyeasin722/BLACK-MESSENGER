package com.example.ui.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.core.designsystem.BannerTone
import com.example.core.designsystem.BlackMastheadBar
import com.example.core.designsystem.BlackMonogramTile
import com.example.core.designsystem.IntegrationBanner
import com.example.core.designsystem.SignalPulseDot
import com.example.core.model.ThemePreference
import com.example.ui.settings.SettingsUiState
import com.example.ui.settings.SettingsViewModel
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import com.example.ui.theme.BlackMessengerTheme
import com.example.ui.theme.LocalBlackExtendedColors
import java.io.File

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
        onDismissBanner = viewModel::dismissStatusMessage,
        onOpenSettings = onOpenSettings,
        onOpenTelegramAuth = onOpenTelegramAuth,
        onOpenPrivacySecurity = onOpenPrivacySecurity,
        onOpenStorage = onOpenStorage,
        onOpenNotifications = onOpenNotifications,
        onOpenUploadManager = onOpenUploadManager,
        onOpenCalls = onOpenCalls,
        onOpenArchitecture = onOpenArchitecture,
        onReplayOnboarding = { viewModel.replayOnboarding(onReplayOnboarding) }
    )
}

@Composable
fun BlackProfileContent(
    state: SettingsUiState,
    onBack: () -> Unit = {},
    onToggleLightDark: (Boolean) -> Unit,
    onPickAvatarPhoto: () -> Unit,
    onUpdateProfile: (String, String, String) -> Unit,
    onDismissBanner: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenTelegramAuth: () -> Unit,
    onOpenPrivacySecurity: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenUploadManager: () -> Unit,
    onOpenCalls: () -> Unit,
    onOpenArchitecture: () -> Unit,
    onReplayOnboarding: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var showEditDialog by remember { mutableStateOf(false) }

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
                                Text(
                                    text = state.telegramDisplayName,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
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
                        val usernameText = state.telegramUsername?.takeIf { it.isNotBlank() }
                        ProfileInfoRow(
                            primary = usernameText?.let { "@$it" } ?: "Not set",
                            label = if (usernameText != null) "Username · Tap to copy link" else "Username",
                            primaryColor = if (usernameText != null) ext.cyanAccent else MaterialTheme.colorScheme.onSurface,
                            onClick = usernameText?.let { uname ->
                                {
                                    clipboardManager.setText(AnnotatedString("https://t.me/$uname"))
                                    Toast.makeText(context, "Copied https://t.me/$uname", Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                        HorizontalDivider(modifier = Modifier.padding(start = 18.dp), thickness = 0.6.dp, color = ext.divider)
                        val bioDisplay = state.telegramBio.ifBlank { "Your App. Telegram's Infrastructure." }
                        ProfileClickableBioRow(
                            bio = bioDisplay,
                            linkColor = ext.cyanAccent,
                            onOpenLink = { rawUrl ->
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
                            title = "Telegram Calls Status",
                            subtitle = "Calling capability audit (pending libtgcalls)",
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
    onClick: (() -> Unit)? = null
) {
    val ext = LocalBlackExtendedColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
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
