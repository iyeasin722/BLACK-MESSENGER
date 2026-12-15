@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.example.ui.stories

import android.net.Uri
import android.view.ViewGroup
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.core.designsystem.BlackMonogramTile
import com.example.tdlib.ProfileStoryMediaKind
import com.example.tdlib.TdLibChatStoryCircleUi
import com.example.ui.theme.LocalBlackExtendedColors
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TelegramStoryViewerDialog(
    circle: TdLibChatStoryCircleUi,
    onStoryOpened: (chatId: Long, storyId: Int) -> Unit,
    onStoryClosed: (chatId: Long, storyId: Int) -> Unit,
    onOpenChat: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val context = LocalContext.current
    val stories = circle.stories
    if (stories.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    val initialIdx = remember(circle.chatId) {
        val unreadIdx = stories.indexOfFirst { it.storyId > circle.maxReadStoryId }
        if (unreadIdx >= 0) unreadIdx else 0
    }
    var currentIndex by remember(circle.chatId) { mutableIntStateOf(initialIdx.coerceIn(0, stories.lastIndex)) }
    val currentStory = stories[currentIndex.coerceIn(0, stories.lastIndex)]
    var isPaused by remember { mutableStateOf(false) }
    var progress by remember(currentStory.storyId) { mutableFloatStateOf(0f) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var playerError by remember(currentStory.storyId) { mutableStateOf<String?>(null) }
    var videoEndedSignal by remember(currentStory.storyId) { mutableIntStateOf(0) }
    var videoRetryToken by remember(currentStory.storyId) { mutableIntStateOf(0) }

    val videoFile = remember(currentStory.storyId, currentStory.videoLocalPath) {
        currentStory.videoLocalPath?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
    }
    val previewFile = remember(currentStory.storyId, currentStory.previewLocalPath) {
        currentStory.previewLocalPath?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
    }

    val storyExoPlayer = remember(circle.chatId) {
        ExoPlayer.Builder(context).build()
    }

    DisposableEffect(circle.chatId) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    videoEndedSignal++
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                playerError = error.localizedMessage ?: "Unable to play story video on this device."
            }
        }
        storyExoPlayer.addListener(listener)
        onDispose {
            storyExoPlayer.removeListener(listener)
            storyExoPlayer.release()
        }
    }

    DisposableEffect(currentStory.storyId) {
        onStoryOpened(circle.chatId, currentStory.storyId)
        onDispose {
            onStoryClosed(circle.chatId, currentStory.storyId)
        }
    }

    LaunchedEffect(currentStory.storyId, currentStory.mediaKind, videoFile?.absolutePath, videoRetryToken) {
        playerError = null
        if (currentStory.mediaKind == ProfileStoryMediaKind.VIDEO && videoFile != null) {
            progress = 0f
            storyExoPlayer.setMediaItem(MediaItem.fromUri(Uri.fromFile(videoFile)))
            storyExoPlayer.prepare()
            storyExoPlayer.playWhenReady = !isPaused
        } else {
            storyExoPlayer.stop()
            storyExoPlayer.clearMediaItems()
        }
    }

    LaunchedEffect(isPaused, currentStory.mediaKind, videoFile?.absolutePath) {
        if (currentStory.mediaKind == ProfileStoryMediaKind.VIDEO && videoFile != null) {
            storyExoPlayer.playWhenReady = !isPaused
        }
    }

    LaunchedEffect(videoEndedSignal) {
        if (videoEndedSignal > 0 && currentStory.mediaKind == ProfileStoryMediaKind.VIDEO && videoFile != null) {
            if (currentIndex < stories.lastIndex) {
                currentIndex++
                progress = 0f
            } else {
                onDismiss()
            }
        }
    }

    LaunchedEffect(
        currentStory.storyId,
        currentStory.mediaKind,
        currentStory.isUnsupported,
        videoFile?.absolutePath,
        previewFile?.absolutePath,
        playerError,
        isPaused
    ) {
        if (currentStory.isUnsupported || currentStory.mediaKind == ProfileStoryMediaKind.UNSUPPORTED) {
            return@LaunchedEffect
        }
        if (currentStory.mediaKind == ProfileStoryMediaKind.VIDEO) {
            // Do NOT start the 5-second photo countdown while a video story is still downloading or errored.
            if (videoFile == null || playerError != null) {
                return@LaunchedEffect
            }
            while (true) {
                val dur = storyExoPlayer.duration.takeIf { it > 0L }
                    ?: (currentStory.durationSec.coerceAtLeast(5) * 1000L)
                val pos = storyExoPlayer.currentPosition.coerceAtLeast(0L)
                progress = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                delay(80L)
            }
        } else {
            // Wait for photo story media to finish syncing before auto-advancing the 5-second viewer timer.
            if (previewFile == null) {
                return@LaunchedEffect
            }
            val totalDurationMs = (currentStory.durationSec.takeIf { it > 0 } ?: 5) * 1000L
            var elapsedMs = (progress * totalDurationMs).toLong()
            while (elapsedMs < totalDurationMs) {
                if (!isPaused) {
                    delay(50L)
                    elapsedMs += 50L
                    progress = (elapsedMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
                } else {
                    delay(80L)
                }
            }
            if (currentIndex < stories.lastIndex) {
                currentIndex++
                progress = 0f
            } else {
                onDismiss()
            }
        }
    }

    val dateLabel = remember(currentStory.dateSec) {
        if (currentStory.dateSec <= 0) "Active Story" else SimpleDateFormat("MMM d · HH:mm", Locale.getDefault()).format(Date(currentStory.dateSec.toLong() * 1000L))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .onSizeChanged { boxSize = it }
                .pointerInput(currentIndex, stories.size, boxSize) {
                    detectTapGestures(
                        onPress = {
                            isPaused = true
                            tryAwaitRelease()
                            isPaused = false
                        },
                        onTap = { offset ->
                            val w = boxSize.width.toFloat().coerceAtLeast(1f)
                            if (offset.x < w * 0.32f) {
                                if (currentIndex > 0) {
                                    currentIndex--
                                    progress = 0f
                                } else {
                                    progress = 0f
                                    if (currentStory.mediaKind == ProfileStoryMediaKind.VIDEO && videoFile != null) {
                                        storyExoPlayer.seekTo(0L)
                                    }
                                }
                            } else {
                                if (currentIndex < stories.lastIndex) {
                                    currentIndex++
                                    progress = 0f
                                } else {
                                    onDismiss()
                                }
                            }
                        }
                    )
                }
                .testTag("telegram_story_viewer_dialog")
        ) {
            if (currentStory.isUnsupported || currentStory.mediaKind == ProfileStoryMediaKind.UNSUPPORTED) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = ext.cyanAccent, modifier = Modifier.size(48.dp))
                    Text(
                        text = if (currentStory.isLive) "Live stories are not supported in-app yet" else "Unsupported story format or restricted access",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Tap the right side to continue or open the chat directly.",
                        color = Color.White.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            } else if (currentStory.mediaKind == ProfileStoryMediaKind.VIDEO && videoFile != null && playerError == null) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = storyExoPlayer
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("story_viewer_video_surface")
                )
            } else if (previewFile != null) {
                AsyncImage(
                    model = previewFile,
                    contentDescription = currentStory.caption.ifBlank { circle.title },
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("story_viewer_photo_image")
                )
                if (currentStory.mediaKind == ProfileStoryMediaKind.VIDEO) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 24.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Black.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, ext.cyanAccent.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (playerError != null) {
                                Text(
                                    text = playerError ?: "Playback error",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                                Button(
                                    onClick = { videoRetryToken++ },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ext.cyanAccent,
                                        contentColor = Color(0xFF050505)
                                    ),
                                    modifier = Modifier.testTag("story_video_retry_btn")
                                ) {
                                    Text("Retry Video", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                CircularProgressIndicator(color = ext.cyanAccent)
                                Text("Loading story video...", style = MaterialTheme.typography.labelMedium, color = Color.White)
                            }
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .testTag("story_viewer_syncing_state"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = ext.cyanAccent)
                    Text(
                        text = if (currentStory.mediaKind == ProfileStoryMediaKind.VIDEO) {
                            "Downloading story video from Telegram..."
                        } else {
                            "Syncing story media from Telegram..."
                        },
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            // Top Scrim, Segmented Progress Bars, and Author Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)))
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    stories.forEachIndexed { idx, _ ->
                        val frac = when {
                            idx < currentIndex -> 1f
                            idx == currentIndex -> progress
                            else -> 0f
                        }
                        LinearProgressIndicator(
                            progress = { frac },
                            color = ext.cyanAccent,
                            trackColor = Color.White.copy(alpha = 0.28f),
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BlackMonogramTile(name = circle.title, sizeDp = 38, photoPath = circle.avatarPath)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = circle.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.75f)
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("story_viewer_close_btn")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close story viewer", tint = Color.White)
                    }
                }
            }

            // Bottom Caption + Open Chat Shortcut
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter),
                color = Color.Black.copy(alpha = 0.62f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (currentStory.caption.isNotBlank()) {
                        Text(
                            text = currentStory.caption,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Story ${currentIndex + 1} / ${stories.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                        Button(
                            onClick = {
                                onDismiss()
                                onOpenChat(circle.chatId)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ext.cyanAccent,
                                contentColor = Color(0xFF050505)
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("story_viewer_open_chat_btn")
                        ) {
                            Text("Open Chat", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
