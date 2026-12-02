package com.example.core.designsystem

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.ChatSummary
import com.example.core.model.ChatType
import com.example.core.model.SystemMode
import com.example.ui.theme.BlackMonogramSwatches
import com.example.ui.theme.LocalBlackExtendedColors
import kotlin.math.abs

/**
 * Custom geometric BLACK MESSENGER brand mark drawn directly via Canvas.
 * Original hexagonal monolith + cyan signal node — distinct from any existing messenger logo.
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
            // Inner angular 'B' signal chevron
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
        initialValue = if (isActive) 0.35f else 0.7f,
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
 * Original BLACK MESSENGER squircle monogram tile with corner engine indicator.
 */
@Composable
fun BlackMonogramTile(
    name: String,
    mode: SystemMode? = null,
    sizeDp: Int = 50,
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

    val swatch = BlackMonogramSwatches[abs(clean.hashCode()) % BlackMonogramSwatches.size]
    val engineAccent = when (mode) {
        SystemMode.TELEGRAM -> ext.telegramAccent
        SystemMode.BLACK -> ext.cyanAccent
        null -> swatch
    }

    Box(modifier = modifier.size(sizeDp.dp)) {
        Surface(
            modifier = Modifier.matchParentSize(),
            shape = RoundedCornerShape(15.dp),
            color = swatch.copy(alpha = if (ext.isDark) 0.18f else 0.14f),
            border = BorderStroke(1.dp, engineAccent.copy(alpha = 0.50f))
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (ext.isDark) Color.White else swatch,
                    fontWeight = FontWeight.Bold,
                    fontSize = (sizeDp * 0.34f).sp
                )
            }
        }
        if (mode != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(12.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(ext.voidBackground)
                    .padding(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(3.dp))
                        .background(engineAccent)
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
        mode = null,
        sizeDp = sizeDp,
        modifier = modifier
    )
}

@Composable
fun SystemModeBadge(
    mode: SystemMode,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current
    val accent = if (mode == SystemMode.TELEGRAM) ext.telegramAccent else ext.cyanAccent
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.38f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent)
            )
            Text(
                text = if (mode == SystemMode.TELEGRAM) "TDLIB" else "BLACK",
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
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
        shape = RoundedCornerShape(6.dp),
        color = accentColor.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f))
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Original BLACK Signal Card — replaces generic flat messenger rows with
 * architectural graphite blocks, left vertical engine strip, squircle monogram,
 * and monospace telemetry.
 */
@Composable
fun BlackSignalCard(
    chat: ChatSummary,
    showEngineTag: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current
    val engineAccent = if (chat.mode == SystemMode.TELEGRAM) ext.telegramAccent else ext.cyanAccent
    val typeIcon = when (chat.chatType) {
        ChatType.GROUP -> Icons.Filled.Group
        ChatType.CHANNEL -> Icons.Filled.Campaign
        ChatType.PRIVATE -> null
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable { onClick() },
        shape = MaterialTheme.shapes.large,
        color = ext.cardSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (chat.unreadCount > 0) engineAccent.copy(alpha = 0.42f) else ext.cardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left vertical signal bar
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(40.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (chat.unreadCount > 0) engineAccent else engineAccent.copy(alpha = 0.30f))
            )
            Spacer(modifier = Modifier.width(10.dp))

            BlackMonogramTile(
                name = chat.title,
                mode = chat.mode,
                sizeDp = 50
            )
            Spacer(modifier = Modifier.width(12.dp))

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
                            tint = engineAccent,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                    }
                    Text(
                        text = chat.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (showEngineTag) {
                        Spacer(modifier = Modifier.width(6.dp))
                        SystemModeBadge(mode = chat.mode)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = chat.timestampLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (chat.unreadCount > 0) engineAccent else ext.subtleText,
                        maxLines = 1
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = chat.lastMessagePreview,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.subtleText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (chat.isPreviewData) {
                        Spacer(modifier = Modifier.width(6.dp))
                        HonestStatusChip(label = "DEMO", accentColor = ext.warning)
                    }
                    if (chat.unreadCount > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .widthIn(min = 24.dp)
                                .height(22.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(engineAccent)
                                .padding(horizontal = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = chat.unreadCount.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (ext.isDark) Color(0xFF05070A) else Color.White,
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

/**
 * Original BLACK Masthead Bar — replaces standard solid TopAppBars with a clean,
 * edge-inset Graphite header featuring the custom BLACK Monolith glyph or Back sigil.
 */
@Composable
fun BlackMastheadBar(
    title: String,
    subtitle: String? = null,
    showBack: Boolean = false,
    onBack: (() -> Unit)? = null,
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
        color = ext.voidBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                            tint = ext.cyanAccent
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
                            tint = ext.cyanAccent
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                } else {
                    BlackMonolithMark(size = 34.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                }

                if (isSearchActive && onSearchQueryChange != null) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = ext.elevatedSurface,
                        border = BorderStroke(1.dp, ext.cyanAccent.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChange,
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 15.sp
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
                                            fontSize = 15.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    innerTextField()
                                }
                            )
                            if (searchQuery.isNotEmpty()) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear search",
                                    tint = ext.subtleText,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable { onSearchQueryChange("") }
                                )
                            }
                        }
                    }
                } else {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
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
        }
    }
}

enum class BannerTone { INFO, WARNING, SECURITY }

@Composable
fun IntegrationBanner(
    title: String,
    body: String,
    tone: BannerTone = BannerTone.INFO,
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
        color = accent.copy(alpha = if (ext.isDark) 0.09f else 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.34f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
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
