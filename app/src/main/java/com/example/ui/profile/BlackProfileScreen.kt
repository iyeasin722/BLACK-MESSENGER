package com.example.ui.profile

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.R
import com.example.core.designsystem.BlackMastheadBar
import com.example.core.designsystem.HonestStatusChip
import com.example.core.designsystem.SectionHeader
import com.example.core.designsystem.SignalPulseDot
import com.example.core.model.ThemePreference
import com.example.ui.settings.SettingsUiState
import com.example.ui.settings.SettingsViewModel
import com.example.ui.theme.BlackMessengerTheme
import com.example.ui.theme.LocalBlackExtendedColors

@Composable
fun BlackProfileScreen(
    onOpenSettings: () -> Unit,
    onOpenBlackAuth: () -> Unit,
    onOpenTelegramAuth: () -> Unit,
    onOpenUploadManager: () -> Unit,
    onOpenCalls: () -> Unit,
    onOpenArchitecture: () -> Unit,
    onReplayOnboarding: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    BlackProfileContent(
        state = state,
        onToggleLightDark = { isDark ->
            viewModel.setThemePreference(if (isDark) ThemePreference.LIGHT else ThemePreference.DARK)
        },
        onUpdateProfile = viewModel::updateProfile,
        onOpenSettings = onOpenSettings,
        onOpenBlackAuth = onOpenBlackAuth,
        onOpenTelegramAuth = onOpenTelegramAuth,
        onOpenUploadManager = onOpenUploadManager,
        onOpenCalls = onOpenCalls,
        onOpenArchitecture = onOpenArchitecture,
        onReplayOnboarding = { viewModel.replayOnboarding(onReplayOnboarding) }
    )
}

@Composable
fun BlackProfileContent(
    state: SettingsUiState,
    onToggleLightDark: (Boolean) -> Unit,
    onUpdateProfile: (String, String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBlackAuth: () -> Unit,
    onOpenTelegramAuth: () -> Unit,
    onOpenUploadManager: () -> Unit,
    onOpenCalls: () -> Unit,
    onOpenArchitecture: () -> Unit,
    onReplayOnboarding: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    var showEditDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = ext.voidBackground,
        topBar = {
            BlackMastheadBar(
                title = "BLACK PROFILE",
                subtitle = "PERSONAL IDENTITY & ENGINES",
                actions = {
                    IconButton(
                        onClick = { onToggleLightDark(ext.isDark) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("profile_theme_toggle_btn")
                    ) {
                        Icon(
                            imageVector = if (ext.isDark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                            contentDescription = if (ext.isDark) "Switch to light mode" else "Switch to dark mode",
                            tint = ext.cyanAccent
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
                            contentDescription = "Open BLACK Settings",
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero Identity Card
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.extraLarge,
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, ext.cyanAccent.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_avatar_yeasin),
                                    contentDescription = state.profile.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(RoundedCornerShape(22.dp))
                                        .border(1.5.dp, ext.cyanAccent, RoundedCornerShape(22.dp))
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = state.profile.displayName,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = state.blackUsername?.let { "@$it · BLACK Node" }
                                            ?: "Local Identity · Powered by Yeasin XYZ",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ext.cyanAccent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    HonestStatusChip(
                                        label = if (state.isKeystoreReady) "KEYSTORE AES-256-GCM READY" else "LOCAL VAULT",
                                        accentColor = if (state.isKeystoreReady) ext.success else ext.warning
                                    )
                                }
                            }

                            Text(
                                text = state.profile.bio,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.subtleText
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { showEditDialog = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("profile_edit_btn"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ext.cyanAccent,
                                        contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White
                                    )
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Edit Identity")
                                }
                                OutlinedButton(
                                    onClick = onOpenSettings,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, ext.cardBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("profile_open_settings_btn")
                                ) {
                                    Icon(Icons.Filled.Settings, contentDescription = null, tint = ext.cyanAccent, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("BLACK Settings", color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "Independent Engine Accounts",
                        subtitle = "Isolated tokens, transports & local databases"
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EngineAccountCard(
                            engineTitle = "BLACK SERVER",
                            accountLine = state.blackUsername?.let { "@$it" } ?: "Not signed in",
                            detailLine = state.blackBaseUrl,
                            icon = Icons.Filled.Hub,
                            accent = ext.cyanAccent,
                            isConnected = state.blackUsername != null,
                            onClick = onOpenBlackAuth,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_black_auth_card")
                        )
                        EngineAccountCard(
                            engineTitle = "TELEGRAM TDLIB",
                            accountLine = if (state.tdLibConnected) "MTProto Active" else "Auth Required",
                            detailLine = state.tdLibSummary,
                            icon = Icons.AutoMirrored.Filled.Send,
                            accent = ext.telegramAccent,
                            isConnected = state.tdLibConnected,
                            onClick = onOpenTelegramAuth,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_telegram_auth_card")
                        )
                    }
                }

                item {
                    SectionHeader(
                        title = "Workspace & Modules",
                        subtitle = "Storage: ${state.storageUsageLabel}"
                    )
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ProfileActionCard(
                            icon = Icons.Filled.Settings,
                            title = "BLACK SETTINGS",
                            subtitle = "Theme, privacy shield, notifications, cache & logout",
                            accent = ext.cyanAccent,
                            onClick = onOpenSettings,
                            testTag = "profile_module_settings"
                        )
                        ProfileActionCard(
                            icon = Icons.Filled.CloudUpload,
                            title = "BLACK TRANSFER",
                            subtitle = "Resumable upload queue, speed telemetry & ETA",
                            accent = ext.cyanAccent,
                            onClick = onOpenUploadManager,
                            testTag = "profile_module_transfers"
                        )
                        ProfileActionCard(
                            icon = Icons.Filled.Call,
                            title = "BLACK Voice & Video Calls",
                            subtitle = "BLACK WebRTC P2P calling & history · Telegram pending (no libtgcalls)",
                            accent = ext.cyanAccent,
                            onClick = onOpenCalls,
                            testTag = "profile_module_calls"
                        )
                        ProfileActionCard(
                            icon = Icons.Filled.Architecture,
                            title = "System Schema & Security Vault",
                            subtitle = "View PostgreSQL schema, Keystore AES-256-GCM & TDLib isolation",
                            accent = ext.success,
                            onClick = onOpenArchitecture,
                            testTag = "profile_module_arch"
                        )
                        ProfileActionCard(
                            icon = Icons.Filled.Replay,
                            title = "Replay Onboarding Tour",
                            subtitle = "Review BLACK MESSENGER 1.0 dual-engine overview",
                            accent = ext.subtleText,
                            onClick = onReplayOnboarding,
                            testTag = "profile_module_onboarding"
                        )
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        var nameInput by remember { mutableStateOf(state.profile.displayName) }
        var bioInput by remember { mutableStateOf(state.profile.bio) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = ext.elevatedSurface,
            title = { Text("Edit Local Identity") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = bioInput,
                        onValueChange = { bioInput = it },
                        label = { Text("Bio / Status") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateProfile(nameInput, bioInput)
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
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun EngineAccountCard(
    engineTitle: String,
    accountLine: String,
    detailLine: String,
    icon: ImageVector,
    accent: Color,
    isConnected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .clickable { onClick() },
        shape = MaterialTheme.shapes.large,
        color = ext.cardSurface,
        border = BorderStroke(1.dp, if (isConnected) accent.copy(alpha = 0.45f) else ext.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, contentDescription = engineTitle, tint = accent, modifier = Modifier.size(20.dp))
                SignalPulseDot(color = if (isConnected) ext.success else ext.warning, isActive = isConnected)
            }
            Text(
                text = engineTitle,
                style = MaterialTheme.typography.labelMedium,
                color = ext.subtleText
            )
            Text(
                text = accountLine,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = detailLine,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ProfileActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val ext = LocalBlackExtendedColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .clickable { onClick() },
        shape = MaterialTheme.shapes.large,
        color = ext.cardSurface,
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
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
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = ext.subtleText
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
                blackUsername = "yeasin_ali",
                blackBaseUrl = "https://api.blackmessenger.example.com",
                isKeystoreReady = true,
                storageUsageLabel = "1.42 MB in app storage"
            ),
            onToggleLightDark = {},
            onUpdateProfile = { _, _ -> },
            onOpenSettings = {},
            onOpenBlackAuth = {},
            onOpenTelegramAuth = {},
            onOpenUploadManager = {},
            onOpenCalls = {},
            onOpenArchitecture = {},
            onReplayOnboarding = {}
        )
    }
}
