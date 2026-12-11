package com.example.ui.chatdetail

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardHide
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScheduleSend
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import com.example.core.model.BotChatInfoUi
import com.example.core.model.BotReplyButtonUi
import com.example.core.model.BotReplyKeyboardUi
import com.example.core.model.GhostCapturedEvent
import com.example.core.model.GhostEventKind
import com.example.core.model.InlineButtonKind
import com.example.core.model.MessageInlineButtonUi
import com.example.core.model.MessagePollUi
import com.example.core.model.MessageTextEntityUi
import com.example.core.model.TextEntityKind
import com.example.tdlib.TelegramWebAppLaunch
import com.example.ui.theme.LocalBlackExtendedColors

private val FALLBACK_URL_REGEX = Regex("""(?:https?://|t\.me/|telegram\.me/|tg://)[^\s<>()]+""", RegexOption.IGNORE_CASE)
private val FALLBACK_MENTION_REGEX = Regex("""(?<=^|\s)@[A-Za-z][A-Za-z0-9_]{2,31}""")
private val FALLBACK_COMMAND_REGEX = Regex("""(?<=^|\s)/[A-Za-z][A-Za-z0-9_]{0,31}(?:@[A-Za-z0-9_]{3,32})?""")

private val TRANSLATION_LANGUAGES = listOf(
    "bn" to "বাংলা (BN)",
    "en" to "English",
    "hi" to "हिन्दी (HI)",
    "ar" to "العربية (AR)",
    "es" to "Español",
    "fr" to "Français"
)

@Composable
internal fun RichTelegramMessageText(
    text: String,
    entities: List<MessageTextEntityUi>,
    textColor: Color,
    linkColor: Color,
    style: TextStyle = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
    onLinkClick: (String) -> Unit
) {
    var revealSpoilers by remember(text) { mutableStateOf(false) }
    val hasSpoiler = remember(entities) { entities.any { it.kind == TextEntityKind.SPOILER } }

    val annotated = remember(text, entities, linkColor, textColor, revealSpoilers) {
        buildRichAnnotatedString(
            text = text,
            entities = entities,
            linkColor = linkColor,
            textColor = textColor,
            revealSpoilers = revealSpoilers,
            onLinkClick = onLinkClick
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = annotated,
            style = style.copy(color = textColor)
        )
        if (hasSpoiler && !revealSpoilers) {
            Text(
                text = "Tap to reveal spoiler",
                style = MaterialTheme.typography.labelSmall,
                color = linkColor,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { revealSpoilers = true }
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
    }
}

private fun buildRichAnnotatedString(
    text: String,
    entities: List<MessageTextEntityUi>,
    linkColor: Color,
    textColor: Color,
    revealSpoilers: Boolean,
    onLinkClick: (String) -> Unit
): AnnotatedString = buildAnnotatedString {
    append(text)
    val linkStyle = TextLinkStyles(
        style = SpanStyle(
            color = linkColor,
            textDecoration = TextDecoration.Underline,
            fontWeight = FontWeight.Medium
        )
    )
    val coveredClickableRanges = mutableListOf<IntRange>()

    fun addClickableRange(start: Int, end: Int, target: String, tag: String) {
        if (start < 0 || end <= start || end > text.length) return
        coveredClickableRanges += (start until end)
        addLink(
            LinkAnnotation.Clickable(
                tag = tag,
                styles = linkStyle,
                linkInteractionListener = { onLinkClick(target) }
            ),
            start,
            end
        )
    }

    entities.forEachIndexed { idx, entity ->
        val start = entity.offset.coerceIn(0, text.length)
        val end = (entity.offset + entity.length).coerceIn(start, text.length)
        if (end <= start) return@forEachIndexed
        val slice = text.substring(start, end)
        when (entity.kind) {
            TextEntityKind.BOLD -> addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, end)
            TextEntityKind.ITALIC -> addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, end)
            TextEntityKind.UNDERLINE -> addStyle(SpanStyle(textDecoration = TextDecoration.Underline), start, end)
            TextEntityKind.STRIKETHROUGH -> addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), start, end)
            TextEntityKind.CODE, TextEntityKind.PRE -> addStyle(
                SpanStyle(
                    fontFamily = FontFamily.Monospace,
                    background = linkColor.copy(alpha = 0.12f)
                ),
                start,
                end
            )
            TextEntityKind.SPOILER -> if (!revealSpoilers) {
                addStyle(
                    SpanStyle(
                        background = textColor.copy(alpha = 0.35f),
                        color = Color.Transparent
                    ),
                    start,
                    end
                )
            }
            TextEntityKind.BLOCKQUOTE -> addStyle(
                SpanStyle(
                    fontStyle = FontStyle.Italic,
                    color = textColor.copy(alpha = 0.82f)
                ),
                start,
                end
            )
            TextEntityKind.URL -> addClickableRange(start, end, slice, "tg_url_$idx")
            TextEntityKind.TEXT_URL -> addClickableRange(start, end, entity.url ?: slice, "tg_text_url_$idx")
            TextEntityKind.MENTION -> addClickableRange(start, end, slice, "tg_mention_$idx")
            TextEntityKind.BOT_COMMAND -> addClickableRange(start, end, slice, "tg_cmd_$idx")
            TextEntityKind.HASHTAG, TextEntityKind.CASHTAG -> addStyle(
                SpanStyle(color = linkColor, fontWeight = FontWeight.Medium),
                start,
                end
            )
            TextEntityKind.EMAIL -> addClickableRange(start, end, "mailto:$slice", "tg_email_$idx")
            TextEntityKind.PHONE_NUMBER -> addClickableRange(start, end, "tel:$slice", "tg_phone_$idx")
        }
    }

    fun overlapsCovered(start: Int, end: Int): Boolean =
        coveredClickableRanges.any { start < it.last + 1 && end > it.first }

    FALLBACK_URL_REGEX.findAll(text).forEachIndexed { idx, match ->
        val raw = match.value.trimEnd('.', ',', '!', '?', ')', ']')
        val start = match.range.first
        val end = start + raw.length
        if (!overlapsCovered(start, end)) {
            addClickableRange(start, end, raw, "regex_url_$idx")
        }
    }
    FALLBACK_MENTION_REGEX.findAll(text).forEachIndexed { idx, match ->
        val start = match.range.first
        val end = match.range.last + 1
        if (!overlapsCovered(start, end)) {
            addClickableRange(start, end, match.value, "regex_mention_$idx")
        }
    }
    FALLBACK_COMMAND_REGEX.findAll(text).forEachIndexed { idx, match ->
        val start = match.range.first
        val end = match.range.last + 1
        if (!overlapsCovered(start, end)) {
            addClickableRange(start, end, match.value, "regex_cmd_$idx")
        }
    }
}

@Composable
internal fun InlineKeyboardGrid(
    rows: List<List<MessageInlineButtonUi>>,
    accent: Color,
    isOutgoing: Boolean,
    onButtonClick: (MessageInlineButtonUi) -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    Column(
        modifier = Modifier
            .widthIn(min = 180.dp, max = 320.dp)
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        rows.forEachIndexed { rowIdx, row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                row.forEachIndexed { colIdx, button ->
                    val trailingIcon = when (button.kind) {
                        InlineButtonKind.URL, InlineButtonKind.LOGIN_URL -> Icons.Filled.OpenInNew
                        InlineButtonKind.WEB_APP -> Icons.Filled.Apps
                        InlineButtonKind.COPY_TEXT -> Icons.Filled.ContentCopy
                        InlineButtonKind.SWITCH_INLINE -> Icons.AutoMirrored.Filled.Reply
                        else -> null
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onButtonClick(button) }
                            .testTag("inline_btn_${rowIdx}_$colIdx"),
                        shape = RoundedCornerShape(10.dp),
                        color = if (isOutgoing) ext.outgoingBubble.copy(alpha = 0.85f) else ext.elevatedSurface,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = button.text,
                                style = MaterialTheme.typography.labelLarge,
                                color = accent,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (trailingIcon != null) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = trailingIcon,
                                    contentDescription = button.kind.name,
                                    tint = accent,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PollCard(
    poll: MessagePollUi,
    accent: Color,
    onVoteOption: (Int) -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Text(
            text = poll.question,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = buildString {
                append(if (poll.isQuiz) "Quiz" else if (poll.isAnonymous) "Anonymous Poll" else "Public Poll")
                if (poll.allowsMultipleAnswers) append(" · Multiple Answers")
                if (poll.isClosed) append(" · Closed")
            },
            style = MaterialTheme.typography.labelSmall,
            color = ext.subtleText
        )

        poll.options.forEachIndexed { idx, opt ->
            val fraction = (opt.votePercentage.coerceIn(0, 100) / 100f)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = !poll.isClosed) { onVoteOption(idx) }
                    .testTag("poll_option_${poll.id}_$idx"),
                shape = RoundedCornerShape(10.dp),
                color = ext.voidBackground.copy(alpha = if (ext.isDark) 0.45f else 0.7f),
                border = BorderStroke(
                    1.dp,
                    if (opt.isChosen) accent else ext.cardBorder
                )
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (fraction > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .matchParentSize()
                                .background(accent.copy(alpha = if (opt.isChosen) 0.24f else 0.12f))
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (opt.isChosen) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Selected option",
                                tint = accent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = opt.text,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (opt.isChosen) FontWeight.Bold else FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        if (poll.totalVoterCount > 0) {
                            Text(
                                text = "${opt.votePercentage}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (opt.isChosen) accent else ext.subtleText,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        Text(
            text = if (poll.totalVoterCount == 1) "1 vote" else "${poll.totalVoterCount} votes",
            style = MaterialTheme.typography.labelSmall,
            color = ext.subtleText
        )
    }
}

@Composable
internal fun BotReplyKeyboardBar(
    keyboard: BotReplyKeyboardUi,
    accent: Color,
    onButtonClick: (BotReplyButtonUi) -> Unit,
    onHide: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ext.elevatedSurface)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.SmartToy, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                Text(
                    text = keyboard.placeholder?.takeIf { it.isNotBlank() } ?: "Bot Keyboard",
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.subtleText
                )
            }
            IconButton(
                onClick = onHide,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("hide_bot_keyboard_btn")
            ) {
                Icon(Icons.Filled.KeyboardHide, contentDescription = "Hide bot keyboard", tint = ext.subtleText)
            }
        }

        keyboard.rows.forEachIndexed { rIdx, row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                row.forEachIndexed { cIdx, button ->
                    val icon = when {
                        !button.webAppUrl.isNullOrBlank() -> Icons.Filled.Apps
                        button.requestPhone -> Icons.Filled.Phone
                        button.requestLocation -> Icons.Filled.LocationOn
                        else -> null
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onButtonClick(button) }
                            .testTag("reply_kb_btn_${rIdx}_$cIdx"),
                        shape = RoundedCornerShape(10.dp),
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, ext.cardBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (icon != null) {
                                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                            }
                            Text(
                                text = button.text,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BotCommandsSheet(
    title: String,
    botInfo: BotChatInfoUi?,
    accent: Color,
    onSelectCommand: (String) -> Unit,
    onStartBot: () -> Unit,
    onLaunchMenuWebApp: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val onAccent = if (ext.isDark) Color(0xFF061018) else Color.White

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ext.elevatedSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.SmartToy, contentDescription = null, tint = accent)
                    Text(
                        text = "$title · Bot Controls",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!botInfo?.shortDescription.isNullOrBlank() || !botInfo?.description.isNullOrBlank()) {
                Text(
                    text = botInfo?.shortDescription?.ifBlank { botInfo.description }.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.subtleText,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        onDismiss()
                        onStartBot()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bot_sheet_start_btn")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Start / Restart", fontWeight = FontWeight.Bold)
                }

                if (!botInfo?.menuButtonUrl.isNullOrBlank() || botInfo?.hasMainWebApp == true) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onLaunchMenuWebApp()
                        },
                        border = BorderStroke(1.dp, accent),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bot_sheet_webapp_btn")
                    ) {
                        Icon(Icons.Filled.Apps, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = botInfo?.menuButtonText?.ifBlank { "Mini App" } ?: "Mini App",
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(color = ext.divider)

            val commands = botInfo?.commands.orEmpty()
            if (commands.isEmpty()) {
                Text(
                    text = "Tap Start above to initialize this bot or type any /command directly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.subtleText
                )
            } else {
                Text("Bot Commands", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(commands, key = { it.command }) { cmd ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onDismiss()
                                    onSelectCommand(cmd.command)
                                }
                                .testTag("bot_cmd_${cmd.command}"),
                            shape = RoundedCornerShape(12.dp),
                            color = ext.cardSurface,
                            border = BorderStroke(1.dp, ext.cardBorder)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                Text(
                                    text = "/${cmd.command.removePrefix("/")}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = accent,
                                    fontWeight = FontWeight.Bold
                                )
                                if (cmd.description.isNotBlank()) {
                                    Text(
                                        text = cmd.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.subtleText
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

private data class MiniAppMainButtonState(
    val isVisible: Boolean = false,
    val isActive: Boolean = true,
    val isProgressVisible: Boolean = false,
    val text: String = "CONTINUE",
    val colorHex: String? = null,
    val textColorHex: String? = null
)

private data class MiniAppPopupButton(
    val id: String,
    val type: String,
    val text: String
)

private data class MiniAppPopupState(
    val title: String,
    val message: String,
    val buttons: List<MiniAppPopupButton>
)

private class TelegramMiniAppJsBridge(
    private val onEvent: (eventType: String, eventData: String) -> Unit
) {
    @JavascriptInterface
    fun postEvent(eventType: String?, eventData: String?) {
        val type = eventType?.trim().orEmpty()
        if (type.isNotEmpty()) {
            onEvent(type, eventData ?: "{}")
        }
    }
}

private fun Color.toCssHex(): String {
    val rgb = toArgb() and 0x00FFFFFF
    return String.format(Locale.US, "#%06X", rgb)
}

private fun String?.parseCssColorOrNull(): Color? {
    val raw = this?.trim()?.takeIf { it.startsWith("#") } ?: return null
    return runCatching { Color(android.graphics.Color.parseColor(raw)) }.getOrNull()
}

private fun buildMiniAppThemeParamsJson(
    bgColor: Color,
    secondaryBgColor: Color,
    headerBgColor: Color,
    textColor: Color,
    hintColor: Color,
    accentColor: Color,
    buttonTextColor: Color,
    dangerColor: Color
): JSONObject {
    return JSONObject().apply {
        put("bg_color", bgColor.toCssHex())
        put("secondary_bg_color", secondaryBgColor.toCssHex())
        put("header_bg_color", headerBgColor.toCssHex())
        put("section_bg_color", secondaryBgColor.toCssHex())
        put("text_color", textColor.toCssHex())
        put("hint_color", hintColor.toCssHex())
        put("subtitle_text_color", hintColor.toCssHex())
        put("link_color", accentColor.toCssHex())
        put("accent_text_color", accentColor.toCssHex())
        put("section_header_text_color", accentColor.toCssHex())
        put("button_color", accentColor.toCssHex())
        put("button_text_color", buttonTextColor.toCssHex())
        put("destructive_text_color", dangerColor.toCssHex())
    }
}

private fun emitMiniAppEvent(webView: WebView?, eventType: String, payloadJson: String = "{}") {
    val wv = webView ?: return
    val quotedType = JSONObject.quote(eventType)
    val safePayload = payloadJson.ifBlank { "{}" }
    val script = """
        (function() {
          try {
            var payload = $safePayload;
            if (window.Telegram && window.Telegram.WebView && typeof window.Telegram.WebView.receiveEvent === 'function') {
              window.Telegram.WebView.receiveEvent($quotedType, payload);
            } else {
              window.__tgQueuedEvents = window.__tgQueuedEvents || [];
              window.__tgQueuedEvents.push([$quotedType, payload]);
            }
          } catch (e) {}
        })();
    """.trimIndent()
    wv.post { wv.evaluateJavascript(script, null) }
}

private fun injectMiniAppBootstrapScript(webView: WebView?, themeParamsJson: String, viewportHeightPx: Int, isExpanded: Boolean) {
    val wv = webView ?: return
    val safeHeight = viewportHeightPx.coerceAtLeast(360)
    val script = """
        (function() {
          try {
            window.Telegram = window.Telegram || {};
            if (!window.Telegram.WebView) {
              window.Telegram.WebView = {
                initParams: {
                  tgWebAppThemeParams: $themeParamsJson,
                  tgWebAppPlatform: 'android',
                  tgWebAppVersion: '8.0'
                },
                receiveEvent: function(eventType, eventData) {
                  window.dispatchEvent(new CustomEvent('telegram_webapp_event', { detail: { type: eventType, data: eventData } }));
                },
                postEvent: function(eventType, callback, eventData) {
                  if (window.TelegramWebviewProxy && typeof window.TelegramWebviewProxy.postEvent === 'function') {
                    window.TelegramWebviewProxy.postEvent(eventType, JSON.stringify(eventData || {}));
                  }
                  if (typeof callback === 'function') { callback(); }
                }
              };
            }
            if (Array.isArray(window.__tgQueuedEvents) && typeof window.Telegram.WebView.receiveEvent === 'function') {
              var queued = window.__tgQueuedEvents.splice(0, window.__tgQueuedEvents.length);
              for (var i = 0; i < queued.length; i++) {
                window.Telegram.WebView.receiveEvent(queued[i][0], queued[i][1]);
              }
            }
            window.Telegram.WebView.receiveEvent('theme_changed', { theme_params: $themeParamsJson });
            window.Telegram.WebView.receiveEvent('viewport_changed', {
              height: $safeHeight,
              is_expanded: $isExpanded,
              is_state_stable: true
            });
          } catch (e) {}
        })();
    """.trimIndent()
    wv.evaluateJavascript(script, null)
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun TelegramWebAppDialog(
    launch: TelegramWebAppLaunch,
    onClose: () -> Unit,
    onOpenExternal: (String) -> Unit,
    onOpenTelegramLink: (String) -> Unit = {},
    onSendWebAppData: ((String) -> Unit)? = null
) {
    val ext = LocalBlackExtendedColors.current
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val surfaceOn = MaterialTheme.colorScheme.onSurface
    val onAccent = if (ext.isDark) Color(0xFF05070A) else Color.White

    var currentUrl by remember(launch.url) { mutableStateOf(launch.url) }
    var progress by remember { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    var isMiniAppReady by remember(launch.url) { mutableStateOf(false) }
    var isExpanded by remember(launch.url) { mutableStateOf(true) }
    var showBackButton by remember(launch.url) { mutableStateOf(false) }
    var showSettingsButton by remember(launch.url) { mutableStateOf(false) }
    var needCloseConfirmation by remember(launch.url) { mutableStateOf(false) }
    var showCloseConfirmDialog by remember { mutableStateOf(false) }
    var customHeaderColor by remember(launch.url) { mutableStateOf<Color?>(null) }
    var customBgColor by remember(launch.url) { mutableStateOf<Color?>(null) }
    var mainButton by remember(launch.url) { mutableStateOf(MiniAppMainButtonState()) }
    var popupState by remember { mutableStateOf<MiniAppPopupState?>(null) }

    val themeParamsJson = remember(ext, surfaceOn, onAccent) {
        buildMiniAppThemeParamsJson(
            bgColor = ext.voidBackground,
            secondaryBgColor = ext.cardSurface,
            headerBgColor = ext.topBarSurface,
            textColor = surfaceOn,
            hintColor = ext.subtleText,
            accentColor = ext.cyanAccent,
            buttonTextColor = onAccent,
            dangerColor = ext.danger
        ).toString()
    }

    val latestOnClose by rememberUpdatedState(onClose)
    val latestOnOpenExternal by rememberUpdatedState(onOpenExternal)
    val latestOnOpenTelegramLink by rememberUpdatedState(onOpenTelegramLink)
    val latestOnSendWebAppData by rememberUpdatedState(onSendWebAppData)
    val latestThemeJson by rememberUpdatedState(themeParamsJson)

    fun requestCloseMiniApp() {
        if (needCloseConfirmation) {
            showCloseConfirmDialog = true
        } else {
            latestOnClose()
        }
    }

    fun handleMiniAppEvent(eventType: String, eventData: String) {
        val obj = runCatching { JSONObject(eventData.ifBlank { "{}" }) }.getOrNull() ?: JSONObject()
        when (eventType) {
            "web_app_ready" -> {
                isMiniAppReady = true
            }
            "web_app_close" -> {
                latestOnClose()
            }
            "web_app_expand" -> {
                isExpanded = true
                val h = webViewRef?.height?.takeIf { it > 0 } ?: 640
                emitMiniAppEvent(
                    webViewRef,
                    "viewport_changed",
                    JSONObject()
                        .put("height", h)
                        .put("is_expanded", true)
                        .put("is_state_stable", true)
                        .toString()
                )
            }
            "web_app_request_theme" -> {
                emitMiniAppEvent(
                    webViewRef,
                    "theme_changed",
                    JSONObject().put("theme_params", JSONObject(latestThemeJson)).toString()
                )
            }
            "web_app_request_viewport" -> {
                val h = webViewRef?.height?.takeIf { it > 0 } ?: 640
                emitMiniAppEvent(
                    webViewRef,
                    "viewport_changed",
                    JSONObject()
                        .put("height", h)
                        .put("is_expanded", isExpanded)
                        .put("is_state_stable", true)
                        .toString()
                )
            }
            "web_app_request_safe_area" -> {
                emitMiniAppEvent(webViewRef, "safe_area_changed", """{"top":0,"bottom":0,"left":0,"right":0}""")
            }
            "web_app_request_content_safe_area" -> {
                emitMiniAppEvent(webViewRef, "content_safe_area_changed", """{"top":0,"bottom":0,"left":0,"right":0}""")
            }
            "web_app_setup_main_button" -> {
                mainButton = mainButton.copy(
                    isVisible = obj.optBoolean("is_visible", mainButton.isVisible),
                    isActive = obj.optBoolean("is_active", mainButton.isActive),
                    isProgressVisible = obj.optBoolean("is_progress_visible", false),
                    text = obj.optString("text", mainButton.text).ifBlank { mainButton.text },
                    colorHex = obj.optString("color", "").takeIf { it.isNotBlank() } ?: mainButton.colorHex,
                    textColorHex = obj.optString("text_color", "").takeIf { it.isNotBlank() } ?: mainButton.textColorHex
                )
            }
            "web_app_setup_back_button" -> {
                showBackButton = obj.optBoolean("is_visible", false)
            }
            "web_app_setup_settings_button" -> {
                showSettingsButton = obj.optBoolean("is_visible", false)
            }
            "web_app_setup_closing_behavior" -> {
                needCloseConfirmation = obj.optBoolean("need_confirmation", false)
            }
            "web_app_set_header_color" -> {
                val colorKey = obj.optString("color_key", "")
                val hex = obj.optString("color", "")
                customHeaderColor = when {
                    hex.startsWith("#") -> hex.parseCssColorOrNull()
                    colorKey == "bg_color" -> ext.voidBackground
                    colorKey == "secondary_bg_color" -> ext.cardSurface
                    else -> null
                }
            }
            "web_app_set_background_color" -> {
                val hex = obj.optString("color", "")
                customBgColor = hex.parseCssColorOrNull()
            }
            "web_app_open_link" -> {
                val url = obj.optString("url", "").trim()
                if (url.isNotEmpty()) {
                    if (isTelegramLinkUrl(url)) {
                        latestOnOpenTelegramLink(url)
                    } else {
                        latestOnOpenExternal(url)
                    }
                }
            }
            "web_app_open_tg_link" -> {
                val path = obj.optString("path_full", "").trim().removePrefix("/")
                if (path.isNotEmpty()) {
                    latestOnOpenTelegramLink("https://t.me/$path")
                }
            }
            "web_app_open_popup" -> {
                val title = obj.optString("title", launch.title).ifBlank { launch.title }
                val message = obj.optString("message", "")
                val rawButtons = obj.optJSONArray("buttons") ?: JSONArray()
                val parsed = buildList {
                    for (i in 0 until rawButtons.length()) {
                        val b = rawButtons.optJSONObject(i) ?: continue
                        val id = b.optString("id", "btn_$i")
                        val type = b.optString("type", "default")
                        val defaultText = when (type) {
                            "ok" -> "OK"
                            "close" -> "Close"
                            "cancel" -> "Cancel"
                            else -> "Confirm"
                        }
                        add(MiniAppPopupButton(id = id, type = type, text = b.optString("text", defaultText).ifBlank { defaultText }))
                    }
                }.ifEmpty { listOf(MiniAppPopupButton(id = "ok", type = "ok", text = "OK")) }
                popupState = MiniAppPopupState(title = title, message = message, buttons = parsed)
            }
            "web_app_trigger_haptic_feedback" -> {
                val kind = obj.optString("type", "impact")
                if (kind == "notification") {
                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                } else {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            }
            "web_app_read_text_from_clipboard" -> {
                val reqId = obj.optString("req_id", "")
                val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                val clipText = manager?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                emitMiniAppEvent(
                    webViewRef,
                    "clipboard_text_received",
                    JSONObject().put("req_id", reqId).put("data", clipText).toString()
                )
            }
            "web_app_data_send" -> {
                val payload = obj.optString("data", "")
                if (payload.isNotEmpty()) {
                    latestOnSendWebAppData?.invoke(payload) ?: run {
                        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        manager?.setPrimaryClip(ClipData.newPlainText("Mini App Data", payload))
                    }
                }
            }
        }
    }

    BackHandler(enabled = true) {
        when {
            showBackButton -> emitMiniAppEvent(webViewRef, "back_button_pressed", "{}")
            webViewRef?.canGoBack() == true -> webViewRef?.goBack()
            else -> requestCloseMiniApp()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                webViewRef?.removeJavascriptInterface("TelegramWebviewProxy")
                webViewRef?.stopLoading()
                webViewRef?.destroy()
            }
        }
    }

    Dialog(
        onDismissRequest = { requestCloseMiniApp() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = customBgColor ?: ext.voidBackground
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Surface(color = customHeaderColor ?: ext.topBarSurface) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    if (showBackButton) {
                                        emitMiniAppEvent(webViewRef, "back_button_pressed", "{}")
                                    } else {
                                        requestCloseMiniApp()
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag(if (showBackButton) "webapp_back_btn" else "webapp_close_btn")
                            ) {
                                Icon(
                                    imageVector = if (showBackButton) Icons.AutoMirrored.Filled.ArrowBack else Icons.Filled.Close,
                                    contentDescription = if (showBackButton) "Mini App back" else "Close WebApp",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = launch.title.ifBlank { "Telegram Mini App" },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isMiniAppReady) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = ext.cyanAccent.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = "MINI APP",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ext.cyanAccent,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = currentUrl,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.subtleText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (showSettingsButton) {
                                IconButton(
                                    onClick = { emitMiniAppEvent(webViewRef, "settings_button_pressed", "{}") },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("webapp_settings_btn")
                                ) {
                                    Icon(Icons.Filled.Settings, contentDescription = "Mini App settings", tint = ext.cyanAccent)
                                }
                            }
                            if (!showBackButton) {
                                IconButton(
                                    onClick = {
                                        if (webViewRef?.canGoBack() == true) {
                                            webViewRef?.goBack()
                                        }
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Web back", tint = ext.subtleText)
                                }
                            }
                            IconButton(
                                onClick = { webViewRef?.reload() },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Reload page", tint = ext.subtleText)
                            }
                            if (!isTelegramLinkUrl(currentUrl)) {
                                IconButton(
                                    onClick = { latestOnOpenExternal(currentUrl) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("webapp_external_btn")
                                ) {
                                    Icon(Icons.Filled.OpenInBrowser, contentDescription = "Open in external browser", tint = ext.cyanAccent)
                                }
                            }
                        }
                        if (progress in 1..99) {
                            LinearProgressIndicator(
                                progress = { progress / 100f },
                                modifier = Modifier.fillMaxWidth(),
                                color = ext.cyanAccent
                            )
                        }
                        HorizontalDivider(thickness = 0.6.dp, color = ext.divider)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.databaseEnabled = true
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                settings.builtInZoomControls = true
                                settings.displayZoomControls = false
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    settings.safeBrowsingEnabled = true
                                }
                                addJavascriptInterface(
                                    TelegramMiniAppJsBridge { type, data ->
                                        post { handleMiniAppEvent(type, data) }
                                    },
                                    "TelegramWebviewProxy"
                                )
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val url = request?.url?.toString().orEmpty()
                                        if (isTelegramLinkUrl(url)) {
                                            latestOnOpenTelegramLink(url)
                                            return true
                                        }
                                        if (url.startsWith("intent://", ignoreCase = true)) {
                                            val resolvedIntentLink = extractTelegramTargetFromIntentUri(url)
                                            if (resolvedIntentLink != null) {
                                                latestOnOpenTelegramLink(resolvedIntentLink)
                                            }
                                            return true
                                        }
                                        if (url.startsWith("http://", ignoreCase = true) ||
                                            url.startsWith("https://", ignoreCase = true)
                                        ) {
                                            currentUrl = url
                                            return false
                                        }
                                        latestOnOpenExternal(url)
                                        return true
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        injectMiniAppBootstrapScript(
                                            webView = view,
                                            themeParamsJson = latestThemeJson,
                                            viewportHeightPx = view?.height ?: 640,
                                            isExpanded = isExpanded
                                        )
                                    }
                                }
                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        progress = newProgress
                                    }
                                }
                                loadUrl(launch.url)
                                webViewRef = this
                            }
                        }
                    )
                }

                AnimatedVisibility(visible = mainButton.isVisible) {
                    val btnContainer = mainButton.colorHex.parseCssColorOrNull() ?: ext.cyanAccent
                    val btnTextColor = mainButton.textColorHex.parseCssColorOrNull() ?: onAccent
                    Surface(
                        color = ext.topBarSurface,
                        tonalElevation = 4.dp
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HorizontalDivider(thickness = 0.6.dp, color = ext.divider)
                            Button(
                                onClick = { emitMiniAppEvent(webViewRef, "main_button_pressed", "{}") },
                                enabled = mainButton.isActive && !mainButton.isProgressVisible,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = btnContainer,
                                    contentColor = btnTextColor
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("webapp_main_btn")
                            ) {
                                if (mainButton.isProgressVisible) {
                                    CircularProgressIndicator(
                                        color = btnTextColor,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text(
                                    text = mainButton.text,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    popupState?.let { popup ->
        AlertDialog(
            onDismissRequest = {
                popupState = null
                emitMiniAppEvent(webViewRef, "popup_closed", """{"button_id":""}""")
            },
            containerColor = ext.elevatedSurface,
            title = { Text(popup.title, fontWeight = FontWeight.Bold) },
            text = { Text(popup.message) },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    popup.buttons.forEach { btn ->
                        TextButton(
                            onClick = {
                                popupState = null
                                emitMiniAppEvent(
                                    webViewRef,
                                    "popup_closed",
                                    JSONObject().put("button_id", btn.id).toString()
                                )
                            }
                        ) {
                            Text(
                                text = btn.text,
                                color = if (btn.type == "destructive") ext.danger else ext.cyanAccent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        )
    }

    if (showCloseConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showCloseConfirmDialog = false },
            containerColor = ext.elevatedSurface,
            title = { Text("Close ${launch.title.ifBlank { "Mini App" }}?") },
            text = { Text("Changes you made in this Mini App may not be saved.") },
            confirmButton = {
                Button(
                    onClick = {
                        showCloseConfirmDialog = false
                        latestOnClose()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.danger, contentColor = Color.White)
                ) {
                    Text("Close Anyway")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCloseConfirmDialog = false }) {
                    Text("Stay", color = ext.cyanAccent)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun BlackPowerToolsSheet(
    ghostReadEnabled: Boolean,
    ghostEvents: List<GhostCapturedEvent>,
    translationTargetLang: String,
    hasComposerText: Boolean,
    accent: Color,
    onToggleGhostRead: (Boolean) -> Unit,
    onMarkReadNow: () -> Unit,
    onClearGhostEvents: () -> Unit,
    onSelectTranslationLang: (String) -> Unit,
    onScheduleComposer: (Int) -> Unit,
    onOpenCreatePoll: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ext.elevatedSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = accent)
                Column {
                    Text("BLACK+ Super-Powers", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Stealth reading, anti-delete vault, live translator, polls & scheduler",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.subtleText
                    )
                }
            }

            // 1. Stealth Ghost Read Mode
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ext.cardSurface,
                border = BorderStroke(1.dp, ext.cardBorder)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            Icon(Icons.Filled.VisibilityOff, contentDescription = null, tint = accent)
                            Column {
                                Text("Ghost Read Mode", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "Read incoming messages silently without sending blue ticks",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.subtleText
                                )
                            }
                        }
                        Switch(
                            checked = ghostReadEnabled,
                            onCheckedChange = onToggleGhostRead,
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accent),
                            modifier = Modifier.testTag("power_ghost_read_switch")
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            onMarkReadNow()
                            onDismiss()
                        },
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Send Read Receipt Now", color = accent)
                    }
                }
            }

            // 2. Schedule & Create Poll
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ext.cardSurface,
                border = BorderStroke(1.dp, ext.cardBorder)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.ScheduleSend, contentDescription = null, tint = accent)
                        Column {
                            Text("Schedule Message & Polls", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                if (hasComposerText) "Schedule your typed message:" else "Type text in message box first to schedule it",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.subtleText
                            )
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "+1 min" to 60,
                            "+15 min" to 15 * 60,
                            "+1 hour" to 3600,
                            "+24 hours" to 86400
                        ).forEach { (label, secs) ->
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onScheduleComposer(secs)
                                },
                                enabled = hasComposerText,
                                border = BorderStroke(1.dp, if (hasComposerText) accent else ext.divider)
                            ) {
                                Text(label, color = if (hasComposerText) accent else ext.subtleText)
                            }
                        }
                    }
                    HorizontalDivider(color = ext.divider)
                    Button(
                        onClick = {
                            onDismiss()
                            onOpenCreatePoll()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent.copy(alpha = 0.16f),
                            contentColor = accent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("power_create_poll_btn")
                    ) {
                        Icon(Icons.Filled.Poll, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Create Live Telegram Poll", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 3. Built-In Translator Language
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ext.cardSurface,
                border = BorderStroke(1.dp, ext.cardBorder)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Translate, contentDescription = null, tint = accent)
                        Column {
                            Text("Instant Free Message Translator", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Tap any message bubble -> Translate to view inline", style = MaterialTheme.typography.labelSmall, color = ext.subtleText)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TRANSLATION_LANGUAGES.forEach { (code, name) ->
                            FilterChip(
                                selected = translationTargetLang == code,
                                onClick = { onSelectTranslationLang(code) },
                                label = { Text(name) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = accent.copy(alpha = 0.2f),
                                    selectedLabelColor = accent
                                )
                            )
                        }
                    }
                }
            }

            // 4. Anti-Delete & Edit History Vault
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ext.cardSurface,
                border = BorderStroke(1.dp, ext.cardBorder)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.History, contentDescription = null, tint = accent)
                            Text("Anti-Delete & Edit Vault (${ghostEvents.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        if (ghostEvents.isNotEmpty()) {
                            IconButton(onClick = onClearGhostEvents) {
                                Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear vault", tint = ext.danger)
                            }
                        }
                    }
                    if (ghostEvents.isEmpty()) {
                        Text(
                            text = "If anyone deletes or edits a message in this open session, BLACK MESSENGER automatically preserves the original text here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.subtleText
                        )
                    } else {
                        ghostEvents.take(15).forEach { ev ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ext.elevatedSurface,
                                border = BorderStroke(1.dp, ext.divider)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${ev.senderName} · ${ev.kind.label}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (ev.kind == GhostEventKind.DELETED) ext.danger else ext.warning,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(ev.timestampLabel, style = MaterialTheme.typography.labelSmall, color = ext.subtleText)
                                    }
                                    if (ev.originalText.isNotBlank()) {
                                        Text("Original: ${ev.originalText}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (!ev.updatedText.isNullOrBlank()) {
                                        Text("Edited to: ${ev.updatedText}", style = MaterialTheme.typography.bodySmall, color = ext.subtleText)
                                    }
                                    if (!ev.attachmentSummary.isNullOrBlank()) {
                                        Text("Media: ${ev.attachmentSummary}", style = MaterialTheme.typography.labelSmall, color = accent)
                                    }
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
internal fun CreatePollDialog(
    accent: Color,
    onCreatePoll: (question: String, options: List<String>, allowsMultiple: Boolean, isAnonymous: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    var question by remember { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "") }
    var allowsMultiple by remember { mutableStateOf(false) }
    var isAnonymous by remember { mutableStateOf(true) }

    val validOptions = options.map { it.trim() }.filter { it.isNotEmpty() }
    val canSend = question.trim().isNotEmpty() && validOptions.size >= 2

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.elevatedSurface,
        title = { Text("Create Telegram Poll") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text("Poll Question") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                options.forEachIndexed { idx, value ->
                    OutlinedTextField(
                        value = value,
                        onValueChange = { options[idx] = it },
                        label = { Text("Option ${idx + 1}") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (options.size < 6) {
                    TextButton(onClick = { options.add("") }) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Option", color = accent)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Multiple Answers", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = allowsMultiple, onCheckedChange = { allowsMultiple = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Anonymous Voting", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = isAnonymous, onCheckedChange = { isAnonymous = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (canSend) {
                        onCreatePoll(question.trim(), validOptions, allowsMultiple, isAnonymous)
                        onDismiss()
                    }
                },
                enabled = canSend,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = if (ext.isDark) Color(0xFF061018) else Color.White
                )
            ) {
                Text("Send Poll")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = ext.subtleText)
            }
        }
    )
}

internal fun isTelegramLinkUrl(url: String): Boolean {
    val lower = url.trim().lowercase(Locale.US)
    return lower.startsWith("tg://") ||
        lower.startsWith("https://t.me/") ||
        lower.startsWith("http://t.me/") ||
        lower.startsWith("https://telegram.me/") ||
        lower.startsWith("http://telegram.me/") ||
        lower.startsWith("https://telegram.dog/") ||
        lower.startsWith("http://telegram.dog/")
}

internal fun extractTelegramTargetFromIntentUri(intentUrl: String): String? {
    val parsed = runCatching { Intent.parseUri(intentUrl, Intent.URI_INTENT_SCHEME) }.getOrNull()
    val dataStr = parsed?.dataString?.takeIf { isTelegramLinkUrl(it) }
    if (dataStr != null) return dataStr
    val fallback = parsed?.getStringExtra("browser_fallback_url")?.takeIf { isTelegramLinkUrl(it) }
    if (fallback != null) return fallback
    val lower = intentUrl.lowercase(Locale.US)
    if (lower.contains("org.telegram.messenger") || lower.contains("scheme=tg")) {
        val afterScheme = intentUrl.substringAfter("intent://", "").substringBefore("#Intent")
        if (afterScheme.isNotBlank()) return "tg://$afterScheme"
    }
    return null
}

@Composable
internal fun TelegramVoipNoticeDialog(
    peerName: String,
    phoneDigits: String = "",
    telegramDeepLink: String? = null,
    onPhoneDial: (() -> Unit)? = null,
    onSendVoiceNote: (() -> Unit)? = null,
    onOpenOfficialTelegram: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val onAccent = if (ext.isDark) Color(0xFF061018) else Color.White
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.elevatedSurface,
        title = {
            Text(
                text = "Telegram VoIP Call Unavailable In-App",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Direct Telegram voice & video calls to $peerName require Telegram's C++ libtgcalls media engine, which is not bundled with TDLib 1.8.70 (tdl-coroutines 18.0.0).",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.subtleText
                )
                Text(
                    text = if (phoneDigits.isNotEmpty()) {
                        "You can place a regular SIM phone call, send an encrypted Voice Note inside BLACK MESSENGER, or open the official Telegram app."
                    } else {
                        "You can send an encrypted Voice Note inside BLACK MESSENGER, or explicitly open the official Telegram app to place a VoIP call."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (phoneDigits.isNotEmpty() && onPhoneDial != null) {
                    Button(
                        onClick = {
                            onDismiss()
                            onPhoneDial()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.cyanAccent,
                            contentColor = onAccent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voip_dialog_phone_call_btn")
                    ) {
                        Icon(Icons.Filled.Phone, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Phone Call (SIM)", fontWeight = FontWeight.Bold)
                    }
                }
                if (onSendVoiceNote != null) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onSendVoiceNote()
                        },
                        border = BorderStroke(1.dp, ext.cyanAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voip_dialog_voice_note_btn")
                    ) {
                        Text("Send Voice Note In-App", color = ext.cyanAccent, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (telegramDeepLink != null && onOpenOfficialTelegram != null) {
                    TextButton(
                        onClick = {
                            onDismiss()
                            onOpenOfficialTelegram()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voip_dialog_official_tg_btn")
                    ) {
                        Text("Open Official Telegram App (VoIP)", color = ext.telegramAccent)
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Close", color = ext.subtleText)
                }
            }
        }
    )
}
