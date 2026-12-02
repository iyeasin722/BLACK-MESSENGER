package com.example.ui.chatdetail

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.model.AttachmentKind
import com.example.core.model.ChatMessage
import com.example.core.model.ChatSummary
import com.example.core.model.MessageDeliveryStatus
import com.example.core.model.SystemMode
import com.example.ui.theme.LocalBlackExtendedColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * Original BLACK CONVERSATIONS Transmission Block —
 * Incoming blocks carry an asymmetric top-left node & left engine bar;
 * Outgoing blocks carry an asymmetric top-right node & cyan-tinted graphite border.
 */
@Composable
internal fun MessageBubble(
    message: ChatMessage,
    modeAccent: Color,
    isPlayingAudio: Boolean,
    onToggleAudio: () -> Unit,
    onReply: () -> Unit,
    onForward: (() -> Unit)? = null,
    onDownloadAttachment: () -> Unit = {},
    onCancelTransfer: () -> Unit = {}
) {
    val ext = LocalBlackExtendedColors.current
    val alignment = if (message.isOutgoing) Alignment.End else Alignment.Start
    val bubbleColor = if (message.isOutgoing) ext.outgoingBubble else ext.incomingBubble
    val borderStroke = if (message.isOutgoing) {
        BorderStroke(1.dp, ext.outgoingBorder)
    } else {
        BorderStroke(1.dp, ext.cardBorder)
    }
    val primaryTextColor = MaterialTheme.colorScheme.onSurface
    val metaColor = if (message.isOutgoing) modeAccent.copy(alpha = 0.85f) else ext.subtleText

    var contextMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        Box {
            Surface(
                modifier = Modifier
                    .widthIn(min = 104.dp, max = 316.dp)
                    .clickable { contextMenuExpanded = true },
                shape = RoundedCornerShape(
                    topStart = if (message.isOutgoing) 18.dp else 4.dp,
                    topEnd = if (message.isOutgoing) 4.dp else 18.dp,
                    bottomStart = 18.dp,
                    bottomEnd = 18.dp
                ),
                color = bubbleColor,
                border = borderStroke,
                shadowElevation = if (ext.isDark) 0.dp else 1.dp
            ) {
                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                    if (!message.isOutgoing) {
                        Box(
                            modifier = Modifier
                                .width(2.5.dp)
                                .height(22.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(modeAccent)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (!message.isOutgoing) {
                            Text(
                                text = message.senderName,
                                style = MaterialTheme.typography.labelLarge,
                                color = modeAccent,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (!message.forwardFromLabel.isNullOrBlank()) {
                            Text(
                                text = "RELAY // ${message.forwardFromLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = modeAccent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (message.replyToSender != null && message.replyToSnippet != null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ext.voidBackground.copy(alpha = if (ext.isDark) 0.45f else 0.7f),
                                border = BorderStroke(1.dp, modeAccent.copy(alpha = 0.25f))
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
                                            .background(modeAccent)
                                    )
                                    Column {
                                        Text(
                                            text = message.replyToSender,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = modeAccent,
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
                                modeAccent = modeAccent,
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

                        Row(
                            modifier = Modifier.align(Alignment.End),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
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
                DropdownMenuItem(
                    text = { Text("Reply") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null) },
                    onClick = {
                        contextMenuExpanded = false
                        onReply()
                    }
                )
                if (onForward != null) {
                    DropdownMenuItem(
                        text = { Text("Forward") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null) },
                        onClick = {
                            contextMenuExpanded = false
                            onForward()
                        },
                        modifier = Modifier.testTag("forward_message_btn_${message.id}")
                    )
                }
            }
        }
    }
}

@Composable
private fun AttachmentPreviewCard(
    message: ChatMessage,
    modeAccent: Color,
    isPlayingAudio: Boolean,
    onToggleAudio: () -> Unit,
    onDownloadAttachment: () -> Unit,
    onCancelTransfer: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val name = message.attachmentName ?: "attachment"
    val kind = message.attachmentKind ?: AttachmentKind.DOCUMENT
    val sizeBytes = message.attachmentSizeBytes
    val sizeLabel = sizeBytes?.let { formatBytes(it) } ?: ""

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
                    when {
                        localBitmap != null -> {
                            Image(
                                bitmap = localBitmap!!,
                                contentDescription = "Photo $name",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                            )
                        }
                        message.isPreviewData -> {
                            Image(
                                painter = painterResource(id = R.drawable.img_hero_network),
                                contentDescription = "Demo photo preview $name",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(132.dp)
                            )
                        }
                        else -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(100.dp)
                                    .background(modeAccent.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Image,
                                    contentDescription = "Remote photo",
                                    tint = modeAccent,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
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
                            .background(modeAccent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Videocam, contentDescription = "Video", tint = modeAccent, modifier = Modifier.size(20.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = if (message.isPreviewData) "Video Preview · $sizeLabel" else "Video · $sizeLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.subtleText
                        )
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
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(modeAccent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlayingAudio) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlayingAudio) "Pause audio" else "Play audio",
                            tint = if (ext.isDark) Color(0xFF05070A) else Color.White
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
                                                if (isPlayingAudio && idx < 7) modeAccent else modeAccent.copy(alpha = 0.42f)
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
                                Icon(Icons.Filled.AudioFile, contentDescription = null, tint = modeAccent, modifier = Modifier.size(14.dp))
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
                            .background(modeAccent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Description, contentDescription = "Document", tint = modeAccent, modifier = Modifier.size(20.dp))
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

        if (!message.isPreviewData && message.mode == SystemMode.TELEGRAM && message.tdFileId != null) {
            if (isTransferActive) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                    color = modeAccent,
                    trackColor = ext.divider
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val label = if (message.isUploading) "Uploading" else "Downloading"
                    val transferredText = message.transferredBytes?.let { formatBytes(it) } ?: "0 KB"
                    Text(
                        text = "$label · $transferredText / ${sizeLabel.ifBlank { "?" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = modeAccent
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
                    border = BorderStroke(1.dp, modeAccent.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp), tint = modeAccent)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Download (${sizeLabel.ifBlank { "File" }})", color = modeAccent)
                }
            } else if (!message.localFilePath.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = ext.success, modifier = Modifier.size(14.dp))
                    Text(
                        text = "Saved locally via TDLib",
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
        title = { Text("Relay Signal To...") },
        text = {
            if (targets.isEmpty()) {
                Text(
                    "No other loaded Telegram chats available to forward to. Refresh your Telegram chat list first.",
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

private fun formatBytes(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb)
    else String.format(Locale.US, "%.0f KB", bytes / 1024.0)
}
