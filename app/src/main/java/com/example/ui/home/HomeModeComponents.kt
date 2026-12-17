package com.example.ui.home

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.designsystem.BlackMonolithMark
import com.example.core.designsystem.SectionHeader
import com.example.ui.theme.LocalBlackExtendedColors

enum class HomeWorkspaceMode(
    @param:StringRes val labelRes: Int,
    val testTag: String
) {
    ALL(R.string.home_mode_all, "home_mode_all"),
    TELEGRAM(R.string.home_mode_telegram, "home_mode_telegram"),
    BLACK(R.string.home_mode_black, "home_mode_black")
}

/**
 * Compact obsidian & cyan segmented mode selector pinned beneath the Home masthead.
 */
@Composable
fun HomeModeSelectorBar(
    selectedMode: HomeWorkspaceMode,
    unreadCount: Int,
    secretChatCount: Int,
    onSelectMode: (HomeWorkspaceMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(ext.topBarSurface)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag("home_mode_selector_bar")
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = ext.cardSurface,
            border = BorderStroke(1.dp, ext.cardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HomeWorkspaceMode.entries.forEach { mode ->
                    val selected = mode == selectedMode
                    val modeAccent = if (mode == HomeWorkspaceMode.TELEGRAM) {
                        ext.telegramAccent
                    } else {
                        ext.cyanAccent
                    }
                    val containerColor by animateColorAsState(
                        targetValue = if (selected) {
                            modeAccent.copy(alpha = if (ext.isDark) 0.18f else 0.14f)
                        } else {
                            Color.Transparent
                        },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "mode_pill_bg_${mode.name}"
                    )
                    val borderColor by animateColorAsState(
                        targetValue = if (selected) modeAccent.copy(alpha = 0.55f) else Color.Transparent,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "mode_pill_border_${mode.name}"
                    )
                    val textColor by animateColorAsState(
                        targetValue = if (selected) modeAccent else ext.subtleText,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "mode_pill_text_${mode.name}"
                    )

                    val badgeText = when (mode) {
                        HomeWorkspaceMode.TELEGRAM -> unreadCount.takeIf { it > 0 }?.let { if (it > 99) "99+" else it.toString() }
                        HomeWorkspaceMode.BLACK -> secretChatCount.takeIf { it > 0 }?.toString()
                        HomeWorkspaceMode.ALL -> null
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(11.dp))
                            .minimumInteractiveComponentSize()
                            .clickable { onSelectMode(mode) }
                            .testTag(mode.testTag),
                        shape = RoundedCornerShape(11.dp),
                        color = containerColor,
                        border = BorderStroke(if (selected) 1.dp else 0.dp, borderColor)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(mode.labelRes),
                                style = MaterialTheme.typography.labelLarge,
                                color = textColor,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                letterSpacing = if (mode == HomeWorkspaceMode.BLACK) 0.8.sp else 0.2.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (badgeText != null) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) modeAccent else ext.elevatedSurface)
                                        .padding(horizontal = 5.dp, vertical = 1.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = badgeText,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else ext.subtleText,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dual-mode spotlight cards offering instant visual selection between Telegram and BLACK modes.
 */
@Composable
fun HomeDualModeSpotlightRow(
    selectedMode: HomeWorkspaceMode,
    unreadCount: Int,
    activeUploadCount: Int,
    secretChatCount: Int,
    connectionLabel: String,
    isTelegramReady: Boolean,
    onSelectTelegramMode: () -> Unit,
    onSelectBlackMode: () -> Unit,
    onOpenTelegramSection: () -> Unit,
    onOpenBlackSection: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("home_dual_mode_cards"),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HomeSpotlightModeCard(
            title = stringResource(R.string.home_mode_telegram),
            metric = if (isTelegramReady) {
                if (unreadCount > 0) "$unreadCount unread · $connectionLabel" else connectionLabel
            } else {
                "Sign in required"
            },
            accent = ext.telegramAccent,
            isActive = selectedMode == HomeWorkspaceMode.TELEGRAM,
            testTag = "home_card_telegram_mode",
            onCardClick = {
                if (selectedMode == HomeWorkspaceMode.TELEGRAM) {
                    onOpenTelegramSection()
                } else {
                    onSelectTelegramMode()
                }
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Forum,
                    contentDescription = stringResource(R.string.home_mode_telegram),
                    tint = ext.telegramAccent,
                    modifier = Modifier.size(18.dp)
                )
            },
            modifier = Modifier.weight(1f)
        )

        HomeSpotlightModeCard(
            title = stringResource(R.string.home_mode_black),
            metric = when {
                activeUploadCount > 0 -> "$activeUploadCount active transfer${if (activeUploadCount == 1) "" else "s"}"
                secretChatCount > 0 -> "$secretChatCount secret · Player & Vault"
                else -> "Vault · Player · Calls"
            },
            accent = ext.cyanAccent,
            isActive = selectedMode == HomeWorkspaceMode.BLACK,
            testTag = "home_card_black_mode",
            onCardClick = {
                if (selectedMode == HomeWorkspaceMode.BLACK) {
                    onOpenBlackSection()
                } else {
                    onSelectBlackMode()
                }
            },
            leadingIcon = {
                BlackMonolithMark(size = 20.dp, accent = ext.cyanAccent)
            },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun HomeSpotlightModeCard(
    title: String,
    metric: String,
    accent: Color,
    isActive: Boolean,
    testTag: String,
    onCardClick: () -> Unit,
    leadingIcon: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .minimumInteractiveComponentSize()
            .clickable(onClick = onCardClick)
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = if (isActive) ext.elevatedSurface else ext.cardSurface,
        border = BorderStroke(
            width = if (isActive) 1.25.dp else 1.dp,
            color = if (isActive) accent.copy(alpha = 0.75f) else ext.cardBorder
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accent.copy(alpha = if (isActive) 0.22f else 0.10f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.9f, 0f),
                            radius = size.width * 0.9f
                        )
                    )
                }
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            leadingIcon()
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Open $title",
                        tint = if (isActive) accent else ext.subtleText,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = metric,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isActive) accent else ext.subtleText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private data class HomeBlackQuickAction(
    val label: String,
    val icon: ImageVector,
    val badge: String? = null,
    val testTag: String,
    val onClick: () -> Unit
)

/**
 * BLACK mode console displayed on Home when the user selects BLACK mode.
 */
@Composable
fun HomeBlackModeConsole(
    activeUploadCount: Int,
    secretChatCount: Int,
    onOpenBlackSection: () -> Unit,
    onOpenSecretContacts: () -> Unit,
    onOpenVideoPlayer: () -> Unit,
    onOpenCalls: () -> Unit,
    onOpenSavedMessages: () -> Unit,
    onOpenUploadManager: () -> Unit,
    onOpenArchitecture: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current
    val accent = ext.cyanAccent

    val actions = listOf(
        HomeBlackQuickAction("Secret Chat", Icons.Filled.Lock, null, "home_black_action_secret", onOpenSecretContacts),
        HomeBlackQuickAction("Video Player", Icons.Filled.Movie, null, "home_black_action_video", onOpenVideoPlayer),
        HomeBlackQuickAction("Calls", Icons.Filled.Call, null, "home_black_action_calls", onOpenCalls),
        HomeBlackQuickAction("Saved", Icons.Filled.Bookmark, null, "home_black_action_saved", onOpenSavedMessages),
        HomeBlackQuickAction(
            "Transfers",
            Icons.Filled.CloudUpload,
            activeUploadCount.takeIf { it > 0 }?.toString(),
            "home_black_action_uploads",
            onOpenUploadManager
        ),
        HomeBlackQuickAction("Security", Icons.Filled.Security, null, "home_black_action_security", onOpenArchitecture)
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag("home_black_mode_console"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = ext.cardSurface,
            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    accent.copy(alpha = if (ext.isDark) 0.14f else 0.08f),
                                    Color.Transparent
                                )
                            )
                        )
                    }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    BlackMonolithMark(size = 36.dp, accent = accent)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.black_hub_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.home_mode_black_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.subtleText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Button(
                    onClick = onOpenBlackSection,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("home_black_open_workspace_btn")
                ) {
                    Text(
                        text = "Open",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        actions.chunked(3).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { action ->
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .minimumInteractiveComponentSize()
                            .clickable(onClick = action.onClick)
                            .testTag(action.testTag),
                        shape = RoundedCornerShape(14.dp),
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, ext.cardBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(ext.elevatedSurface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = action.icon,
                                        contentDescription = action.label,
                                        tint = accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (action.badge != null) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(accent)
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = action.badge,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))
        SectionHeader(
            title = "Secret Chats",
            subtitle = if (secretChatCount > 0) "$secretChatCount encrypted thread${if (secretChatCount == 1) "" else "s"}" else "Start an end-to-end encrypted chat"
        )
    }
}
