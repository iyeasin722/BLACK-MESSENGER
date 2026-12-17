package com.example.ui.black

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.designsystem.BlackMastheadBar
import com.example.core.designsystem.BlackMonogramTile
import com.example.core.designsystem.BlackMonolithMark
import com.example.core.designsystem.HonestStatusChip
import com.example.core.designsystem.SectionHeader
import com.example.core.model.ThemePreference
import com.example.navigation.DrawerUiState
import com.example.ui.theme.BlackMessengerTheme
import com.example.ui.theme.LocalBlackExtendedColors

private data class BlackWorkspaceTile(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val badge: String? = null,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
fun BlackHubScreen(
    state: DrawerUiState,
    hasFloatingBottomBar: Boolean = false,
    onOpenDrawer: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenTelegramAuth: () -> Unit,
    onOpenTelegramSection: () -> Unit,
    onOpenSecretContacts: () -> Unit,
    onOpenVideoPlayer: () -> Unit,
    onOpenCalls: () -> Unit,
    onOpenSavedMessages: () -> Unit,
    onOpenUploadManager: () -> Unit,
    onOpenCloudSync: () -> Unit,
    onOpenPrivacySecurity: () -> Unit,
    onOpenArchitecture: () -> Unit,
    onOpenSettings: () -> Unit
) {
    BlackHubContent(
        state = state,
        hasFloatingBottomBar = hasFloatingBottomBar,
        onOpenDrawer = onOpenDrawer,
        onOpenProfile = onOpenProfile,
        onOpenTelegramAuth = onOpenTelegramAuth,
        onOpenTelegramSection = onOpenTelegramSection,
        onOpenSecretContacts = onOpenSecretContacts,
        onOpenVideoPlayer = onOpenVideoPlayer,
        onOpenCalls = onOpenCalls,
        onOpenSavedMessages = onOpenSavedMessages,
        onOpenUploadManager = onOpenUploadManager,
        onOpenCloudSync = onOpenCloudSync,
        onOpenPrivacySecurity = onOpenPrivacySecurity,
        onOpenArchitecture = onOpenArchitecture,
        onOpenSettings = onOpenSettings
    )
}

@Composable
fun BlackHubContent(
    state: DrawerUiState,
    hasFloatingBottomBar: Boolean = false,
    onOpenDrawer: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onOpenTelegramAuth: () -> Unit = {},
    onOpenTelegramSection: () -> Unit = {},
    onOpenSecretContacts: () -> Unit = {},
    onOpenVideoPlayer: () -> Unit = {},
    onOpenCalls: () -> Unit = {},
    onOpenSavedMessages: () -> Unit = {},
    onOpenUploadManager: () -> Unit = {},
    onOpenCloudSync: () -> Unit = {},
    onOpenPrivacySecurity: () -> Unit = {},
    onOpenArchitecture: () -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    val ext = LocalBlackExtendedColors.current
    val accent = ext.cyanAccent

    val tiles = listOf(
        BlackWorkspaceTile(
            title = "Secret Chats",
            subtitle = "Device-key MTProto E2E",
            icon = Icons.Filled.Lock,
            testTag = "black_tile_secret_chats",
            onClick = onOpenSecretContacts
        ),
        BlackWorkspaceTile(
            title = stringResource(R.string.video_player_title),
            subtitle = "Media3 & Telegram stream",
            icon = Icons.Filled.Movie,
            testTag = "black_tile_video_player",
            onClick = onOpenVideoPlayer
        ),
        BlackWorkspaceTile(
            title = "Voice & Video",
            subtitle = "NTgCalls P2P calls",
            icon = Icons.Filled.Call,
            testTag = "black_tile_calls",
            onClick = onOpenCalls
        ),
        BlackWorkspaceTile(
            title = "Saved Messages",
            subtitle = "Personal cloud vault",
            icon = Icons.Filled.Bookmark,
            testTag = "black_tile_saved",
            onClick = onOpenSavedMessages
        ),
        BlackWorkspaceTile(
            title = "Transfer Queue",
            subtitle = if (state.activeUploads > 0) "${state.activeUploads} active tasks" else "Uploads & downloads",
            icon = Icons.Filled.CloudUpload,
            badge = state.activeUploads.takeIf { it > 0 }?.toString(),
            testTag = "black_tile_uploads",
            onClick = onOpenUploadManager
        ),
        BlackWorkspaceTile(
            title = "Cloud Vault",
            subtitle = "Firebase backup & sync",
            icon = Icons.Filled.CloudDone,
            testTag = "black_tile_cloud_sync",
            onClick = onOpenCloudSync
        ),
        BlackWorkspaceTile(
            title = "Privacy & Lock",
            subtitle = "Sessions & security",
            icon = Icons.Filled.Security,
            testTag = "black_tile_privacy",
            onClick = onOpenPrivacySecurity
        ),
        BlackWorkspaceTile(
            title = "Architecture",
            subtitle = "TDLib & diagnostics",
            icon = Icons.Filled.Info,
            testTag = "black_tile_architecture",
            onClick = onOpenArchitecture
        )
    )

    Scaffold(
        containerColor = ext.voidBackground,
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                BlackMastheadBar(
                    title = stringResource(R.string.nav_black),
                    subtitle = stringResource(R.string.black_hub_subtitle),
                    showMenu = true,
                    onMenuClick = onOpenDrawer,
                    actions = {
                        IconButton(
                            onClick = onOpenTelegramSection,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("black_top_telegram_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Forum,
                                contentDescription = stringResource(R.string.nav_telegram),
                                tint = ext.telegramAccent
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("black_top_settings_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = stringResource(R.string.nav_settings),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                )
                HorizontalDivider(thickness = 0.6.dp, color = ext.divider)
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(ext.voidBackground)
                .testTag("black_hub_screen"),
            contentAlignment = Alignment.TopCenter
        ) {
            val columns = if (maxWidth >= 600.dp) 3 else 2

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 880.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 16.dp,
                    bottom = if (hasFloatingBottomBar) 120.dp else 40.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item(key = "black_hero_identity") {
                    BlackIdentityHeroCard(
                        state = state,
                        onOpenProfile = if (state.isTelegramReady) onOpenProfile else onOpenTelegramAuth
                    )
                }

                item(key = "black_metrics_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BlackMetricChip(
                            label = "UNREAD",
                            value = state.totalUnreadCount.toString(),
                            accent = ext.telegramAccent,
                            testTag = "black_metric_unread",
                            modifier = Modifier.weight(1f)
                        )
                        BlackMetricChip(
                            label = "TRANSFERS",
                            value = state.activeUploads.toString(),
                            accent = accent,
                            testTag = "black_metric_transfers",
                            modifier = Modifier.weight(1f)
                        )
                        BlackMetricChip(
                            label = "ACCOUNTS",
                            value = state.accounts.size.coerceAtLeast(if (state.isTelegramReady) 1 else 0).toString(),
                            accent = ext.success,
                            testTag = "black_metric_accounts",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item(key = "black_modules_header") {
                    SectionHeader(
                        title = stringResource(R.string.black_hub_title),
                        subtitle = stringResource(R.string.brand_tagline)
                    )
                }

                item(key = "black_modules_grid") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        tiles.chunked(columns).forEach { rowTiles ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                rowTiles.forEach { tile ->
                                    BlackModuleCard(
                                        tile = tile,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(columns - rowTiles.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BlackIdentityHeroCard(
    state: DrawerUiState,
    onOpenProfile: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val accent = ext.cyanAccent

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .minimumInteractiveComponentSize()
            .clickable(onClick = onOpenProfile)
            .testTag("black_hero_profile_card"),
        shape = RoundedCornerShape(20.dp),
        color = ext.cardSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accent.copy(alpha = if (ext.isDark) 0.18f else 0.10f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.92f, size.height * 0.12f),
                            radius = size.width * 0.72f
                        )
                    )
                }
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BlackMonolithMark(size = 28.dp, accent = accent)
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.labelLarge,
                            color = accent,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp
                        )
                    }
                    HonestStatusChip(
                        label = state.telegramStatus,
                        accentColor = if (state.isTelegramReady) ext.success else ext.warning
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    BlackMonogramTile(
                        name = state.displayName,
                        sizeDp = 50,
                        photoPath = state.profilePhotoPath
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = state.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = state.secondaryLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.subtleText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(ext.elevatedSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Open profile",
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BlackMetricChip(
    label: String,
    value: String,
    accent: Color,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current
    Surface(
        modifier = modifier.testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = ext.cardSurface,
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = ext.subtleText,
                letterSpacing = 0.8.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BlackModuleCard(
    tile: BlackWorkspaceTile,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current
    val accent = ext.cyanAccent

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .minimumInteractiveComponentSize()
            .clickable(onClick = tile.onClick)
            .testTag(tile.testTag),
        shape = RoundedCornerShape(16.dp),
        color = ext.cardSurface,
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(ext.elevatedSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = tile.icon,
                        contentDescription = tile.title,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (tile.badge != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accent
                    ) {
                        Text(
                            text = tile.badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = tile.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = tile.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.subtleText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun BlackHubDarkPreview() {
    BlackMessengerTheme(themePreference = ThemePreference.DARK) {
        BlackHubContent(
            state = DrawerUiState(
                displayName = "Yeasin Ali",
                secondaryLine = "+880••••12 · @yeasin",
                telegramStatus = "Connected",
                isTelegramReady = true,
                activeUploads = 2,
                totalUnreadCount = 14
            )
        )
    }
}
