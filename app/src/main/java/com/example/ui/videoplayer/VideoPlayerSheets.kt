package com.example.ui.videoplayer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.tdlib.formatByteSize
import com.example.videoplayer.BlackVideoItem
import com.example.videoplayer.VideoPlaybackSnapshot
import com.example.videoplayer.VideoPlayerMath
import com.example.videoplayer.VideoTrackUi
import java.util.Locale

internal val PlayerSurfaceBg = Color(0xFF050505)
internal val PlayerCardBg = Color(0xFF121212)
internal val PlayerCyan = Color(0xFF06B6D4)
internal val PlayerSubtle = Color(0xFF94A3B8)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SpeedSelectorSheet(
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = PlayerCardBg,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Playback Speed", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
            VideoPlayerMath.supportedSpeeds.chunked(4).forEach { rowSpeeds ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowSpeeds.forEach { spd ->
                        val selected = kotlin.math.abs(currentSpeed - spd) < 0.01f
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectSpeed(spd)
                                    onDismiss()
                                }
                                .testTag("player_speed_chip_${spd}x"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) PlayerCyan.copy(alpha = 0.22f) else PlayerSurfaceBg,
                            border = BorderStroke(1.dp, if (selected) PlayerCyan else Color.White.copy(alpha = 0.12f))
                        ) {
                            Text(
                                text = "${spd}x",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) PlayerCyan else Color.White,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TracksAndSubtitlesSheet(
    snapshot: VideoPlaybackSnapshot,
    onSelectAudio: (VideoTrackUi) -> Unit,
    onSelectEmbeddedSub: (VideoTrackUi?) -> Unit,
    onPickExternalSub: () -> Unit,
    onClearExternalSub: () -> Unit,
    onAdjustSubOffset: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = PlayerCardBg,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Audio & Subtitles", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)

            Text("Audio Tracks", style = MaterialTheme.typography.labelLarge, color = PlayerCyan, fontWeight = FontWeight.Bold)
            if (snapshot.audioTracks.isEmpty()) {
                Text("Default media audio track", style = MaterialTheme.typography.bodySmall, color = PlayerSubtle)
            } else {
                snapshot.audioTracks.forEach { tr ->
                    TrackOptionRow(
                        label = tr.label,
                        subtitle = tr.mimeType ?: tr.language,
                        selected = tr.isSelected,
                        onClick = { onSelectAudio(tr) },
                        testTag = "player_audio_track_${tr.id}"
                    )
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
            Text("Embedded Subtitles", style = MaterialTheme.typography.labelLarge, color = PlayerCyan, fontWeight = FontWeight.Bold)
            TrackOptionRow(
                label = "Subtitles Off",
                subtitle = "Disable embedded subtitle track",
                selected = snapshot.subtitleTracks.none { it.isSelected },
                onClick = { onSelectEmbeddedSub(null) },
                testTag = "player_sub_off"
            )
            snapshot.subtitleTracks.forEach { tr ->
                TrackOptionRow(
                    label = tr.label,
                    subtitle = tr.mimeType ?: tr.language,
                    selected = tr.isSelected,
                    onClick = { onSelectEmbeddedSub(tr) },
                    testTag = "player_sub_track_${tr.id}"
                )
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
            Text("External Subtitles (.srt / .vtt / .ass)", style = MaterialTheme.typography.labelLarge, color = PlayerCyan, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onPickExternalSub,
                    colors = ButtonDefaults.buttonColors(containerColor = PlayerCyan, contentColor = Color(0xFF050505)),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("player_pick_external_sub_btn")
                ) {
                    Icon(Icons.Filled.Subtitles, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Load Subtitle File", fontWeight = FontWeight.Bold)
                }
                if (!snapshot.externalSubtitleName.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = onClearExternalSub,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Clear", color = Color.White)
                    }
                }
            }
            if (!snapshot.externalSubtitleName.isNullOrBlank()) {
                Text(
                    text = "Loaded: ${snapshot.externalSubtitleName} (${snapshot.externalSubtitleCueCount} cues)",
                    style = MaterialTheme.typography.bodySmall,
                    color = PlayerCyan
                )
            }

            Text(
                text = String.format(Locale.US, "Subtitle Sync Offset: %+.2fs", snapshot.subtitleOffsetMs / 1000f),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(-500L to "-0.5s", -100L to "-0.1s", 100L to "+0.1s", 500L to "+0.5s").forEach { (delta, lbl) ->
                    OutlinedButton(
                        onClick = { onAdjustSubOffset(delta) },
                        border = BorderStroke(1.dp, PlayerCyan.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("player_sub_offset_$delta")
                    ) {
                        Text(lbl, color = Color.White, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            if (snapshot.subtitleOffsetMs != 0L) {
                TextButton(
                    onClick = { onAdjustSubOffset(-snapshot.subtitleOffsetMs) },
                    modifier = Modifier.testTag("player_sub_offset_reset")
                ) {
                    Text("Reset Offset to 0.00s", color = PlayerCyan)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun TrackOptionRow(
    label: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) PlayerCyan.copy(alpha = 0.14f) else PlayerSurfaceBg)
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Color.White, fontWeight = FontWeight.Medium)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = PlayerSubtle)
            }
        }
        if (selected) {
            Icon(Icons.Filled.Check, contentDescription = "Selected", tint = PlayerCyan)
        }
    }
}

@Composable
internal fun VideoDetailsDialog(
    video: BlackVideoItem,
    snapshot: VideoPlaybackSnapshot,
    onDismiss: () -> Unit
) {
    val resolvedW = if (snapshot.videoWidth > 0) snapshot.videoWidth else video.width
    val resolvedH = if (snapshot.videoHeight > 0) snapshot.videoHeight else video.height
    val resolvedDur = if (snapshot.durationMs > 0L) snapshot.durationMs else video.durationMs
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PlayerCardBg,
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = { Text("Video Details", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DetailLine("Title", video.title)
                DetailLine("Source", video.telegramChannelTitle ?: video.folderName)
                DetailLine("Duration", VideoPlayerMath.formatDuration(resolvedDur))
                DetailLine("Resolution", if (resolvedW > 0 && resolvedH > 0) "${resolvedW}x${resolvedH}" else "Unknown")
                DetailLine("Format", "${video.formatLabel} (${video.mimeType})")
                DetailLine("File Size", if (video.sizeBytes > 0L) formatByteSize(video.sizeBytes) else "Unknown")
                if (snapshot.videoCodecLabel.isNotBlank()) {
                    DetailLine("Video Codec", snapshot.videoCodecLabel)
                }
                if (snapshot.audioCodecLabel.isNotBlank()) {
                    DetailLine("Audio Codec", snapshot.audioCodecLabel)
                }
                if (snapshot.bitrateBps > 0) {
                    DetailLine("Bitrate", "${snapshot.bitrateBps / 1000} kbps")
                }
                DetailLine(
                    "Telegram Protection",
                    if (video.isProtectedContent) "Protected (no offline export)" else if (video.isOfflineSaved) "Saved Offline" else "Standard"
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = PlayerCyan)
            }
        }
    )
}

@Composable
private fun DetailLine(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = PlayerSubtle)
        Text(value, style = MaterialTheme.typography.bodySmall, color = Color.White)
    }
}
