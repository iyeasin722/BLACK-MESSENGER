package com.example.ui.chatdetail

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonRemove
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.BlackMonogramTile
import com.example.core.designsystem.HonestStatusChip
import com.example.tdlib.TdLibPeerProfile
import com.example.ui.theme.LocalBlackExtendedColors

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
    onDismiss: () -> Unit,
    onMessageClick: (() -> Unit)? = null,
    onAddOrEditContact: ((firstName: String, lastName: String) -> Unit)? = null,
    onRemoveContact: (() -> Unit)? = null,
    onToggleBlock: (() -> Unit)? = null,
    onToggleMute: (() -> Unit)? = null,
    onStartSecretChat: (() -> Unit)? = null,
    onLinkClick: (String) -> Unit = {}
) {
    val ext = LocalBlackExtendedColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val onAccent = if (ext.isDark) Color(0xFF05070A) else Color.White

    var showContactNameDialog by remember { mutableStateOf(false) }
    var showRemoveConfirm by remember { mutableStateOf(false) }
    var showBlockConfirm by remember { mutableStateOf(false) }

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
            } else {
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
                            if (profile?.isBot == true) {
                                HonestStatusChip(label = "BOT", accentColor = ext.telegramAccent)
                            }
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
                                val intent = when {
                                    phoneDigits.isNotEmpty() -> Intent(Intent.ACTION_DIAL, Uri.parse("tel:+$phoneDigits"))
                                    else -> Intent(Intent.ACTION_VIEW, Uri.parse("tg://resolve?domain=$cleanUsername"))
                                }
                                runCatching {
                                    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }.onFailure {
                                    Toast.makeText(context, "No calling or Telegram app found.", Toast.LENGTH_SHORT).show()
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

                    if (profile != null && !profile.isBot) {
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

                // Info Card (Mobile, Username, Bio, Birthday, Groups in Common)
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
                                PeerInfoLine(
                                    value = "@$uname",
                                    label = "Username · Tap to copy link",
                                    valueColor = ext.cyanAccent,
                                    onClick = {
                                        clipboard.setText(AnnotatedString("https://t.me/$uname"))
                                        Toast.makeText(context, "Copied https://t.me/$uname", Toast.LENGTH_SHORT).show()
                                    }
                                )
                                HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                            }

                            val bioText = profile.bio.ifBlank { profile.botDescription.orEmpty() }
                            if (bioText.isNotBlank()) {
                                PeerBioLine(
                                    bio = bioText,
                                    linkColor = ext.cyanAccent,
                                    onLinkClick = { target ->
                                        if (target.startsWith("http") || target.startsWith("t.me/") || target.startsWith("@")) {
                                            onLinkClick(target)
                                        }
                                    }
                                )
                                HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                            }

                            if (!profile.birthdateLabel.isNullOrBlank()) {
                                PeerInfoLine(
                                    value = profile.birthdateLabel,
                                    label = "Birthday"
                                )
                                HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                            }

                            PeerInfoLine(
                                value = if (profile.groupInCommonCount > 0) {
                                    "${profile.groupInCommonCount} groups in common"
                                } else {
                                    "Telegram ID #${profile.userId}"
                                },
                                label = if (profile.groupInCommonCount > 0) "Shared Chats" else "User Identifier"
                            )
                        }
                    }
                }

                // Contact edit / Secret chat / Block footer actions
                if (profile != null && profile.isContact && !profile.isBot && onAddOrEditContact != null) {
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

                if (canStartSecretChat && profile?.isBot != true && onStartSecretChat != null) {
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
        AlertDialog(
            onDismissRequest = { showBlockConfirm = false },
            containerColor = ext.elevatedSurface,
            title = { Text("Block ${profile?.displayName ?: fallbackName}?") },
            text = { Text("Blocked users cannot send you messages or call you on Telegram.") },
            confirmButton = {
                Button(
                    onClick = {
                        showBlockConfirm = false
                        onToggleBlock()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.danger, contentColor = Color.White),
                    modifier = Modifier.testTag("peer_profile_confirm_block_btn")
                ) {
                    Text("Block")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockConfirm = false }) {
                    Text("Cancel", color = ext.subtleText)
                }
            }
        )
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
    onClick: (() -> Unit)? = null
) {
    val ext = LocalBlackExtendedColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(text = value, style = MaterialTheme.typography.bodyMedium, color = valueColor)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = ext.subtleText)
    }
}

@Composable
private fun PeerBioLine(
    bio: String,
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
        Text(text = "Bio", style = MaterialTheme.typography.labelSmall, color = ext.subtleText)
    }
}
