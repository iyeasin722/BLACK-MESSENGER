package com.example.ui.chatdetail

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.designsystem.BlackMonogramTile
import com.example.core.designsystem.HonestStatusChip
import com.example.core.model.AttachmentKind
import com.example.core.model.ChatMessage
import com.example.core.model.ChatSummary
import com.example.tdlib.TdLibPeerProfile
import com.example.tdlib.TdLibProfilePostsUi
import com.example.tdlib.TdLibProfileStoryUi
import com.example.ui.profile.ProfileStoryTile
import com.example.ui.profile.ProfileStoryViewerDialog
import com.example.ui.profile.TelegramQrPassDialog
import com.example.ui.theme.LocalBlackExtendedColors
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeerProfileBottomSheet(
    profile: TdLibPeerProfile?,
    isLoading: Boolean,
    fallbackName: String,
    fallbackPhotoPath: String? = null,
    isMuted: Boolean = false,
    canToggleMute: Boolean = false,
    canStartSecretChat: Boolean = true,
    peerPosts: TdLibProfilePostsUi = TdLibProfilePostsUi(),
    shareableGroupChats: List<ChatSummary> = emptyList(),
    mediaItems: List<ChatMessage> = emptyList(),
    onDismiss: () -> Unit,
    onMessageClick: (() -> Unit)? = null,
    onAddOrEditContact: ((firstName: String, lastName: String) -> Unit)? = null,
    onRemoveContact: (() -> Unit)? = null,
    onToggleBlock: (() -> Unit)? = null,
    onToggleMute: (() -> Unit)? = null,
    onStartSecretChat: (() -> Unit)? = null,
    onLinkClick: (String) -> Unit = {},
    onOpenMiniApp: (() -> Unit)? = null,
    onRestartBot: (() -> Unit)? = null,
    onAddBotToGroup: ((targetChatId: Long) -> Unit)? = null
) {
    val ext = LocalBlackExtendedColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val onAccent = if (ext.isDark) Color(0xFF05070A) else Color.White

    var showContactNameDialog by remember { mutableStateOf(false) }
    var showRemoveConfirm by remember { mutableStateOf(false) }
    var showBlockConfirm by remember { mutableStateOf(false) }
    var showQrPassDialog by remember { mutableStateOf(false) }
    var inspectedStory by remember { mutableStateOf<TdLibProfileStoryUi?>(null) }
    var selectedPeerPostsTab by remember { mutableIntStateOf(0) }
    var selectedBotTab by remember { mutableIntStateOf(0) }
    var showAddToGroupDialog by remember { mutableStateOf(false) }
    var showVoipNoticeDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ext.elevatedSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (isLoading && profile == null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(color = ext.cyanAccent, modifier = Modifier.size(28.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Loading Telegram profile...", color = ext.subtleText)
                }
            } else if (profile?.isBot == true) {
                // Telegram Mini App & Bot Profile Layout
                val displayName = profile.displayName.ifBlank { fallbackName }
                val photo = profile.photoPath ?: fallbackPhotoPath
                val cleanUsername = profile.username?.trim()?.removePrefix("@").orEmpty()
                val bioText = profile.botDescription?.takeIf { it.isNotBlank() } ?: profile.bio
                val canLaunchMiniApp = profile.hasMainWebApp || !profile.botMenuButtonUrl.isNullOrBlank()

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BlackMonogramTile(
                        name = displayName,
                        sizeDp = 84,
                        photoPath = photo,
                        accentOverride = if (profile.isBlocked) ext.danger else null
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        if (profile.isVerified) {
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = "Verified bot",
                                tint = ext.cyanAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    val monthlyUsersLabel = buildString {
                        append("bot")
                        if (profile.botActiveUsers > 0) {
                            append(" · ")
                            append(formatBotMonthlyUsers(profile.botActiveUsers))
                            append(" monthly users")
                        }
                    }
                    Text(
                        text = monthlyUsersLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.subtleText
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HonestStatusChip(label = "MINI APP BOT", accentColor = ext.telegramAccent)
                        if (!profile.botVerificationLabel.isNullOrBlank()) {
                            HonestStatusChip(
                                label = profile.botVerificationLabel.uppercase(Locale.US),
                                accentColor = ext.cyanAccent
                            )
                        }
                        if (profile.isBlocked) {
                            HonestStatusChip(label = "STOPPED", accentColor = ext.danger)
                        }
                    }
                }

                // Prominent Telegram "Open App" Launch CTA
                if (canLaunchMiniApp) {
                    val launchLabel = profile.botMenuButtonText?.takeIf { it.isNotBlank() } ?: "Open App"
                    Button(
                        onClick = {
                            if (onOpenMiniApp != null) {
                                onOpenMiniApp()
                            } else if (!profile.botMenuButtonUrl.isNullOrBlank()) {
                                onLinkClick(profile.botMenuButtonUrl)
                            } else if (cleanUsername.isNotEmpty()) {
                                onLinkClick("https://t.me/$cleanUsername?startapp=launch")
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent, contentColor = onAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("bot_profile_open_app_btn")
                    ) {
                        Icon(Icons.Filled.Apps, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(launchLabel, fontWeight = FontWeight.Bold)
                    }
                }

                // 4-Column Quick Action Row: Message / Mute / Share / Stop or Restart
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onMessageClick != null) {
                        PeerActionTile(
                            icon = Icons.AutoMirrored.Filled.Chat,
                            label = "Message",
                            tint = ext.cyanAccent,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("peer_profile_message_btn"),
                            onClick = onMessageClick
                        )
                    }
                    if (canToggleMute && onToggleMute != null) {
                        PeerActionTile(
                            icon = if (isMuted) Icons.Filled.NotificationsActive else Icons.AutoMirrored.Filled.VolumeOff,
                            label = if (isMuted) "Unmute" else "Mute",
                            tint = ext.cyanAccent,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("peer_profile_mute_btn"),
                            onClick = onToggleMute
                        )
                    }
                    PeerActionTile(
                        icon = Icons.Filled.Share,
                        label = "Share",
                        tint = ext.cyanAccent,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bot_profile_share_btn"),
                        onClick = {
                            val shareText = if (cleanUsername.isNotEmpty()) {
                                "Open $displayName on Telegram: https://t.me/$cleanUsername"
                            } else {
                                "$displayName (Telegram Bot ID #${profile.userId})"
                            }
                            runCatching {
                                context.startActivity(
                                    Intent.createChooser(
                                        Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        },
                                        "Share $displayName"
                                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                    )
                    if (profile.isBlocked && onRestartBot != null) {
                        PeerActionTile(
                            icon = Icons.Filled.RestartAlt,
                            label = "Restart",
                            tint = ext.success,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("peer_profile_restart_bot_btn"),
                            onClick = onRestartBot
                        )
                    } else if (onToggleBlock != null) {
                        PeerActionTile(
                            icon = if (profile.isBlocked) Icons.Filled.RestartAlt else Icons.Filled.Block,
                            label = if (profile.isBlocked) "Restart" else "Stop Bot",
                            tint = if (profile.isBlocked) ext.success else ext.danger,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("peer_profile_block_btn"),
                            onClick = {
                                if (profile.isBlocked) onToggleBlock() else showBlockConfirm = true
                            }
                        )
                    }
                }

                // Affiliate Program Card (Telegram Mini App Partner Commission)
                if (profile.affiliateCommissionPermille > 0) {
                    val percentFormatted = String.format(Locale.US, "%.1f%%", profile.affiliateCommissionPermille / 10.0)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = ext.cyanAccent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, ext.cyanAccent.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = "Affiliate Program",
                                tint = ext.cyanAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Affiliate Program · $percentFormatted Commission",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ext.cyanAccent,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Earn $percentFormatted in Telegram Stars from referred Mini App purchases.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.subtleText
                                )
                            }
                        }
                    }
                }

                // Bot Info Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = ext.cardSurface,
                    border = BorderStroke(1.dp, ext.cardBorder)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (bioText.isNotBlank()) {
                            PeerBioLine(
                                bio = bioText,
                                label = "Bot Info & Description",
                                linkColor = ext.cyanAccent,
                                onLinkClick = { target -> onLinkClick(target) }
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                        }

                        if (cleanUsername.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    PeerInfoLine(
                                        value = "@$cleanUsername",
                                        label = "Bot Username · Tap to copy link",
                                        valueColor = ext.cyanAccent,
                                        onClick = {
                                            clipboard.setText(AnnotatedString("https://t.me/$cleanUsername"))
                                            Toast.makeText(context, "Copied https://t.me/$cleanUsername", Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                }
                                IconButton(
                                    onClick = { showQrPassDialog = true },
                                    modifier = Modifier
                                        .padding(end = 6.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("bot_profile_qr_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.QrCode2,
                                        contentDescription = "Show Bot QR Code",
                                        tint = ext.cyanAccent
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                        }

                        val extraUsernames = profile.allUsernames.drop(1)
                        if (extraUsernames.isNotEmpty()) {
                            PeerInfoLine(
                                value = extraUsernames.joinToString(", ") { "@$it" },
                                label = "Collectible & Secondary Usernames"
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                        }

                        PeerInfoLine(
                            value = "#${profile.userId}",
                            label = "Bot User ID · Tap to copy",
                            trailingIcon = Icons.Filled.ContentCopy,
                            onClick = {
                                clipboard.setText(AnnotatedString(profile.userId.toString()))
                                Toast.makeText(context, "Copied Bot ID #${profile.userId}", Toast.LENGTH_SHORT).show()
                            }
                        )

                        if (!profile.botPrivacyPolicyUrl.isNullOrBlank()) {
                            HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                            PeerInfoLine(
                                value = "Privacy Policy & Terms",
                                label = profile.botPrivacyPolicyUrl,
                                valueColor = ext.cyanAccent,
                                trailingIcon = Icons.Filled.Security,
                                onClick = { onLinkClick(profile.botPrivacyPolicyUrl) }
                            )
                        }
                    }
                }

                // Add to Group or Channel
                if ((profile.botCanJoinGroups || shareableGroupChats.isNotEmpty()) && onAddBotToGroup != null) {
                    OutlinedButton(
                        onClick = { showAddToGroupDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ext.cyanAccent.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("bot_profile_add_group_btn")
                    ) {
                        Icon(Icons.Filled.Group, contentDescription = null, tint = ext.cyanAccent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Add to Group or Channel", color = ext.cyanAccent)
                    }
                }

                // Bot Preview | Media | Links Tabs
                BotProfileContentTabs(
                    profile = profile,
                    mediaItems = mediaItems,
                    bioText = bioText,
                    selectedTab = selectedBotTab,
                    onSelectTab = { selectedBotTab = it },
                    onOpenMiniApp = onOpenMiniApp,
                    onLinkClick = onLinkClick
                )
            } else {
                // Regular Telegram Peer Profile Layout
                val displayName = profile?.displayName?.ifBlank { fallbackName } ?: fallbackName
                val photo = profile?.photoPath ?: fallbackPhotoPath
                val isOnline = profile?.isOnline == true
                val statusLabel = profile?.statusLabel?.ifBlank { "Telegram user" } ?: "Telegram user"

                // Header: Avatar + Name + Badges + Status
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    BlackMonogramTile(
                        name = displayName,
                        sizeDp = 72,
                        photoPath = photo,
                        accentOverride = if (profile?.isBlocked == true) ext.danger else null
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (profile?.isVerified == true) {
                                Icon(
                                    imageVector = Icons.Filled.Verified,
                                    contentDescription = "Verified",
                                    tint = ext.cyanAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isOnline) ext.cyanAccent else ext.subtleText
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (profile?.isContact == true) {
                                HonestStatusChip(
                                    label = if (profile.isMutualContact) "MUTUAL CONTACT" else "CONTACT",
                                    accentColor = ext.success
                                )
                            }
                            if (profile?.isBlocked == true) {
                                HonestStatusChip(label = "BLOCKED", accentColor = ext.danger)
                            }
                        }
                    }
                }

                // Quick Action Pill Row (Message / Call / Mute / Add or Remove Contact)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onMessageClick != null) {
                        PeerActionTile(
                            icon = Icons.AutoMirrored.Filled.Chat,
                            label = "Message",
                            tint = ext.cyanAccent,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("peer_profile_message_btn"),
                            onClick = onMessageClick
                        )
                    }

                    val phoneDigits = profile?.phoneNumber?.filter { it.isDigit() }.orEmpty()
                    val cleanUsername = profile?.username?.trim()?.removePrefix("@").orEmpty()
                    if (phoneDigits.isNotEmpty() || cleanUsername.isNotEmpty()) {
                        PeerActionTile(
                            icon = Icons.Outlined.Call,
                            label = "Call",
                            tint = ext.cyanAccent,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("peer_profile_call_btn"),
                            onClick = {
                                if (phoneDigits.isNotEmpty()) {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_DIAL, Uri.parse("tel:+$phoneDigits"))
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }.onFailure {
                                        Toast.makeText(context, "No calling app found.", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    showVoipNoticeDialog = true
                                }
                            }
                        )
                    }

                    if (canToggleMute && onToggleMute != null) {
                        PeerActionTile(
                            icon = if (isMuted) Icons.Filled.NotificationsActive else Icons.AutoMirrored.Filled.VolumeOff,
                            label = if (isMuted) "Unmute" else "Mute",
                            tint = ext.cyanAccent,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("peer_profile_mute_btn"),
                            onClick = onToggleMute
                        )
                    }

                    if (profile != null) {
                        if (!profile.isContact && onAddOrEditContact != null) {
                            PeerActionTile(
                                icon = Icons.Outlined.PersonAdd,
                                label = "Add Contact",
                                tint = ext.success,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("peer_profile_add_contact_btn"),
                                onClick = { showContactNameDialog = true }
                            )
                        } else if (profile.isContact && onRemoveContact != null) {
                            PeerActionTile(
                                icon = Icons.Filled.PersonRemove,
                                label = "Remove",
                                tint = ext.danger,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("peer_profile_remove_contact_btn"),
                                onClick = { showRemoveConfirm = true }
                            )
                        }
                    }
                }

                // Info Card (Mobile, Username + QR, Bio, Birthday & Age, Copyable User ID, Groups in Common)
                if (profile != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, ext.cardBorder)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (profile.phoneNumber.isNotBlank()) {
                                val formattedPhone = if (profile.phoneNumber.startsWith("+")) {
                                    profile.phoneNumber
                                } else {
                                    "+${profile.phoneNumber}"
                                }
                                PeerInfoLine(
                                    value = formattedPhone,
                                    label = "Mobile · Tap to dial",
                                    valueColor = MaterialTheme.colorScheme.onSurface,
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_DIAL, Uri.parse("tel:$formattedPhone"))
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    }
                                )
                                HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                            }

                            if (!profile.username.isNullOrBlank()) {
                                val uname = profile.username
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        PeerInfoLine(
                                            value = "@$uname",
                                            label = "Username · Tap to copy link",
                                            valueColor = ext.cyanAccent,
                                            onClick = {
                                                clipboard.setText(AnnotatedString("https://t.me/$uname"))
                                                Toast.makeText(context, "Copied https://t.me/$uname", Toast.LENGTH_SHORT).show()
                                            }
                                        )
                                    }
                                    IconButton(
                                        onClick = { showQrPassDialog = true },
                                        modifier = Modifier
                                            .padding(end = 6.dp)
                                            .minimumInteractiveComponentSize()
                                            .testTag("peer_profile_qr_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.QrCode2,
                                            contentDescription = "Show Telegram QR Pass",
                                            tint = ext.cyanAccent
                                        )
                                    }
                                }
                                HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                            }

                            val extraUsernames = profile.allUsernames.drop(1)
                            if (extraUsernames.isNotEmpty()) {
                                PeerInfoLine(
                                    value = extraUsernames.joinToString(", ") { "@$it" },
                                    label = "Additional Usernames"
                                )
                                HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                            }

                            val bioText = profile.bio
                            if (bioText.isNotBlank()) {
                                PeerBioLine(
                                    bio = bioText,
                                    label = "Bio",
                                    linkColor = ext.cyanAccent,
                                    onLinkClick = { target -> onLinkClick(target) }
                                )
                                HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                            }

                            if (!profile.birthdateLabel.isNullOrBlank()) {
                                PeerInfoLine(
                                    value = profile.birthdateLabel,
                                    label = "Birthday & Age"
                                )
                                HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                            }

                            PeerInfoLine(
                                value = "#${profile.userId}",
                                label = "User ID · Tap to copy",
                                trailingIcon = Icons.Filled.ContentCopy,
                                onClick = {
                                    clipboard.setText(AnnotatedString(profile.userId.toString()))
                                    Toast.makeText(context, "Copied User ID #${profile.userId}", Toast.LENGTH_SHORT).show()
                                }
                            )

                            if (profile.groupInCommonCount > 0) {
                                HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                                PeerInfoLine(
                                    value = "${profile.groupInCommonCount} groups in common",
                                    label = "Shared Chats"
                                )
                            }
                        }
                    }

                    // Peer Posts | Archived Posts Grid
                    PeerProfileStoriesSection(
                        postsUi = peerPosts,
                        selectedTab = selectedPeerPostsTab,
                        onSelectTab = { selectedPeerPostsTab = it },
                        onInspectStory = { inspectedStory = it }
                    )
                }

                // Contact edit / Secret chat / Block footer actions
                if (profile != null && profile.isContact && onAddOrEditContact != null) {
                    OutlinedButton(
                        onClick = { showContactNameDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ext.cyanAccent.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("peer_profile_edit_contact_btn")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, tint = ext.cyanAccent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Edit Contact Name", color = ext.cyanAccent)
                    }
                }

                if (canStartSecretChat && onStartSecretChat != null) {
                    OutlinedButton(
                        onClick = onStartSecretChat,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ext.success.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("peer_profile_secret_chat_btn")
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = ext.success, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Start Secret Chat", color = ext.success)
                    }
                }

                if (onToggleBlock != null) {
                    val isBlocked = profile?.isBlocked == true
                    OutlinedButton(
                        onClick = {
                            if (isBlocked) {
                                onToggleBlock()
                            } else {
                                showBlockConfirm = true
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("peer_profile_block_btn")
                    ) {
                        Icon(Icons.Filled.Block, contentDescription = null, tint = ext.danger, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isBlocked) "Unblock User" else "Block User",
                            color = ext.danger
                        )
                    }
                }
            }
        }
    }

    if (showContactNameDialog && profile != null && onAddOrEditContact != null) {
        AddOrEditContactDialog(
            title = if (profile.isContact) "Edit Contact Name" else "Add to Contacts",
            requirePhoneOrUsername = false,
            initialFirstName = profile.firstName.ifBlank { profile.displayName },
            initialLastName = profile.lastName,
            confirmLabel = if (profile.isContact) "Save" else "Add Contact",
            onConfirm = { _, first, last ->
                showContactNameDialog = false
                onAddOrEditContact(first, last)
            },
            onDismiss = { showContactNameDialog = false }
        )
    }

    if (showRemoveConfirm && profile != null && onRemoveContact != null) {
        AlertDialog(
            onDismissRequest = { showRemoveConfirm = false },
            containerColor = ext.elevatedSurface,
            title = { Text("Remove Contact?") },
            text = { Text("Remove ${profile.displayName} from your Telegram contacts?") },
            confirmButton = {
                Button(
                    onClick = {
                        showRemoveConfirm = false
                        onRemoveContact()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.danger, contentColor = Color.White),
                    modifier = Modifier.testTag("peer_profile_confirm_remove_btn")
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveConfirm = false }) {
                    Text("Cancel", color = ext.subtleText)
                }
            }
        )
    }

    if (showBlockConfirm && onToggleBlock != null) {
        val isBot = profile?.isBot == true
        AlertDialog(
            onDismissRequest = { showBlockConfirm = false },
            containerColor = ext.elevatedSurface,
            title = {
                Text(
                    if (isBot) "Stop ${profile?.displayName ?: fallbackName}?"
                    else "Block ${profile?.displayName ?: fallbackName}?"
                )
            },
            text = {
                Text(
                    if (isBot) "Stopping this bot will block updates and messages from it until you restart it."
                    else "Blocked users cannot send you messages or call you on Telegram."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBlockConfirm = false
                        onToggleBlock()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.danger, contentColor = Color.White),
                    modifier = Modifier.testTag("peer_profile_confirm_block_btn")
                ) {
                    Text(if (isBot) "Stop Bot" else "Block")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockConfirm = false }) {
                    Text("Cancel", color = ext.subtleText)
                }
            }
        )
    }

    if (showQrPassDialog && profile != null) {
        val cleanUname = profile.username?.trim()?.removePrefix("@").orEmpty()
        val shareUrl = if (cleanUname.isNotEmpty()) "https://t.me/$cleanUname" else "tg://user?id=${profile.userId}"
        val handleLabel = if (cleanUname.isNotEmpty()) "@$cleanUname" else "ID #${profile.userId}"
        TelegramQrPassDialog(
            displayName = profile.displayName.ifBlank { fallbackName },
            handleLabel = handleLabel,
            shareUrl = shareUrl,
            onCopy = {
                clipboard.setText(AnnotatedString(shareUrl))
                Toast.makeText(context, "Copied $shareUrl", Toast.LENGTH_SHORT).show()
                showQrPassDialog = false
            },
            onDismiss = { showQrPassDialog = false }
        )
    }

    inspectedStory?.let { story ->
        ProfileStoryViewerDialog(
            story = story,
            canToggleArchive = false,
            onToggleArchive = {},
            onDismiss = { inspectedStory = null }
        )
    }

    if (showAddToGroupDialog && profile != null && onAddBotToGroup != null) {
        AlertDialog(
            onDismissRequest = { showAddToGroupDialog = false },
            containerColor = ext.elevatedSurface,
            title = { Text("Add ${profile.displayName} to Chat", fontWeight = FontWeight.Bold) },
            text = {
                if (shareableGroupChats.isEmpty()) {
                    Text(
                        text = "No Telegram groups or channels where you can add bots were found in your chat list yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.subtleText
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        shareableGroupChats.take(25).forEach { targetChat ->
                            val targetId = targetChat.id.toLongOrNull() ?: return@forEach
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        showAddToGroupDialog = false
                                        onAddBotToGroup(targetId)
                                    }
                                    .testTag("add_bot_target_$targetId"),
                                shape = RoundedCornerShape(12.dp),
                                color = ext.cardSurface,
                                border = BorderStroke(1.dp, ext.cardBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    BlackMonogramTile(
                                        name = targetChat.title,
                                        sizeDp = 36,
                                        photoPath = targetChat.photoPath
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = targetChat.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = targetChat.chatType.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.subtleText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddToGroupDialog = false }) {
                    Text("Close", color = ext.cyanAccent)
                }
            }
        )
    }

    if (showVoipNoticeDialog && profile != null) {
        val phoneDigits = profile.phoneNumber.filter { it.isDigit() }
        val cleanUsername = profile.username?.trim()?.removePrefix("@").orEmpty()
        val deepLink = cleanUsername.takeIf { it.isNotEmpty() }?.let { "tg://resolve?domain=$it" }
            ?: phoneDigits.takeIf { it.isNotEmpty() }?.let { "tg://resolve?phone=$it" }
        TelegramVoipNoticeDialog(
            peerName = profile.displayName.ifBlank { fallbackName },
            phoneDigits = phoneDigits,
            telegramDeepLink = deepLink,
            onPhoneDial = if (phoneDigits.isNotEmpty()) {
                {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_DIAL, Uri.parse("tel:+$phoneDigits"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }.onFailure {
                        Toast.makeText(context, "No phone dialer app found.", Toast.LENGTH_SHORT).show()
                    }
                }
            } else null,
            onSendVoiceNote = onMessageClick?.let { openMsg ->
                {
                    onDismiss()
                    openMsg()
                }
            },
            onOpenOfficialTelegram = deepLink?.let { tgUri ->
                {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(tgUri))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }.onFailure {
                        Toast.makeText(context, "Official Telegram app is not installed.", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDismiss = { showVoipNoticeDialog = false }
        )
    }
}

@Composable
private fun BotProfileContentTabs(
    profile: TdLibPeerProfile,
    mediaItems: List<ChatMessage>,
    bioText: String,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onOpenMiniApp: (() -> Unit)?,
    onLinkClick: (String) -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val mediaOnly = remember(mediaItems) {
        mediaItems.filter {
            it.attachmentKind == AttachmentKind.IMAGE ||
                it.attachmentKind == AttachmentKind.VIDEO ||
                it.isAnimation
        }.asReversed().take(12)
    }
    val extractedLinks = remember(bioText, profile.botPrivacyPolicyUrl, profile.botMenuButtonUrl, mediaItems) {
        val pattern = Regex("""(https?://[^\s]+|t\.me/[A-Za-z0-9_+./-]+|@[A-Za-z0-9_]{3,})""")
        val found = linkedSetOf<String>()
        profile.botMenuButtonUrl?.takeIf { it.isNotBlank() }?.let { found.add(it) }
        profile.botPrivacyPolicyUrl?.takeIf { it.isNotBlank() }?.let { found.add(it) }
        pattern.findAll(bioText).forEach { found.add(it.value) }
        mediaItems.asReversed().take(60).forEach { msg ->
            pattern.findAll(msg.text).forEach { found.add(it.value) }
        }
        found.toList()
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PeerTabChip(
                label = "Preview",
                selected = selectedTab == 0,
                testTag = "bot_tab_preview",
                modifier = Modifier.weight(1f),
                onClick = { onSelectTab(0) }
            )
            PeerTabChip(
                label = "Media (${mediaOnly.size})",
                selected = selectedTab == 1,
                testTag = "bot_tab_media",
                modifier = Modifier.weight(1f),
                onClick = { onSelectTab(1) }
            )
            PeerTabChip(
                label = "Links (${extractedLinks.size})",
                selected = selectedTab == 2,
                testTag = "bot_tab_links",
                modifier = Modifier.weight(1f),
                onClick = { onSelectTab(2) }
            )
        }

        when (selectedTab) {
            0 -> {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = ext.cardSurface,
                    border = BorderStroke(1.dp, ext.cardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Apps, contentDescription = null, tint = ext.cyanAccent, modifier = Modifier.size(18.dp))
                            Text(
                                text = if (profile.hasMainWebApp) "Interactive Telegram Mini App" else "Bot Capabilities",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = bioText.ifBlank {
                                "Launch this bot inside BLACK MESSENGER with native Telegram WebApp events, theme syncing, and secure chat links."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.subtleText
                        )
                        if (!profile.botMenuButtonUrl.isNullOrBlank()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        if (onOpenMiniApp != null) onOpenMiniApp()
                                        else onLinkClick(profile.botMenuButtonUrl)
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = profile.botMenuButtonUrl,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.cyanAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(Icons.Filled.OpenInNew, contentDescription = "Launch App", tint = ext.cyanAccent, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
            1 -> {
                if (mediaOnly.isEmpty()) {
                    EmptyPeerTabCard(
                        icon = Icons.Filled.PhotoLibrary,
                        title = "No shared bot media yet",
                        subtitle = "Photos, videos, and animations sent by ${profile.displayName} appear here."
                    )
                } else {
                    val rows = mediaOnly.chunked(3)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        rows.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { msg ->
                                    val thumbPath = msg.thumbnailLocalPath ?: msg.localFilePath
                                    val thumbFile = thumbPath?.let { File(it) }?.takeIf { it.exists() }
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(10.dp)),
                                        shape = RoundedCornerShape(10.dp),
                                        color = ext.cardSurface,
                                        border = BorderStroke(1.dp, ext.cardBorder)
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            if (thumbFile != null) {
                                                AsyncImage(
                                                    model = thumbFile,
                                                    contentDescription = msg.attachmentName ?: "Bot media",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = if (msg.attachmentKind == AttachmentKind.VIDEO) Icons.Filled.PlayArrow else Icons.Filled.PhotoLibrary,
                                                    contentDescription = null,
                                                    tint = ext.cyanAccent
                                                )
                                            }
                                        }
                                    }
                                }
                                repeat((3 - rowItems.size).coerceAtLeast(0)) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                if (extractedLinks.isEmpty()) {
                    EmptyPeerTabCard(
                        icon = Icons.Filled.Link,
                        title = "No links shared yet",
                        subtitle = "App links, policies, and @mentions from this bot appear here."
                    )
                } else {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, ext.cardBorder)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            extractedLinks.forEachIndexed { idx, link ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clickable { onLinkClick(link) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Filled.Link, contentDescription = null, tint = ext.cyanAccent, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = link,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.cyanAccent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (idx < extractedLinks.lastIndex) {
                                    HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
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
private fun PeerProfileStoriesSection(
    postsUi: TdLibProfilePostsUi,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onInspectStory: (TdLibProfileStoryUi) -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val items = if (selectedTab == 0) postsUi.posted else postsUi.archived

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PeerTabChip(
                label = "Posts (${postsUi.posted.size})",
                selected = selectedTab == 0,
                testTag = "peer_posts_tab",
                modifier = Modifier.weight(1f),
                onClick = { onSelectTab(0) }
            )
            PeerTabChip(
                label = "Archived (${postsUi.archived.size})",
                selected = selectedTab == 1,
                testTag = "peer_archived_tab",
                modifier = Modifier.weight(1f),
                onClick = { onSelectTab(1) }
            )
        }

        if (postsUi.isLoading && items.isEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(color = ext.cyanAccent, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Loading Telegram profile posts...", style = MaterialTheme.typography.bodySmall, color = ext.subtleText)
            }
        } else if (items.isEmpty()) {
            EmptyPeerTabCard(
                icon = if (selectedTab == 0) Icons.Filled.PhotoLibrary else Icons.Filled.Archive,
                title = if (selectedTab == 0) "No profile posts" else "No archived posts visible",
                subtitle = if (selectedTab == 0) {
                    "Public stories pinned to this user's Telegram profile appear here."
                } else {
                    "Archived stories are private unless you are viewing your own account."
                }
            )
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
private fun PeerTabChip(
    label: String,
    selected: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        color = if (selected) ext.cyanAccent.copy(alpha = 0.16f) else ext.cardSurface,
        border = BorderStroke(1.dp, if (selected) ext.cyanAccent else ext.cardBorder)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) ext.cyanAccent else ext.subtleText,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EmptyPeerTabCard(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    val ext = LocalBlackExtendedColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = ext.cardSurface,
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = ext.subtleText, modifier = Modifier.size(24.dp))
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ext.subtleText, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun AddOrEditContactDialog(
    title: String = "Add Contact",
    requirePhoneOrUsername: Boolean = false,
    initialFirstName: String = "",
    initialLastName: String = "",
    initialPhoneOrUsername: String = "",
    confirmLabel: String = "Add Contact",
    onConfirm: (phoneOrUsername: String, firstName: String, lastName: String) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val onAccent = if (ext.isDark) Color(0xFF05070A) else Color.White
    var phoneOrUsername by remember(initialPhoneOrUsername) { mutableStateOf(initialPhoneOrUsername) }
    var firstName by remember(initialFirstName) { mutableStateOf(initialFirstName) }
    var lastName by remember(initialLastName) { mutableStateOf(initialLastName) }

    val canSave = firstName.isNotBlank() && (!requirePhoneOrUsername || phoneOrUsername.isNotBlank())

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.elevatedSurface,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (requirePhoneOrUsername) {
                    OutlinedTextField(
                        value = phoneOrUsername,
                        onValueChange = { phoneOrUsername = it },
                        label = { Text("Phone (+880...) or @username") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_contact_identifier_input")
                    )
                }
                OutlinedTextField(
                    value = firstName,
                    onValueChange = { firstName = it },
                    label = { Text("First Name (Required)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_contact_first_input")
                )
                OutlinedTextField(
                    value = lastName,
                    onValueChange = { lastName = it },
                    label = { Text("Last Name (Optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_contact_last_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(phoneOrUsername.trim(), firstName.trim(), lastName.trim()) },
                enabled = canSave,
                colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent, contentColor = onAccent),
                modifier = Modifier.testTag("add_contact_confirm_btn")
            ) {
                Text(confirmLabel, fontWeight = FontWeight.Bold)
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
private fun PeerActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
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
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PeerInfoLine(
    value: String,
    label: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    trailingIcon: ImageVector? = null,
    onClick: (() -> Unit)? = null
) {
    val ext = LocalBlackExtendedColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(text = value, style = MaterialTheme.typography.bodyMedium, color = valueColor)
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = ext.subtleText)
        }
        if (trailingIcon != null) {
            Icon(
                imageVector = trailingIcon,
                contentDescription = label,
                tint = ext.subtleText,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun PeerBioLine(
    bio: String,
    label: String = "Bio",
    linkColor: Color,
    onLinkClick: (String) -> Unit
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
            Regex("""(https?://[^\s]+|t\.me/[A-Za-z0-9_+./-]+|@[A-Za-z0-9_]{3,})""")
                .findAll(bio)
                .forEachIndexed { idx, match ->
                    val target = match.value
                    addLink(
                        LinkAnnotation.Clickable(
                            tag = "peer_bio_link_$idx",
                            styles = linkStyle,
                            linkInteractionListener = { onLinkClick(target) }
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
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(text = annotated, style = MaterialTheme.typography.bodyMedium.copy(color = baseColor))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = ext.subtleText)
    }
}

private fun formatBotMonthlyUsers(count: Int): String {
    return when {
        count >= 1_000_000 -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
        count >= 1_000 -> String.format(Locale.US, "%.1fK", count / 1_000.0)
        else -> count.toString()
    }
}
