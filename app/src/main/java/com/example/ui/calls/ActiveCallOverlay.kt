package com.example.ui.calls

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.outlined.VolumeDown
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.core.designsystem.BlackMonogramTile
import com.example.tdlib.ActiveCallUi
import com.example.tdlib.TelegramCallPhase
import com.example.ui.theme.BlackVoid
import com.example.ui.theme.LocalBlackExtendedColors
import com.example.voip.CallAudioOutputRoute
import com.example.voip.NtgCallsEglGuard
import kotlinx.coroutines.delay
import org.webrtc.RendererCommon
import org.webrtc.TextureViewRenderer
import org.webrtc.VideoSink

@Composable
fun ActiveCallOverlay(
    call: ActiveCallUi,
    onAccept: (Int) -> Unit,
    onAcceptVoiceOnly: (Int) -> Unit = onAccept,
    onEndOrDecline: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleCamera: () -> Unit,
    onSwitchCamera: () -> Unit,
    onAttachVideoSinks: (localSink: VideoSink?, remoteSink: VideoSink?) -> Unit,
    onSubmitRating: (callId: Int, rating: Int, comment: String) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val context = LocalContext.current

    var localRenderer by remember { mutableStateOf<TextureViewRenderer?>(null) }
    var remoteRenderer by remember { mutableStateOf<TextureViewRenderer?>(null) }
    var showEmojiHelp by remember(call.callId) { mutableStateOf(false) }

    val acceptPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val audioOk = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!audioOk) {
            Toast.makeText(context, "Microphone permission is required for Telegram calls.", Toast.LENGTH_LONG).show()
            return@rememberLauncherForActivityResult
        }
        val cameraOk = !call.isVideo ||
            results[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (call.isVideo && !cameraOk) {
            Toast.makeText(context, "Camera permission denied — answering as Telegram voice call.", Toast.LENGTH_SHORT).show()
            onAcceptVoiceOnly(call.callId)
        } else {
            onAccept(call.callId)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onToggleCamera()
        } else {
            Toast.makeText(context, "Camera permission denied — continuing in voice-only mode.", Toast.LENGTH_SHORT).show()
        }
    }

    BackHandler(enabled = true) {
        when (call.phase) {
            TelegramCallPhase.ENDED, TelegramCallPhase.ERROR -> onDismiss()
            TelegramCallPhase.RINGING_INCOMING -> onEndOrDecline()
            else -> Toast.makeText(context, "Slide to end the active Telegram call.", Toast.LENGTH_SHORT).show()
        }
    }

    val showVideoSurface = call.isVideo || call.isCameraEnabled
    DisposableEffect(call.callId, showVideoSurface, localRenderer, remoteRenderer) {
        if (showVideoSurface && (localRenderer != null || remoteRenderer != null)) {
            onAttachVideoSinks(localRenderer, remoteRenderer)
        }
        onDispose {
            onAttachVideoSinks(null, null)
        }
    }

    var nowMs by remember(call.callId) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(call.callId, call.phase, call.connectedAtEpochMs) {
        if (call.phase == TelegramCallPhase.ACTIVE && call.connectedAtEpochMs != null) {
            nowMs = System.currentTimeMillis()
            while (true) {
                delay(1_000L)
                nowMs = System.currentTimeMillis()
            }
        }
    }

    val emojiBorderColor by animateColorAsState(
        targetValue = if (call.phase == TelegramCallPhase.ACTIVE) {
            ext.success.copy(alpha = 0.52f)
        } else {
            ext.cyanAccent.copy(alpha = 0.50f)
        },
        animationSpec = tween(durationMillis = 320),
        label = "call_emoji_border_color"
    )

    fun triggerAcceptWithPermissions() {
        val needed = buildList {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.RECORD_AUDIO)
            }
            if (call.isVideo && ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.CAMERA)
            }
        }
        if (needed.isEmpty()) {
            onAccept(call.callId)
        } else {
            acceptPermissionsLauncher.launch(needed.toTypedArray())
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("active_call_overlay"),
        color = BlackVoid
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Animated obsidian + phase-aware ambient glow backdrop
            CallAmbientBackdropPulse(
                phase = call.phase,
                isReconnecting = call.isReconnecting,
                modifier = Modifier.fillMaxSize()
            )

            // Remote + local PiP WebRTC video renderers when video is active
            if (showVideoSurface &&
                call.phase != TelegramCallPhase.ENDED &&
                call.phase != TelegramCallPhase.ERROR &&
                call.phase != TelegramCallPhase.RINGING_INCOMING
            ) {
                AndroidView(
                    factory = { ctx ->
                        TextureViewRenderer(ctx).apply {
                            val initialized = runCatching {
                                val sharedEgl = NtgCallsEglGuard.ensureSharedEglContext(ctx).getOrThrow()
                                init(sharedEgl, null)
                                setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                                setEnableHardwareScaler(true)
                                setMirror(false)
                            }.isSuccess
                            if (initialized) {
                                remoteRenderer = this
                            }
                        }
                    },
                    onRelease = { view ->
                        if (remoteRenderer === view) {
                            remoteRenderer = null
                            onAttachVideoSinks(localRenderer, null)
                        }
                        runCatching { view.release() }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("call_remote_video_surface")
                )

                // Top & bottom scrims keep controls readable over live remote video
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                            )
                        )
                )

                if (call.isCameraEnabled) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(top = 68.dp, end = 16.dp)
                            .size(width = 104.dp, height = 148.dp)
                            .testTag("call_local_pip_surface"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.5.dp, ext.cyanAccent.copy(alpha = 0.75f)),
                        shadowElevation = 10.dp
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                TextureViewRenderer(ctx).apply {
                                    val initialized = runCatching {
                                        val sharedEgl = NtgCallsEglGuard.ensureSharedEglContext(ctx).getOrThrow()
                                        init(sharedEgl, null)
                                        setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                                        setEnableHardwareScaler(true)
                                        setMirror(call.isUsingFrontCamera)
                                    }.isSuccess
                                    if (initialized) {
                                        localRenderer = this
                                    }
                                }
                            },
                            update = { view ->
                                runCatching { view.setMirror(call.isUsingFrontCamera) }
                            },
                            onRelease = { view ->
                                if (localRenderer === view) {
                                    localRenderer = null
                                    onAttachVideoSinks(null, remoteRenderer)
                                }
                                runCatching { view.release() }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // Main Call Foreground UI (height-adaptive for compact/multi-window viewports)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                val isCompactHeight = maxHeight < 600.dp
                val outerVerticalPadding = if (isCompactHeight) 10.dp else 18.dp
                val bottomControlSpacing = if (isCompactHeight) 10.dp else 18.dp

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = outerVerticalPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 8.dp else 12.dp)
                ) {
                    // Top encryption badge & 4-emoji verification pill
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize(
                                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 400f)
                                ),
                            horizontalArrangement = if (call.emojis.isNotEmpty()) Arrangement.SpaceBetween else Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CallEncryptionHeaderBadge(phase = call.phase)

                            AnimatedVisibility(
                                visible = call.emojis.isNotEmpty(),
                                enter = fadeIn(tween(260)) + scaleIn(
                                    initialScale = 0.78f,
                                    animationSpec = spring(dampingRatio = 0.64f, stiffness = 380f)
                                ),
                                exit = fadeOut(tween(180))
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color.Black.copy(alpha = 0.48f),
                                    border = BorderStroke(1.dp, emojiBorderColor),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("call_emoji_verification")
                                        .clickable { showEmojiHelp = !showEmojiHelp }
                                ) {
                                    Text(
                                        text = call.emojis.joinToString(" "),
                                        fontSize = 18.sp,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        if (call.nativeTransportInfo.isNotBlank() &&
                            call.phase != TelegramCallPhase.ENDED &&
                            call.phase != TelegramCallPhase.ERROR
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.06f),
                                border = BorderStroke(0.8.dp, ext.cyanAccent.copy(alpha = 0.24f))
                            ) {
                                Text(
                                    text = call.nativeTransportInfo,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.cyanAccent.copy(alpha = 0.92f),
                                    modifier = Modifier
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                        .testTag("call_native_transport_badge")
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = showEmojiHelp && call.emojis.isNotEmpty(),
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF0D1726).copy(alpha = 0.94f),
                                border = BorderStroke(1.dp, ext.cyanAccent.copy(alpha = 0.35f)),
                                modifier = Modifier.widthIn(max = 320.dp)
                            ) {
                                Text(
                                    text = "If these 4 emojis match on ${call.peerName}'s screen, this Telegram call is end-to-end encrypted.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.88f),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }

                    // Center Content: Terminal Modal OR Telegram Avatar + Timer Stage
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.Center
                    ) {
                        when (call.phase) {
                            TelegramCallPhase.ENDED -> {
                                CallEndedRatingCard(
                                    call = call,
                                    onSubmitRating = { rating, comment ->
                                        onSubmitRating(call.callId, rating, comment)
                                    },
                                    onDismiss = onDismiss
                                )
                            }
                            TelegramCallPhase.ERROR -> {
                                CallErrorCard(
                                    peerName = call.peerName,
                                    errorMessage = call.errorMessage ?: call.statusSubtitle.ifBlank { "Telegram call connection failed." },
                                    onDismiss = onDismiss
                                )
                            }
                            else -> {
                                CallAvatarPulseStage(
                                    call = call,
                                    showAvatar = !showVideoSurface || call.phase == TelegramCallPhase.RINGING_INCOMING,
                                    nowMs = nowMs,
                                    compact = isCompactHeight
                                )
                            }
                        }
                    }

                    // Bottom Call Action Bar (always anchored in viewport, animated across phase transitions)
                    AnimatedContent(
                        targetState = call.phase,
                        contentKey = { phase ->
                            when (phase) {
                                TelegramCallPhase.RINGING_INCOMING -> "incoming"
                                TelegramCallPhase.ENDED, TelegramCallPhase.ERROR -> "terminal"
                                else -> "controls"
                            }
                        },
                        transitionSpec = {
                            (fadeIn(tween(240)) + slideInVertically(tween(240)) { it / 8 }) togetherWith
                                fadeOut(tween(160))
                        },
                        contentAlignment = Alignment.BottomCenter,
                        modifier = Modifier.fillMaxWidth(),
                        label = "call_bottom_bar_transition"
                    ) { phase ->
                        when (phase) {
                        TelegramCallPhase.RINGING_INCOMING -> {
                            IncomingCallSwipeBar(
                                isVideo = call.isVideo,
                                onDecline = onEndOrDecline,
                                onAccept = ::triggerAcceptWithPermissions,
                                modifier = Modifier.padding(bottom = if (isCompactHeight) 2.dp else 10.dp)
                            )
                        }

                        TelegramCallPhase.ENDED, TelegramCallPhase.ERROR -> {
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        else -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(bottomControlSpacing),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = if (isCompactHeight) 2.dp else 8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(28.dp),
                                    color = Color.White.copy(alpha = 0.09f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(
                                            horizontal = if (isCompactHeight) 10.dp else 14.dp,
                                            vertical = if (isCompactHeight) 8.dp else 12.dp
                                        ),
                                        horizontalArrangement = Arrangement.spacedBy(if (isCompactHeight) 12.dp else 16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val actionButtonSize = if (isCompactHeight) 48 else 54
                                        CallRoundAction(
                                            icon = if (call.isMicMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                            label = if (call.isMicMuted) "Unmute" else "Mute",
                                            containerColor = if (call.isMicMuted) Color.White else Color.White.copy(alpha = 0.14f),
                                            iconTint = if (call.isMicMuted) Color(0xFF0A0D12) else Color.White,
                                            testTag = "call_mute_btn",
                                            sizeDp = actionButtonSize,
                                            onClick = onToggleMute
                                        )
                                        val (routeIcon, routeLabel, routeContainer, routeTint) = when {
                                            call.isSpeakerOn || call.audioRoute == CallAudioOutputRoute.SPEAKER -> {
                                                listOf(
                                                    Icons.AutoMirrored.Filled.VolumeUp,
                                                    "Speaker",
                                                    Color.White,
                                                    Color(0xFF0A0D12)
                                                )
                                            }
                                            call.audioRoute == CallAudioOutputRoute.BLUETOOTH -> {
                                                listOf(
                                                    Icons.Filled.BluetoothAudio,
                                                    "Bluetooth",
                                                    ext.cyanAccent.copy(alpha = 0.24f),
                                                    ext.cyanAccent
                                                )
                                            }
                                            call.audioRoute == CallAudioOutputRoute.WIRED_HEADSET -> {
                                                listOf(
                                                    Icons.Filled.Headset,
                                                    "Headset",
                                                    Color.White.copy(alpha = 0.22f),
                                                    Color.White
                                                )
                                            }
                                            else -> {
                                                listOf(
                                                    Icons.AutoMirrored.Outlined.VolumeDown,
                                                    "Earpiece",
                                                    Color.White.copy(alpha = 0.14f),
                                                    Color.White
                                                )
                                            }
                                        }
                                        CallRoundAction(
                                            icon = routeIcon as androidx.compose.ui.graphics.vector.ImageVector,
                                            label = routeLabel as String,
                                            containerColor = routeContainer as Color,
                                            iconTint = routeTint as Color,
                                            testTag = "call_speaker_btn",
                                            sizeDp = actionButtonSize,
                                            onClick = onToggleSpeaker
                                        )
                                        CallRoundAction(
                                            icon = if (call.isCameraEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                                            label = if (call.isCameraEnabled) "Cam On" else "Video",
                                            containerColor = if (call.isCameraEnabled) ext.cyanAccent else Color.White.copy(alpha = 0.14f),
                                            iconTint = if (call.isCameraEnabled) Color(0xFF05070A) else Color.White,
                                            testTag = "call_video_btn",
                                            sizeDp = actionButtonSize,
                                            onClick = {
                                                if (!call.isCameraEnabled &&
                                                    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED
                                                ) {
                                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                                } else {
                                                    onToggleCamera()
                                                }
                                            }
                                        )
                                        if (call.isCameraEnabled) {
                                            CallRoundAction(
                                                icon = Icons.Filled.Cameraswitch,
                                                label = "Flip",
                                                containerColor = Color.White.copy(alpha = 0.14f),
                                                iconTint = Color.White,
                                                testTag = "call_flip_camera_btn",
                                                sizeDp = actionButtonSize,
                                                onClick = onSwitchCamera
                                            )
                                        }
                                    }
                                }

                                CallEndSlider(
                                    onEndCall = onEndOrDecline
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

@Composable
private fun CallEndedRatingCard(
    call: ActiveCallUi,
    onSubmitRating: (rating: Int, comment: String) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    var rating by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 380.dp),
        shape = RoundedCornerShape(24.dp),
        color = ext.cardSurface,
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            BlackMonogramTile(name = call.peerName, sizeDp = 64, photoPath = call.peerPhotoPath)
            Text(
                text = "Call Ended",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (call.discardNeedRating) {
                    "Rate your Telegram call quality with ${call.peerName}"
                } else {
                    call.statusSubtitle.ifBlank { "Disconnected from ${call.peerName}" }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = ext.subtleText,
                textAlign = TextAlign.Center
            )

            if (call.discardNeedRating) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    (1..5).forEach { star ->
                        IconButton(
                            onClick = { rating = star },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("call_rate_star_$star")
                        ) {
                            Icon(
                                imageVector = if (star <= rating) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                contentDescription = "Rate $star stars",
                                tint = if (star <= rating) ext.warning else ext.subtleText,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    placeholder = { Text("Optional feedback...") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("call_rating_skip_btn")
                    ) {
                        Text("Skip")
                    }
                    Button(
                        onClick = { onSubmitRating(rating, comment) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.cyanAccent,
                            contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("call_rating_submit_btn")
                    ) {
                        Text("Submit", fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("call_ended_close_btn")
                ) {
                    Text("Close")
                }
            }
        }
    }
}

@Composable
private fun CallErrorCard(
    peerName: String,
    errorMessage: String,
    onDismiss: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 380.dp),
        shape = RoundedCornerShape(24.dp),
        color = ext.cardSurface,
        border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Call Unavailable",
                style = MaterialTheme.typography.titleLarge,
                color = ext.danger,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = peerName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = ext.subtleText,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ext.danger, contentColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("call_error_dismiss_btn")
            ) {
                Text("Dismiss")
            }
        }
    }
}
