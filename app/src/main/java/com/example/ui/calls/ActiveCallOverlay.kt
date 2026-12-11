package com.example.ui.calls

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.VolumeDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.core.designsystem.BlackMonogramTile
import com.example.tdlib.ActiveCallUi
import com.example.tdlib.TelegramCallPhase
import com.example.ui.theme.LocalBlackExtendedColors
import io.github.pytgcalls.devices.JavaVideoCapturerModule
import kotlinx.coroutines.delay
import org.webrtc.RendererCommon
import org.webrtc.TextureViewRenderer
import org.webrtc.VideoSink
import java.util.Locale

@Composable
fun ActiveCallOverlay(
    call: ActiveCallUi,
    onAccept: (Int) -> Unit,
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

    val acceptPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val audioOk = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (audioOk) {
            onAccept(call.callId)
        } else {
            Toast.makeText(context, "Microphone permission is required for Telegram calls.", Toast.LENGTH_SHORT).show()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onToggleCamera()
        } else {
            Toast.makeText(context, "Camera permission is required for Telegram video calls.", Toast.LENGTH_SHORT).show()
        }
    }

    BackHandler(enabled = true) {
        when (call.phase) {
            TelegramCallPhase.ENDED, TelegramCallPhase.ERROR -> onDismiss()
            TelegramCallPhase.RINGING_INCOMING -> onEndOrDecline()
            else -> Toast.makeText(context, "Tap End Call to hang up.", Toast.LENGTH_SHORT).show()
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
            while (true) {
                nowMs = System.currentTimeMillis()
                delay(1_000L)
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("active_call_overlay"),
        color = Color(0xFF06090F)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Subtle ambient gradient backdrop
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF0A1424),
                                Color(0xFF05080D),
                                Color(0xFF09121C)
                            )
                        )
                    )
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
                            runCatching {
                                init(JavaVideoCapturerModule.getSharedEGLContext(), null)
                                setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                                setEnableHardwareScaler(true)
                                setMirror(false)
                            }
                            remoteRenderer = this
                        }
                    },
                    onRelease = { view ->
                        if (remoteRenderer === view) remoteRenderer = null
                        runCatching { view.release() }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("call_remote_video_surface")
                )

                if (call.isCameraEnabled) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(top = 64.dp, end = 16.dp)
                            .size(width = 104.dp, height = 148.dp)
                            .testTag("call_local_pip_surface"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.5.dp, ext.cyanAccent.copy(alpha = 0.7f)),
                        shadowElevation = 8.dp
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                TextureViewRenderer(ctx).apply {
                                    runCatching {
                                        init(JavaVideoCapturerModule.getSharedEGLContext(), null)
                                        setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                                        setEnableHardwareScaler(true)
                                        setMirror(call.isUsingFrontCamera)
                                    }
                                    localRenderer = this
                                }
                            },
                            update = { view ->
                                runCatching { view.setMirror(call.isUsingFrontCamera) }
                            },
                            onRelease = { view ->
                                if (localRenderer === view) localRenderer = null
                                runCatching { view.release() }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // Main Call Foreground UI
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top encryption / emoji verification pill
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "End-to-End Encrypted",
                                tint = ext.success,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "TELEGRAM E2E VOIP · NTGCALLS",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.88f),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (call.emojis.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Black.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, ext.cyanAccent.copy(alpha = 0.35f)),
                            modifier = Modifier.testTag("call_emoji_verification")
                        ) {
                            Text(
                                text = call.emojis.joinToString("  "),
                                fontSize = 22.sp,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Center Content: Terminal Modal OR Active/Ringing Peer Card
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
                        val pulseTransition = rememberInfiniteTransition(label = "call_pulse")
                        val pulseScale by pulseTransition.animateFloat(
                            initialValue = 1.0f,
                            targetValue = if (call.phase == TelegramCallPhase.ACTIVE) 1.03f else 1.12f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(durationMillis = 1100),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "pulse_scale"
                        )

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (!showVideoSurface || call.phase == TelegramCallPhase.RINGING_INCOMING) {
                                Box(
                                    modifier = Modifier
                                        .size(132.dp)
                                        .scale(pulseScale)
                                        .clip(CircleShape)
                                        .background(ext.cyanAccent.copy(alpha = 0.14f))
                                        .border(2.dp, ext.cyanAccent.copy(alpha = 0.45f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    BlackMonogramTile(
                                        name = call.peerName,
                                        sizeDp = 104,
                                        photoPath = call.peerPhotoPath
                                    )
                                }
                            }

                            Text(
                                text = call.peerName,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )

                            val timerText = call.connectedAtEpochMs?.let { started ->
                                if (call.phase == TelegramCallPhase.ACTIVE) {
                                    formatCallDuration((nowMs - started) / 1000L)
                                } else null
                            }

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.Black.copy(alpha = 0.45f)
                            ) {
                                Text(
                                    text = timerText ?: call.statusSubtitle.ifBlank {
                                        when (call.phase) {
                                            TelegramCallPhase.DIALING -> "Requesting Telegram call..."
                                            TelegramCallPhase.RINGING_INCOMING -> if (call.isVideo) "Incoming Telegram Video Call" else "Incoming Telegram Voice Call"
                                            TelegramCallPhase.EXCHANGING_KEYS -> "Exchanging encryption keys..."
                                            TelegramCallPhase.CONNECTING -> "Connecting P2P media..."
                                            TelegramCallPhase.ACTIVE -> "00:00"
                                            TelegramCallPhase.ENDED -> "Call ended"
                                            TelegramCallPhase.ERROR -> "Call failed"
                                        }
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (call.phase == TelegramCallPhase.ACTIVE) ext.success else ext.cyanAccent,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                // Bottom Call Action Bar
                when (call.phase) {
                    TelegramCallPhase.RINGING_INCOMING -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 360.dp)
                                .padding(bottom = 16.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CallRoundAction(
                                icon = Icons.Filled.CallEnd,
                                label = "Decline",
                                containerColor = ext.danger,
                                iconTint = Color.White,
                                testTag = "call_decline_btn",
                                sizeDp = 68,
                                onClick = onEndOrDecline
                            )
                            CallRoundAction(
                                icon = if (call.isVideo) Icons.Filled.Videocam else Icons.Filled.Call,
                                label = "Accept",
                                containerColor = ext.success,
                                iconTint = Color.White,
                                testTag = "call_accept_btn",
                                sizeDp = 68,
                                onClick = {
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
                            )
                        }
                    }

                    TelegramCallPhase.ENDED, TelegramCallPhase.ERROR -> {
                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    else -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(20.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(28.dp),
                                color = Color.White.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CallRoundAction(
                                        icon = if (call.isMicMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                        label = if (call.isMicMuted) "Unmute" else "Mute",
                                        containerColor = if (call.isMicMuted) Color.White else Color.White.copy(alpha = 0.14f),
                                        iconTint = if (call.isMicMuted) Color(0xFF0A0D12) else Color.White,
                                        testTag = "call_mute_btn",
                                        sizeDp = 54,
                                        onClick = onToggleMute
                                    )
                                    CallRoundAction(
                                        icon = if (call.isSpeakerOn) Icons.Filled.VolumeUp else Icons.Outlined.VolumeDown,
                                        label = "Speaker",
                                        containerColor = if (call.isSpeakerOn) Color.White else Color.White.copy(alpha = 0.14f),
                                        iconTint = if (call.isSpeakerOn) Color(0xFF0A0D12) else Color.White,
                                        testTag = "call_speaker_btn",
                                        sizeDp = 54,
                                        onClick = onToggleSpeaker
                                    )
                                    CallRoundAction(
                                        icon = if (call.isCameraEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                                        label = if (call.isCameraEnabled) "Cam On" else "Video",
                                        containerColor = if (call.isCameraEnabled) ext.cyanAccent else Color.White.copy(alpha = 0.14f),
                                        iconTint = if (call.isCameraEnabled) Color(0xFF05070A) else Color.White,
                                        testTag = "call_video_btn",
                                        sizeDp = 54,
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
                                            sizeDp = 54,
                                            onClick = onSwitchCamera
                                        )
                                    }
                                }
                            }

                            CallRoundAction(
                                icon = Icons.Filled.CallEnd,
                                label = "End Call",
                                containerColor = ext.danger,
                                iconTint = Color.White,
                                testTag = "call_end_btn",
                                sizeDp = 66,
                                onClick = onEndOrDecline
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CallRoundAction(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    iconTint: Color,
    testTag: String,
    sizeDp: Int,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            modifier = Modifier
                .size(sizeDp.dp)
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .testTag(testTag)
                .clickable(onClick = onClick),
            shape = CircleShape,
            color = containerColor
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size((sizeDp * 0.44f).dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.85f)
        )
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

private fun formatCallDuration(totalSeconds: Long): String {
    val clamped = totalSeconds.coerceAtLeast(0L)
    val mins = clamped / 60L
    val secs = clamped % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}
