package com.example.ui.chatdetail

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.AttachmentKind
import com.example.core.model.ChatMessage
import com.example.core.model.ChatSummary
import com.example.core.model.MessageDeliveryStatus
import com.example.tdlib.TdLibAdminAction
import com.example.tdlib.TdLibChatGroupInfo
import com.example.tdlib.formatByteSize
import com.example.ui.theme.LocalBlackExtendedColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private val QUICK_REACTIONS = listOf("👍", "❤️", "🔥", "😂", "🎉", "😢")

@Composable
internal fun MessageBubble(
    message: ChatMessage,
    accent: Color,
    isPlayingAudio: Boolean,
    onToggleAudio: () -> Unit,
    onReply: () -> Unit,
    onForward: () -> Unit,
    onEdit: (() -> Unit)?,
    onDelete: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleReaction: (String) -> Unit,
    onDownloadAttachment: () -> Unit = {},
    onCancelTransfer: () -> Unit = {}
) {
    val ext = LocalBlackExtendedColors.current
    val alignment = if (message.isOutgoing) Alignment.End else Alignment.Start
    val bubbleColor = if (message.isOutgoing) ext.outgoingBubble else ext.incomingBubble
    val primaryTextColor = MaterialTheme.colorScheme.onSurface
    val metaColor = if (message.isOutgoing) accent.copy(alpha = 0.85f) else ext.subtleText

    var contextMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        Box {
            Surface(
                modifier = Modifier
                    .widthIn(min = 104.dp, max = 320.dp)
                    .clickable { contextMenuExpanded = true },
                shape = RoundedCornerShape(
                    topStart = 18.dp,
                    topEnd = 18.dp,
                    bottomStart = if (message.isOutgoing) 18.dp else 4.dp,
                    bottomEnd = if (message.isOutgoing) 4.dp else 18.dp
                ),
                color = bubbleColor,
                shadowElevation = if (ext.isDark) 0.dp else 1.5.dp
            ) {
                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (!message.isOutgoing) {
                            Text(
                                text = message.senderName,
                                style = MaterialTheme.typography.labelLarge,
                                color = accent,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (!message.forwardFromLabel.isNullOrBlank()) {
                            Text(
                                text = "Forwarded from ${message.forwardFromLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (message.replyToSender != null && message.replyToSnippet != null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ext.voidBackground.copy(alpha = if (ext.isDark) 0.45f else 0.7f),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.25f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(2.5.dp)
                                            .height(26.dp)
                                            .background(accent)
                                    )
                                    Column {
                                        Text(
                                            text = message.replyToSender,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = accent,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = message.replyToSnippet,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ext.subtleText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        if (message.attachmentName != null) {
                            AttachmentPreviewCard(
                                message = message,
                                accent = accent,
                                isPlayingAudio = isPlayingAudio,
                                onToggleAudio = onToggleAudio,
                                onDownloadAttachment = onDownloadAttachment,
                                onCancelTransfer = onCancelTransfer
                            )
                        }

                        if (message.text.isNotBlank()) {
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = primaryTextColor,
                                lineHeight = 20.sp
                            )
                        }

                        if (message.reactions.isNotEmpty()) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                message.reactions.forEach { reaction ->
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onToggleReaction(reaction.emoji) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (reaction.isChosen) accent.copy(alpha = 0.20f) else ext.elevatedSurface,
                                        border = BorderStroke(
                                            1.dp,
                                            if (reaction.isChosen) accent else ext.cardBorder
                                        )
                                    ) {
                                        Text(
                                            text = "${reaction.emoji} ${reaction.count}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (reaction.isChosen) accent else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.align(Alignment.End),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (message.isPinned) {
                                Icon(
                                    imageVector = Icons.Filled.PushPin,
                                    contentDescription = "Pinned",
                                    tint = accent,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            if (message.isEdited) {
                                Text(
                                    text = "edited",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = metaColor
                                )
                            }
                            Text(
                                text = message.timestampLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = metaColor
                            )
                            if (message.isOutgoing) {
                                val statusIcon = when (message.deliveryStatus) {
                                    MessageDeliveryStatus.READ, MessageDeliveryStatus.DELIVERED -> Icons.Filled.DoneAll
                                    MessageDeliveryStatus.SENT -> Icons.Filled.Done
                                    else -> Icons.Filled.Schedule
                                }
                                val statusTint = when (message.deliveryStatus) {
                                    MessageDeliveryStatus.READ -> ext.cyanAccent
                                    MessageDeliveryStatus.FAILED -> ext.danger
                                    else -> metaColor
                                }
                                Icon(
                                    imageVector = statusIcon,
                                    contentDescription = message.deliveryStatus.name,
                                    tint = statusTint,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            DropdownMenu(
                expanded = contextMenuExpanded,
                onDismissRequest = { contextMenuExpanded = false }
            ) {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QUICK_REACTIONS.forEach { emoji ->
                        Text(
                            text = emoji,
                            fontSize = 18.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    contextMenuExpanded = false
                                    onToggleReaction(emoji)
                                }
                                .padding(4.dp)
                        )
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                DropdownMenuItem(
                    text = { Text("Reply") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null) },
                    onClick = {
                        contextMenuExpanded = false
                        onReply()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Forward") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null) },
                    onClick = {
                        contextMenuExpanded = false
                        onForward()
                    },
                    modifier = Modifier.testTag("forward_message_btn_${message.id}")
                )
                if (onEdit != null) {
                    DropdownMenuItem(
                        text = { Text("Edit Message") },
                        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                        onClick = {
                            contextMenuExpanded = false
                            onEdit()
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text(if (message.isPinned) "Unpin" else "Pin Message") },
                    leadingIcon = { Icon(Icons.Filled.PushPin, contentDescription = null) },
                    onClick = {
                        contextMenuExpanded = false
                        onTogglePin()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Delete", color = ext.danger) },
                    leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, tint = ext.danger) },
                    onClick = {
                        contextMenuExpanded = false
                        onDelete()
                    }
                )
            }
        }
    }
}

@Composable
private fun AttachmentPreviewCard(
    message: ChatMessage,
    accent: Color,
    isPlayingAudio: Boolean,
    onToggleAudio: () -> Unit,
    onDownloadAttachment: () -> Unit,
    onCancelTransfer: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val name = message.attachmentName ?: "attachment"
    val kind = message.attachmentKind ?: AttachmentKind.DOCUMENT
    val sizeBytes = message.attachmentSizeBytes
    val sizeLabel = sizeBytes?.let { formatByteSize(it) } ?: ""

    val localBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = message.localFilePath,
        key2 = kind
    ) {
        val path = message.localFilePath
        value = if (kind == AttachmentKind.IMAGE && !path.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(path)
                    if (file.exists()) {
                        val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                        BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
                    } else null
                }.getOrNull()
            }
        } else null
    }

    val isTransferActive = message.isDownloading || message.isUploading
    val progress = if (sizeBytes != null && sizeBytes > 0L && message.transferredBytes != null) {
        (message.transferredBytes.toFloat() / sizeBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        when (kind) {
            AttachmentKind.IMAGE -> {
                Column(modifier = Modifier.clip(RoundedCornerShape(12.dp))) {
                    if (localBitmap != null) {
                        Image(
                            bitmap = localBitmap!!,
                            contentDescription = "Photo $name",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .background(accent.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Image,
                                contentDescription = "Telegram photo",
                                tint = accent,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                    if (sizeLabel.isNotBlank()) {
                        Text(
                            text = "$name · $sizeLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.subtleText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }

            AttachmentKind.VIDEO -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Videocam, contentDescription = "Video", tint = accent, modifier = Modifier.size(20.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Video · $sizeLabel", style = MaterialTheme.typography.labelSmall, color = ext.subtleText)
                    }
                }
            }

            AttachmentKind.VOICE, AttachmentKind.AUDIO -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleAudio() }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlayingAudio) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlayingAudio) "Pause audio" else "Play audio",
                            tint = if (ext.isDark) Color(0xFF061018) else Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (kind == AttachmentKind.VOICE) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val bars = listOf(8, 16, 12, 20, 10, 18, 14, 9, 17, 11, 15, 8, 13, 9)
                                bars.forEachIndexed { idx, h ->
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height(h.dp)
                                            .clip(RoundedCornerShape(1.5.dp))
                                            .background(
                                                if (isPlayingAudio && idx < 7) accent else accent.copy(alpha = 0.42f)
                                            )
                                    )
                                }
                            }
                            Text(
                                text = "0:${String.format(Locale.US, "%02d", message.voiceDurationSec ?: 10)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.subtleText
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Filled.AudioFile, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                                Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text("Audio · $sizeLabel", style = MaterialTheme.typography.labelSmall, color = ext.subtleText)
                        }
                    }
                }
            }

            AttachmentKind.DOCUMENT -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Description, contentDescription = "Document", tint = accent, modifier = Modifier.size(20.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (sizeLabel.isNotBlank()) {
                            Text(sizeLabel, style = MaterialTheme.typography.labelSmall, color = ext.subtleText)
                        }
                    }
                }
            }
        }

        if (message.tdFileId != null) {
            if (isTransferActive) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                    color = accent,
                    trackColor = ext.divider
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val label = if (message.isUploading) "Uploading" else "Downloading"
                    val transferredText = message.transferredBytes?.let { formatByteSize(it) } ?: "0 B"
                    Text(
                        text = "$label · $transferredText / ${sizeLabel.ifBlank { "?" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                    TextButton(onClick = onCancelTransfer) {
                        Icon(Icons.Filled.Cancel, contentDescription = null, modifier = Modifier.size(14.dp), tint = ext.danger)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cancel", color = ext.danger)
                    }
                }
            } else if (!message.isDownloaded) {
                OutlinedButton(
                    onClick = onDownloadAttachment,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp), tint = accent)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Download (${sizeLabel.ifBlank { "File" }})", color = accent)
                }
            } else if (!message.localFilePath.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = ext.success, modifier = Modifier.size(14.dp))
                    Text(
                        text = "Downloaded locally via TDLib",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.success
                    )
                }
            }
        }
    }
}

@Composable
internal fun ForwardMessageDialog(
    targets: List<ChatSummary>,
    onSelectTarget: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ext.elevatedSurface,
        title = { Text("Forward To Telegram Chat") },
        text = {
            if (targets.isEmpty()) {
                Text(
                    "No other loaded Telegram chats available to forward to.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.subtleText
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                ) {
                    items(targets, key = { it.id }) { target ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    target.id.toLongOrNull()?.let(onSelectTarget)
                                }
                        ) {
                            Column(modifier = Modifier.padding(vertical = 10.dp)) {
                                Text(target.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(target.chatType.label, style = MaterialTheme.typography.labelSmall, color = ext.cyanAccent)
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = ext.divider)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = ext.cyanAccent) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GroupInfoBottomSheet(
    groupInfo: TdLibChatGroupInfo?,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onUpdateInfo: (title: String, description: String) -> Unit,
    onAdminAction: (userId: Long, action: TdLibAdminAction) -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val onAccent = if (ext.isDark) Color(0xFF05070A) else Color.White
    var editingInfo by remember(groupInfo) { mutableStateOf(false) }
    var titleInput by remember(groupInfo) { mutableStateOf(groupInfo?.title.orEmpty()) }
    var descInput by remember(groupInfo) { mutableStateOf(groupInfo?.description.orEmpty()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ext.elevatedSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isLoading && groupInfo == null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(color = ext.cyanAccent)
                }
            } else if (groupInfo == null) {
                Text("Group details unavailable.", color = ext.subtleText)
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(groupInfo.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${if (groupInfo.isChannel) "Channel" else "Group"} · ${groupInfo.memberCount} members",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.cyanAccent
                        )
                    }
                    if (groupInfo.canChangeInfo) {
                        TextButton(onClick = { editingInfo = !editingInfo }) {
                            Text(if (editingInfo) "Cancel" else "Edit Info", color = ext.cyanAccent)
                        }
                    }
                }

                if (editingInfo) {
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = descInput,
                        onValueChange = { descInput = it },
                        label = { Text("Description") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onUpdateInfo(titleInput, descInput)
                            editingInfo = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent, contentColor = onAccent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Changes", fontWeight = FontWeight.Bold)
                    }
                } else {
                    if (groupInfo.description.isNotBlank()) {
                        Text(groupInfo.description, style = MaterialTheme.typography.bodySmall, color = ext.subtleText)
                    }
                    if (!groupInfo.inviteLink.isNullOrBlank()) {
                        Text("Invite: ${groupInfo.inviteLink}", style = MaterialTheme.typography.labelSmall, color = ext.cyanAccent)
                    }
                }

                if (groupInfo.members.isNotEmpty()) {
                    HorizontalDivider(color = ext.divider)
                    Text("Members (${groupInfo.members.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    LazyColumn(modifier = Modifier.heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(groupInfo.members, key = { it.userId }) { member ->
                            var memberMenu by remember { mutableStateOf(false) }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ext.cardSurface,
                                border = BorderStroke(1.dp, ext.cardBorder)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(member.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = buildString {
                                                append(member.roleLabel)
                                                member.username?.let { append(" · @$it") }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (member.isAdmin || member.isCreator) ext.cyanAccent else ext.subtleText
                                        )
                                    }
                                    if (!member.isCreator && (groupInfo.canPromoteMembers || groupInfo.canRestrictMembers)) {
                                        Box {
                                            IconButton(onClick = { memberMenu = true }) {
                                                Icon(Icons.Filled.MoreVert, contentDescription = "Member actions", tint = ext.subtleText)
                                            }
                                            DropdownMenu(expanded = memberMenu, onDismissRequest = { memberMenu = false }) {
                                                if (groupInfo.canPromoteMembers) {
                                                    DropdownMenuItem(
                                                        text = { Text(if (member.isAdmin) "Demote to Member" else "Promote to Admin") },
                                                        onClick = {
                                                            memberMenu = false
                                                            onAdminAction(
                                                                member.userId,
                                                                if (member.isAdmin) TdLibAdminAction.DEMOTE_MEMBER else TdLibAdminAction.PROMOTE_ADMIN
                                                            )
                                                        }
                                                    )
                                                }
                                                if (groupInfo.canRestrictMembers) {
                                                    DropdownMenuItem(
                                                        text = { Text("Restrict Media") },
                                                        onClick = {
                                                            memberMenu = false
                                                            onAdminAction(member.userId, TdLibAdminAction.RESTRICT_MEDIA)
                                                        }
                                                    )
                                                    DropdownMenuItem(
                                                        text = { Text("Ban Member", color = ext.danger) },
                                                        onClick = {
                                                            memberMenu = false
                                                            onAdminAction(member.userId, TdLibAdminAction.BAN_USER)
                                                        }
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
            }
        }
    }
}
