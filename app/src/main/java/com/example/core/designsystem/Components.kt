package com.example.core.designsystem

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.core.model.ChatSummary
import com.example.core.model.ChatType
import com.example.ui.theme.LocalBlackExtendedColors
import com.example.ui.theme.TelegramAvatarGradientPairs
import java.io.File
import kotlin.math.abs

/**
 * Custom geometric BLACK MESSENGER brand mark drawn directly via Canvas.
 */
@Composable
fun BlackMonolithMark(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    accent: Color = LocalBlackExtendedColors.current.cyanAccent
) {
    val surface = LocalBlackExtendedColors.current.elevatedSurface
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = this.size.width
            val h = this.size.height
            val hexPath = Path().apply {
                moveTo(w * 0.5f, h * 0.06f)
                lineTo(w * 0.90f, h * 0.28f)
                lineTo(w * 0.90f, h * 0.72f)
                lineTo(w * 0.5f, h * 0.94f)
                lineTo(w * 0.10f, h * 0.72f)
                lineTo(w * 0.10f, h * 0.28f)
                close()
            }
            drawPath(path = hexPath, color = surface)
            drawPath(
                path = hexPath,
                color = accent,
                style = Stroke(width = w * 0.06f, join = StrokeJoin.Round)
            )
            val sigilPath = Path().apply {
                moveTo(w * 0.36f, h * 0.28f)
                lineTo(w * 0.36f, h * 0.72f)
                moveTo(w * 0.36f, h * 0.28f)
                lineTo(w * 0.60f, h * 0.38f)
                lineTo(w * 0.42f, h * 0.50f)
                lineTo(w * 0.64f, h * 0.62f)
                lineTo(w * 0.36f, h * 0.72f)
            }
            drawPath(
                path = sigilPath,
                color = accent,
                style = Stroke(width = w * 0.07f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawCircle(
                color = accent,
                radius = w * 0.065f,
                center = Offset(w * 0.72f, h * 0.26f)
            )
        }
    }
}

@Composable
fun SignalPulseDot(
    color: Color,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "signal_pulse")
    val alpha by transition.animateFloat(
        initialValue = if (isActive) 0.4f else 0.7f,
        targetValue = if (isActive) 1.0f else 0.7f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    Box(
        modifier = modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = alpha))
    )
}

/**
 * Classic Telegram circular gradient avatar with optional local photo override.
 */
@Composable
fun BlackMonogramTile(
    name: String,
    accentOverride: Color? = null,
    sizeDp: Int = 52,
    photoPath: String? = null,
    isSecret: Boolean = false,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current
    val clean = name.replace("[DEMO]", "").trim()
    val initials = clean
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifBlank { "BM" }

    val pair = TelegramAvatarGradientPairs[abs(clean.hashCode()) % TelegramAvatarGradientPairs.size]
    val brush = if (isSecret) {
        Brush.verticalGradient(listOf(ext.success.copy(alpha = 0.85f), ext.success))
    } else if (accentOverride != null && accentOverride != ext.cyanAccent) {
        Brush.verticalGradient(listOf(accentOverride.copy(alpha = 0.85f), accentOverride))
    } else {
        Brush.verticalGradient(listOf(pair.first, pair.second))
    }

    val localPhoto = remember(photoPath) {
        photoPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
    }
    var imageLoadFailed by remember(localPhoto?.absolutePath, localPhoto?.lastModified()) {
        mutableStateOf(false)
    }

    Box(modifier = modifier.size(sizeDp.dp)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(CircleShape)
                .background(brush),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (sizeDp * 0.36f).sp
            )
            if (localPhoto != null && !imageLoadFailed) {
                AsyncImage(
                    model = localPhoto,
                    contentDescription = clean,
                    contentScale = ContentScale.Crop,
                    onError = { imageLoadFailed = true },
                    modifier = Modifier.matchParentSize()
                )
            }
        }
        if (isSecret) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(ext.voidBackground)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(ext.success),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "Secret Chat",
                    tint = Color.White,
                    modifier = Modifier.size(10.dp)
                )
            }
        }
    }
}

@Composable
fun InitialsAvatar(
    name: String,
    accent: Color,
    sizeDp: Int = 48,
    modifier: Modifier = Modifier
) {
    BlackMonogramTile(
        name = name,
        accentOverride = accent,
        sizeDp = sizeDp,
        modifier = modifier
    )
}

@Composable
fun ChatTypeBadge(
    chatType: ChatType,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current
    val accent = when (chatType) {
        ChatType.SECRET -> ext.success
        ChatType.BOT -> ext.telegramAccent
        ChatType.CHANNEL -> ext.warning
        ChatType.GROUP -> ext.cyanAccent
        ChatType.PRIVATE -> ext.cyanAccent
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = accent.copy(alpha = 0.14f)
    ) {
        Text(
            text = chatType.label,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun HonestStatusChip(
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = accentColor.copy(alpha = 0.12f)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Classic Telegram Android flat chat list row with circular avatar, two-line layout,
 * right-aligned timestamp, unread badge, pin/mute indicators, and inset divider.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BlackSignalCard(
    chat: ChatSummary,
    showTypeTag: Boolean = true,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onActionsClick: (() -> Unit)? = null,
    actionsTestTag: String? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current
    val accent = if (chat.isSecret) ext.success else ext.cyanAccent
    val typeIcon = when (chat.chatType) {
        ChatType.GROUP -> Icons.Filled.Group
        ChatType.CHANNEL -> Icons.Filled.Campaign
        ChatType.BOT -> Icons.Filled.SmartToy
        ChatType.SECRET -> Icons.Filled.Lock
        ChatType.PRIVATE -> null
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ext.voidBackground)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 14.dp,
                    end = if (onActionsClick != null) 4.dp else 14.dp,
                    top = 10.dp,
                    bottom = 10.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BlackMonogramTile(
                name = chat.title,
                sizeDp = 54,
                photoPath = chat.photoPath,
                isSecret = chat.isSecret
            )
            Spacer(modifier = Modifier.width(13.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (typeIcon != null) {
                        Icon(
                            imageVector = typeIcon,
                            contentDescription = chat.chatType.label,
                            tint = if (chat.isSecret) ext.success else ext.subtleText,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                    }
                    Text(
                        text = chat.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (chat.isMuted) {
                        Spacer(modifier = Modifier.width(5.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = "Muted chat",
                            tint = ext.subtleText.copy(alpha = 0.7f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (chat.messageAutoDeleteTimeSec > 0) {
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = "Auto-delete active",
                            tint = accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    if (chat.unreadCount == 0 && !chat.isSecret && chat.lastMessagePreview.startsWith("You:")) {
                        Icon(
                            imageVector = Icons.Filled.DoneAll,
                            contentDescription = "Sent",
                            tint = accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = chat.timestampLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (chat.unreadCount > 0 && !chat.isMuted) accent else ext.subtleText,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val typingText = chat.typingStatusLabel
                    val draft = chat.draftText?.takeIf { it.isNotBlank() }
                    when {
                        !typingText.isNullOrBlank() -> {
                            Text(
                                text = typingText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = accent,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        draft != null -> {
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(SpanStyle(color = ext.danger, fontWeight = FontWeight.SemiBold)) {
                                        append("Draft: ")
                                    }
                                    append(draft)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.subtleText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        else -> {
                            Text(
                                text = chat.lastMessagePreview,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.subtleText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    if (chat.unreadCount > 0) {
                        Box(
                            modifier = Modifier
                                .widthIn(min = 24.dp)
                                .height(22.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (chat.isMuted) ext.subtleText.copy(alpha = 0.45f) else accent)
                                .padding(horizontal = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = chat.unreadCount.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (ext.isDark && !chat.isMuted) Color(0xFF061018) else Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    } else if (chat.isPinned) {
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = "Pinned chat",
                            tint = ext.subtleText.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            if (onActionsClick != null) {
                IconButton(
                    onClick = onActionsClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .then(if (actionsTestTag != null) Modifier.testTag(actionsTestTag) else Modifier)
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "Chat actions for ${chat.title}",
                        tint = ext.subtleText.copy(alpha = 0.65f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(start = 81.dp),
            thickness = 0.6.dp,
            color = ext.divider
        )
    }
}

/**
 * Clean Telegram-style Top App Bar supporting optional navigation drawer hamburger icon,
 * back navigation, subtle syncing subtitle, and inline search bar.
 */
@Composable
fun BlackMastheadBar(
    title: String,
    subtitle: String? = null,
    showBack: Boolean = false,
    onBack: (() -> Unit)? = null,
    showMenu: Boolean = false,
    onMenuClick: (() -> Unit)? = null,
    backTestTag: String = "masthead_back_btn",
    isSearchActive: Boolean = false,
    searchQuery: String = "",
    searchPlaceholder: String = "Search...",
    searchTestTag: String = "masthead_search_input",
    onSearchQueryChange: ((String) -> Unit)? = null,
    onCloseSearch: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {}
) {
    val ext = LocalBlackExtendedColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = ext.topBarSurface
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isSearchActive && onCloseSearch != null) {
                    IconButton(
                        onClick = onCloseSearch,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("close_search_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Close search",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else if (showBack && onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag(backTestTag)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else if (showMenu && onMenuClick != null) {
                    IconButton(
                        onClick = onMenuClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("masthead_drawer_menu_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Menu,
                            contentDescription = "Open navigation menu",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(8.dp))
                    BlackMonolithMark(size = 30.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                }

                if (isSearchActive && onSearchQueryChange != null) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChange,
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 16.sp
                                ),
                                cursorBrush = SolidColor(ext.cyanAccent),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag(searchTestTag),
                                decorationBox = { innerTextField ->
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = searchPlaceholder,
                                            color = ext.subtleText,
                                            fontSize = 16.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    innerTextField()
                                }
                            )
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Clear search",
                                        tint = ext.subtleText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 6.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.cyanAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        actions()
                    }
                }
            }
            HorizontalDivider(thickness = 0.6.dp, color = ext.divider)
        }
    }
}

enum class BannerTone { INFO, WARNING, SECURITY }

@Composable
fun IntegrationBanner(
    title: String,
    body: String,
    tone: BannerTone = BannerTone.INFO,
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current
    val (accent, icon) = when (tone) {
        BannerTone.INFO -> ext.cyanAccent to Icons.Outlined.Info
        BannerTone.WARNING -> ext.warning to Icons.Outlined.WarningAmber
        BannerTone.SECURITY -> ext.success to Icons.Outlined.VerifiedUser
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = accent.copy(alpha = if (ext.isDark) 0.10f else 0.08f),
        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.30f))
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = if (onDismiss != null) 4.dp else 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.padding(top = 2.dp).size(18.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.subtleText
                )
            }
            if (onDismiss != null) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Dismiss",
                        tint = ext.subtleText,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    val ext = LocalBlackExtendedColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = ext.cyanAccent,
                fontWeight = FontWeight.Bold
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.subtleText
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

/**
 * Primary OTP code verification CTA with a smooth, GPU-composited halo and gentle scale pulse.
 */
@Composable
fun OtpVerifyPulseButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean,
    isSubmitting: Boolean,
    isCodeReady: Boolean,
    accent: Color,
    onAccent: Color,
    modifier: Modifier = Modifier,
    buttonHeight: Dp = 52.dp,
    cornerRadius: Dp = 14.dp,
    buttonTestTag: String? = null
) {
    val transition = rememberInfiniteTransition(label = "otp_verify_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isCodeReady) 1250 else 1850,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "otp_verify_pulse_progress"
    )

    val shouldPulse = enabled && !isSubmitting
    val pulseScale = if (!shouldPulse) {
        1f
    } else if (isCodeReady) {
        1f + 0.020f * pulse
    } else {
        1f + 0.008f * pulse
    }
    val glowAlpha = if (!shouldPulse) {
        0f
    } else if (isCodeReady) {
        0.18f + 0.28f * pulse
    } else {
        0.06f + 0.12f * pulse
    }
    val glowSpreadFactor = if (isCodeReady) 5.dp else 3.dp

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pulseScale
                scaleY = pulseScale
            }
            .drawBehind {
                if (glowAlpha > 0f) {
                    val spreadPx = glowSpreadFactor.toPx() * (0.45f + 0.55f * pulse)
                    val radiusPx = cornerRadius.toPx() + spreadPx * 0.5f
                    drawRoundRect(
                        color = accent.copy(alpha = glowAlpha),
                        topLeft = Offset(-spreadPx * 0.5f, -spreadPx * 0.5f),
                        size = androidx.compose.ui.geometry.Size(
                            width = size.width + spreadPx,
                            height = size.height + spreadPx
                        ),
                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                        style = Stroke(width = (1.6.dp + 1.4.dp * pulse).toPx())
                    )
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val buttonModifier = Modifier
            .fillMaxWidth()
            .height(buttonHeight)
            .minimumInteractiveComponentSize()
            .let { if (buttonTestTag != null) it.testTag(buttonTestTag) else it }

        Button(
            onClick = onClick,
            enabled = enabled,
            shape = RoundedCornerShape(cornerRadius),
            colors = ButtonDefaults.buttonColors(
                containerColor = accent,
                contentColor = onAccent
            ),
            modifier = buttonModifier
        ) {
            if (isSubmitting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = onAccent
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * OTP resend action button featuring a pulsing countdown timer indicator while cooling down
 * and a gentle ready pulse once the user can request a new code.
 */
@Composable
fun OtpCountdownResendButton(
    countdownSec: Int,
    isSubmitting: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    buttonTestTag: String? = null
) {
    val ext = LocalBlackExtendedColors.current
    val isCountingDown = countdownSec > 0
    val isReady = !isCountingDown && !isSubmitting

    val transition = rememberInfiniteTransition(label = "otp_countdown_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isCountingDown) 1000 else 1500,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "otp_countdown_pulse_progress"
    )

    val scale = when {
        isCountingDown -> 1f + 0.012f * pulse
        isReady -> 1f + 0.015f * pulse
        else -> 1f
    }
    val borderColor = when {
        isCountingDown -> accent.copy(alpha = 0.24f + 0.30f * pulse)
        isReady -> accent.copy(alpha = 0.45f + 0.40f * pulse)
        else -> ext.cardBorder
    }
    val contentAlpha = if (isCountingDown) 0.72f + 0.28f * pulse else 1f
    val contentTint = if (isCountingDown) accent.copy(alpha = contentAlpha) else accent

    val buttonModifier = modifier
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .minimumInteractiveComponentSize()
        .let { if (buttonTestTag != null) it.testTag(buttonTestTag) else it }

    OutlinedButton(
        onClick = onClick,
        enabled = isReady,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (isReady || isCountingDown) 1.2.dp else 1.dp,
            color = borderColor
        ),
        modifier = buttonModifier
    ) {
        if (isCountingDown) {
            Icon(
                imageVector = Icons.Filled.Timer,
                contentDescription = null,
                tint = contentTint,
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer {
                        val iconScale = 0.90f + 0.16f * pulse
                        scaleX = iconScale
                        scaleY = iconScale
                    }
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Resend (${countdownSec}s)",
                color = ext.subtleText.copy(alpha = contentAlpha),
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            Text(
                text = "Resend Code",
                color = accent,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Compact pulsing countdown pill shown when TDLib enforces a wait timer without a resend button.
 */
@Composable
fun OtpCountdownBadge(
    countdownSec: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    if (countdownSec <= 0) return
    val ext = LocalBlackExtendedColors.current
    val transition = rememberInfiniteTransition(label = "otp_countdown_badge_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "otp_badge_progress"
    )
    Surface(
        modifier = modifier.graphicsLayer {
            val s = 1f + 0.018f * pulse
            scaleX = s
            scaleY = s
        },
        shape = CircleShape,
        color = accent.copy(alpha = 0.08f + 0.08f * pulse),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f + 0.35f * pulse))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Timer,
                contentDescription = null,
                tint = accent.copy(alpha = 0.7f + 0.3f * pulse),
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "Code active • ${countdownSec}s",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = ext.subtleText.copy(alpha = 0.78f + 0.22f * pulse),
                fontWeight = FontWeight.Medium
            )
        }
    }
}

