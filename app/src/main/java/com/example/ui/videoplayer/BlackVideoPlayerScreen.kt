@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.example.ui.videoplayer

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.tdlib.formatByteSize
import com.example.videoplayer.VideoPlaybackSnapshot
import com.example.videoplayer.VideoPlayerMath
import com.example.videoplayer.VideoResizeOption
import com.example.videoplayer.VideoTrackUi
import kotlinx.coroutines.delay

@Composable
fun BlackVideoPlayerScreen(
    player: ExoPlayer,
    snapshot: VideoPlaybackSnapshot,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onCycleResizeMode: () -> VideoResizeOption,
    onSelectAudioTrack: (VideoTrackUi) -> Unit,
    onSelectEmbeddedSub: (VideoTrackUi?) -> Unit,
    onAttachExternalSubtitle: (Uri) -> Unit,
    onClearExternalSubtitle: () -> Unit,
    onAdjustSubtitleOffset: (Long) -> Unit,
    onToggleBackgroundAudio: (Boolean) -> Unit,
    onToggleFavorite: () -> Unit,
    onStopIfNotBackground: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val view = LocalView.current
    val pipActions = LocalPipHostActions.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var isLandscape by remember { mutableStateOf(false) }
    var videoZoomScale by remember { mutableFloatStateOf(1f) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var gestureHudText by remember { mutableStateOf<String?>(null) }
    var gestureHudKind by remember { mutableStateOf("brightness") }
    var isSeekingBySwipe by remember { mutableStateOf(false) }
    var swipeSeekTargetMs by remember { mutableStateOf(0L) }
    val latestPositionMs by rememberUpdatedState(snapshot.positionMs)
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showTracksSheet by remember { mutableStateOf(false) }
    var showDetailsDialog by remember { mutableStateOf(false) }
    var currentBrightness by remember {
        mutableFloatStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it in 0.05f..1f } ?: 0.55f
        )
    }

    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onAttachExternalSubtitle(uri)
        }
    }

    fun restoreOrientationAndExit() {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        onStopIfNotBackground()
        onBack()
    }

    BackHandler {
        if (isLocked) {
            gestureHudKind = "lock"
            gestureHudText = "Screen locked — tap unlock"
        } else {
            restoreOrientationAndExit()
        }
    }

    LaunchedEffect(controlsVisible, snapshot.isPlaying, isLocked) {
        if (controlsVisible && snapshot.isPlaying && !isLocked) {
            delay(4_500L)
            controlsVisible = false
        }
    }

    LaunchedEffect(gestureHudText, isSeekingBySwipe) {
        if (gestureHudText != null && !isSeekingBySwipe) {
            delay(1_100L)
            gestureHudText = null
        }
    }

    DisposableEffect(activity, controlsVisible, pipActions.isInPipMode) {
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (!controlsVisible || pipActions.isInPipMode) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            val w = activity?.window
            if (w != null) {
                WindowCompat.getInsetsController(w, view).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    val activeVideo = snapshot.activeVideo

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { viewportSize = it }
            .pointerInput(isLocked, pipActions.isInPipMode) {
                if (pipActions.isInPipMode) return@pointerInput
                detectTapGestures(
                    onTap = { controlsVisible = !controlsVisible },
                    onDoubleTap = { pos ->
                        if (isLocked) {
                            gestureHudKind = "lock"
                            gestureHudText = "Locked"
                        } else if (pos.x < viewportSize.width / 2f) {
                            onSeekBy(-10_000L)
                            gestureHudKind = "rewind"
                            gestureHudText = "-10s"
                        } else {
                            onSeekBy(10_000L)
                            gestureHudKind = "forward"
                            gestureHudText = "+10s"
                        }
                    }
                )
            }
            .pointerInput(isLocked, pipActions.isInPipMode, viewportSize, snapshot.durationMs) {
                if (isLocked || pipActions.isInPipMode) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startX = down.position.x
                    val startY = down.position.y
                    val slop = viewConfiguration.touchSlop
                    var mode = 0 // 0 = undecided, 1 = vertical (brightness/volume), 2 = horizontal (seek)
                    var cancelledMultiTouch = false
                    var dragVolumeFraction = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() /
                        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                    var seekStartMs = latestPositionMs
                    var lastY = startY
                    var pendingSeekMs = seekStartMs

                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.changes.size > 1) {
                            cancelledMultiTouch = true
                            break
                        }
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (mode == 2 && !cancelledMultiTouch) {
                                onSeekTo(pendingSeekMs)
                            }
                            isSeekingBySwipe = false
                            break
                        }
                        val dx = change.position.x - startX
                        val dy = change.position.y - startY
                        if (mode == 0) {
                            if (kotlin.math.abs(dx) > slop && kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.2f) {
                                if (snapshot.durationMs > 0L) {
                                    mode = 2
                                    isSeekingBySwipe = true
                                    seekStartMs = latestPositionMs
                                    pendingSeekMs = seekStartMs
                                }
                            } else if (kotlin.math.abs(dy) > slop && kotlin.math.abs(dy) > kotlin.math.abs(dx) * 1.2f) {
                                mode = 1
                                lastY = change.position.y
                                dragVolumeFraction = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() /
                                    audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                            }
                        }
                        if (mode == 1) {
                            val width = viewportSize.width.toFloat().coerceAtLeast(1f)
                            val height = viewportSize.height.toFloat().coerceAtLeast(1f)
                            val stepY = change.position.y - lastY
                            lastY = change.position.y
                            val deltaFraction = (-stepY / height) * 1.4f
                            change.consume()
                            if (startX < width / 2f) {
                                val next = VideoPlayerMath.clampBrightness(currentBrightness + deltaFraction)
                                currentBrightness = next
                                activity?.window?.let { win ->
                                    val attrs = win.attributes
                                    attrs.screenBrightness = next
                                    win.attributes = attrs
                                }
                                gestureHudKind = "brightness"
                                gestureHudText = "Brightness ${(next * 100).toInt()}%"
                            } else {
                                val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                dragVolumeFraction = VideoPlayerMath.clampVolumeFraction(dragVolumeFraction + deltaFraction)
                                val targetIdx = kotlin.math.round(dragVolumeFraction * maxVol).toInt().coerceIn(0, maxVol)
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetIdx, 0)
                                gestureHudKind = "volume"
                                gestureHudText = "Volume ${(dragVolumeFraction * 100).toInt()}%"
                            }
                        } else if (mode == 2) {
                            val width = viewportSize.width.toFloat().coerceAtLeast(1f)
                            // Full-width horizontal swipe maps to +/- 90s (scaled down for short clips).
                            val maxSpanMs = (snapshot.durationMs / 2L).coerceIn(15_000L, 90_000L)
                            val deltaMs = ((dx / width) * maxSpanMs).toLong()
                            pendingSeekMs = VideoPlayerMath.computeSeekTarget(seekStartMs, deltaMs, snapshot.durationMs)
                            swipeSeekTargetMs = pendingSeekMs
                            val sign = if (deltaMs >= 0L) "+" else "-"
                            val deltaLabel = "$sign${VideoPlayerMath.formatDuration(kotlin.math.abs(deltaMs))}"
                            gestureHudKind = if (deltaMs >= 0L) "forward" else "rewind"
                            gestureHudText = "${VideoPlayerMath.formatDuration(pendingSeekMs)} ($deltaLabel)"
                            change.consume()
                        }
                    }
                    if (isSeekingBySwipe) {
                        isSeekingBySwipe = false
                    }
                }
            }
            .pointerInput(isLocked, pipActions.isInPipMode) {
                if (isLocked || pipActions.isInPipMode) return@pointerInput
                detectTransformGestures { _, _, zoom, _ ->
                    if (kotlin.math.abs(zoom - 1f) > 0.01f) {
                        val nextScale = VideoPlayerMath.clampZoomScale(videoZoomScale * zoom)
                        videoZoomScale = nextScale
                        gestureHudKind = "zoom"
                        gestureHudText = String.format(java.util.Locale.US, "Zoom %.1fx", nextScale)
                    }
                }
            }
            .testTag("black_video_player_surface"),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.foundation.layout.BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val targetAspect = when (snapshot.resizeMode) {
                VideoResizeOption.RATIO_16_9 -> 16f / 9f
                VideoResizeOption.RATIO_4_3 -> 4f / 3f
                else -> null
            }
            val playerFrameModifier = if (targetAspect != null && maxHeight > 0.dp) {
                val containerAspect = maxWidth / maxHeight
                if (containerAspect > targetAspect) {
                    Modifier.size(width = maxHeight * targetAspect, height = maxHeight)
                } else {
                    Modifier.size(width = maxWidth, height = maxWidth / targetAspect)
                }
            } else {
                Modifier.fillMaxSize()
            }
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        this.player = player
                        useController = false
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { pv ->
                    if (pv.player !== player) pv.player = player
                    pv.resizeMode = when (snapshot.resizeMode) {
                        VideoResizeOption.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                        VideoResizeOption.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        VideoResizeOption.FILL,
                        VideoResizeOption.RATIO_16_9,
                        VideoResizeOption.RATIO_4_3 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    }
                },
                modifier = playerFrameModifier
                    .graphicsLayer {
                        scaleX = videoZoomScale
                        scaleY = videoZoomScale
                    }
            )
        }

        if (snapshot.isBuffering && !pipActions.isInPipMode) {
            CircularProgressIndicator(
                color = PlayerCyan,
                modifier = Modifier.testTag("player_buffering_indicator")
            )
        }

        if (snapshot.errorMessage != null && !pipActions.isInPipMode) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = PlayerCardBg.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, Color(0xFFEF4444)),
                modifier = Modifier.padding(24.dp)
            ) {
                Text(
                    text = snapshot.errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(18.dp)
                )
            }
        }

        if (gestureHudText != null && !pipActions.isInPipMode) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.Black.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, PlayerCyan.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val hudIcon = when (gestureHudKind) {
                        "volume" -> Icons.AutoMirrored.Filled.VolumeUp
                        "zoom" -> Icons.Filled.ZoomIn
                        "forward" -> Icons.Filled.FastForward
                        "rewind" -> Icons.Filled.FastRewind
                        "lock" -> Icons.Filled.Lock
                        else -> Icons.Filled.BrightnessHigh
                    }
                    Icon(hudIcon, contentDescription = null, tint = PlayerCyan, modifier = Modifier.size(18.dp))
                    Text(gestureHudText ?: "", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (snapshot.activeSubtitleTexts.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (controlsVisible && !isLocked && !pipActions.isInPipMode) 168.dp else 28.dp, start = 20.dp, end = 20.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.68f)
                ) {
                    Text(
                        text = snapshot.activeSubtitleTexts.joinToString("\n"),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        if (!pipActions.isInPipMode) {
            if (isLocked) {
                if (controlsVisible) {
                    Surface(
                        shape = CircleShape,
                        color = PlayerCardBg.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, PlayerCyan),
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 18.dp)
                    ) {
                        IconButton(
                            onClick = { isLocked = false },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("player_unlock_btn")
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = "Unlock screen", tint = PlayerCyan)
                        }
                    }
                }
            } else {
                AnimatedVisibility(
                    visible = controlsVisible,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Top bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.82f), Color.Transparent)))
                                .statusBarsPadding()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = ::restoreOrientationAndExit,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("player_back_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeVideo?.title ?: "BLACK VIDEO PLAYER",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = activeVideo?.telegramChannelTitle ?: activeVideo?.folderName ?: "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PlayerCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = onToggleFavorite,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("player_favorite_btn")
                            ) {
                                Icon(
                                    imageVector = if (activeVideo?.isFavorite == true) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                    contentDescription = "Favorite",
                                    tint = if (activeVideo?.isFavorite == true) PlayerCyan else Color.White
                                )
                            }
                            IconButton(
                                onClick = {
                                    val next = !snapshot.isBackgroundAudioMode
                                    onToggleBackgroundAudio(next)
                                    Toast.makeText(
                                        context,
                                        if (next) "Background audio mode enabled" else "Background audio mode disabled",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("player_bg_audio_btn")
                            ) {
                                Icon(
                                    Icons.Filled.Headphones,
                                    contentDescription = "Background audio playback",
                                    tint = if (snapshot.isBackgroundAudioMode) PlayerCyan else Color.White
                                )
                            }
                            IconButton(
                                onClick = {
                                    val entered = pipActions.enterPip(snapshot.videoWidth, snapshot.videoHeight)
                                    if (!entered) {
                                        Toast.makeText(context, "Picture-in-Picture unavailable on this device.", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("player_pip_btn")
                            ) {
                                Icon(Icons.Filled.PictureInPictureAlt, contentDescription = "Picture in Picture", tint = Color.White)
                            }
                            IconButton(
                                onClick = { showDetailsDialog = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("player_details_btn")
                            ) {
                                Icon(Icons.Filled.Info, contentDescription = "Video details", tint = Color.White)
                            }
                        }

                        // Center Play / Pause & Skip Controls
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(28.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { onSeekBy(-10_000L) },
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.55f))
                                    .testTag("player_rewind_btn")
                            ) {
                                Icon(Icons.Filled.Replay10, contentDescription = "Rewind 10 seconds", tint = Color.White, modifier = Modifier.size(30.dp))
                            }
                            IconButton(
                                onClick = onTogglePlayPause,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(PlayerCyan)
                                    .testTag("player_play_pause_btn")
                            ) {
                                Icon(
                                    imageVector = if (snapshot.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (snapshot.isPlaying) "Pause" else "Play",
                                    tint = Color(0xFF050505),
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                            IconButton(
                                onClick = { onSeekBy(10_000L) },
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.55f))
                                    .testTag("player_forward_btn")
                            ) {
                                Icon(Icons.Filled.Forward10, contentDescription = "Forward 10 seconds", tint = Color.White, modifier = Modifier.size(30.dp))
                            }
                        }

                        // Bottom Timeline, Separate Download vs Buffering Indicators, and Feature Toolbar
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))))
                                .navigationBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val dl = snapshot.downloadProgress
                            if (dl != null && (dl.isDownloading || !dl.isCompleted)) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = if (dl.supportsStreaming) {
                                                "Telegram Download (Streaming)"
                                            } else {
                                                "Telegram Download"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF10B981)
                                        )
                                        Text(
                                            text = "${formatByteSize(dl.downloadedBytes)} / ${formatByteSize(dl.totalBytes)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PlayerSubtle
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { dl.fraction },
                                        color = Color(0xFF10B981),
                                        trackColor = Color.White.copy(alpha = 0.14f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .testTag("player_tdlib_download_progress")
                                    )
                                }
                            }

                            val dur = snapshot.durationMs.coerceAtLeast(1L)
                            val bufferFraction = (snapshot.bufferedPositionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                LinearProgressIndicator(
                                    progress = { bufferFraction },
                                    color = Color.White.copy(alpha = 0.4f),
                                    trackColor = Color.White.copy(alpha = 0.12f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(2.dp)
                                        .testTag("player_exo_buffer_bar")
                                )
                                val displayedPos = if (isSeekingBySwipe) swipeSeekTargetMs else snapshot.positionMs
                                Slider(
                                    value = displayedPos.coerceIn(0L, dur).toFloat(),
                                    onValueChange = { target -> onSeekTo(target.toLong()) },
                                    valueRange = 0f..dur.toFloat(),
                                    colors = SliderDefaults.colors(
                                        thumbColor = PlayerCyan,
                                        activeTrackColor = PlayerCyan,
                                        inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                                    ),
                                    modifier = Modifier.testTag("player_seek_slider")
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${VideoPlayerMath.formatDuration(if (isSeekingBySwipe) swipeSeekTargetMs else snapshot.positionMs)} / ${VideoPlayerMath.formatDuration(snapshot.durationMs)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { isLocked = true },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("player_lock_btn")
                                    ) {
                                        Icon(Icons.Filled.LockOpen, contentDescription = "Lock screen", tint = Color.White)
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { showSpeedSheet = true }
                                            .padding(horizontal = 8.dp, vertical = 10.dp)
                                            .testTag("player_speed_btn")
                                    ) {
                                        Icon(Icons.Filled.Speed, contentDescription = "Playback speed", tint = PlayerCyan, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = "${snapshot.playbackSpeed}x",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            maxLines = 1
                                        )
                                    }
                                    IconButton(
                                        onClick = { showTracksSheet = true },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("player_tracks_btn")
                                    ) {
                                        Icon(Icons.Filled.Audiotrack, contentDescription = "Audio and subtitles", tint = Color.White)
                                    }
                                    IconButton(
                                        onClick = {
                                            videoZoomScale = 1f
                                            val nextMode = onCycleResizeMode()
                                            Toast.makeText(context, "View: ${nextMode.label}", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("player_resize_btn")
                                    ) {
                                        Icon(Icons.Filled.AspectRatio, contentDescription = "Aspect ratio and crop", tint = Color.White)
                                    }
                                    IconButton(
                                        onClick = {
                                            isLandscape = !isLandscape
                                            activity?.requestedOrientation = if (isLandscape) {
                                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                            } else {
                                                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                            }
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("player_orientation_btn")
                                    ) {
                                        Icon(Icons.Filled.ScreenRotation, contentDescription = "Rotate screen", tint = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSpeedSheet) {
        SpeedSelectorSheet(
            currentSpeed = snapshot.playbackSpeed,
            onSelectSpeed = onSelectSpeed,
            onDismiss = { showSpeedSheet = false }
        )
    }

    if (showTracksSheet) {
        TracksAndSubtitlesSheet(
            snapshot = snapshot,
            onSelectAudio = onSelectAudioTrack,
            onSelectEmbeddedSub = onSelectEmbeddedSub,
            onPickExternalSub = { subtitlePicker.launch(arrayOf("*/*")) },
            onClearExternalSub = onClearExternalSubtitle,
            onAdjustSubOffset = onAdjustSubtitleOffset,
            onDismiss = { showTracksSheet = false }
        )
    }

    if (showDetailsDialog && activeVideo != null) {
        VideoDetailsDialog(
            video = activeVideo,
            snapshot = snapshot,
            onDismiss = { showDetailsDialog = false }
        )
    }
}
