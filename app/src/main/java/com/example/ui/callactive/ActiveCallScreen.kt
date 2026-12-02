package com.example.ui.callactive

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.VolumeDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.call.model.CallControlState
import com.example.call.model.CallDirection
import com.example.call.model.CallOutcomeStatus
import com.example.call.model.CallState
import com.example.call.model.CallType
import com.example.call.model.formatCallDurationMmSs
import com.example.core.designsystem.BlackMonogramTile
import com.example.core.designsystem.HonestStatusChip
import com.example.core.designsystem.SignalPulseDot
import com.example.core.designsystem.SystemModeBadge
import com.example.core.model.SystemMode
import com.example.core.model.ThemePreference
import com.example.ui.theme.BlackMessengerTheme
import com.example.ui.theme.LocalBlackExtendedColors
import org.webrtc.EglBase
import org.webrtc.VideoTrack

@Composable
fun ActiveCallScreen(
    callState: CallState,
    controlState: CallControlState,
    localVideoTrack: VideoTrack?,
    remoteVideoTrack: VideoTrack?,
    eglContext: EglBase.Context?,
    feedbackMessage: String?,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleCamera: () -> Unit,
    onSwitchCamera: () -> Unit,
    onEndCall: () -> Unit,
    onMinimize: () -> Unit,
    onDismissEnded: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current

    BackHandler {
        if (callState is CallState.Ended || callState is CallState.Idle) {
            onDismissEnded()
        } else {
            onMinimize()
        }
    }

    if (callState is CallState.Ended || callState is CallState.Idle) {
        EndedCallSummaryView(
            ended = callState as? CallState.Ended,
            onDismiss = onDismissEnded
        )
        return
    }

    val (peerDisplayName, peerUsername, callType, statusLabel, durationSec, isReconnecting) = when (callState) {
        is CallState.OutgoingRinging -> CallHeaderInfo(
            peerDisplayName = callState.peerDisplayName,
            peerUsername = callState.peerUsername,
            callType = callState.callType,
            statusLabel = "Ringing...",
            durationSec = 0,
            isReconnecting = false
        )
        is CallState.IncomingRinging -> CallHeaderInfo(
            peerDisplayName = callState.peerDisplayName,
            peerUsername = callState.peerUsername,
            callType = callState.callType,
            statusLabel = "Incoming...",
            durationSec = 0,
            isReconnecting = false
        )
        is CallState.Connecting -> CallHeaderInfo(
            peerDisplayName = callState.peerDisplayName,
            peerUsername = callState.peerUsername,
            callType = callState.callType,
            statusLabel = "Connecting WebRTC...",
            durationSec = 0,
            isReconnecting = false
        )
        is CallState.Active -> CallHeaderInfo(
            peerDisplayName = callState.peerDisplayName,
            peerUsername = callState.peerUsername,
            callType = callState.callType,
            statusLabel = formatCallDurationMmSs(callState.durationSeconds),
            durationSec = callState.durationSeconds,
            isReconnecting = false
        )
        is CallState.Reconnecting -> CallHeaderInfo(
            peerDisplayName = callState.peerDisplayName,
            peerUsername = callState.peerUsername,
            callType = callState.callType,
            statusLabel = "${formatCallDurationMmSs(callState.durationSeconds)} · Reconnecting...",
            durationSec = callState.durationSeconds,
            isReconnecting = true
        )
        else -> return
    }

    val isVideoCall = callType == CallType.VIDEO

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.voidBackground)
            .testTag("active_call_screen")
    ) {
        // Primary media stage (Video remote stream OR Obsidian voice monolith stage)
        if (isVideoCall && remoteVideoTrack != null && eglContext != null) {
            WebRtcVideoRenderer(
                videoTrack = remoteVideoTrack,
                eglContext = eglContext,
                mirror = false,
                isOverlayPip = false,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            VoiceOrWaitingStage(
                peerDisplayName = peerDisplayName,
                peerUsername = peerUsername,
                isVideoCall = isVideoCall,
                statusLabel = statusLabel,
                iceLabel = controlState.iceStatusLabel,
                isReconnecting = isReconnecting,
                hasRemoteVideo = remoteVideoTrack != null,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Local video Picture-in-Picture preview for video calls
        if (isVideoCall && controlState.isCameraEnabled && localVideoTrack != null && eglContext != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 84.dp, end = 16.dp)
                    .size(width = 112.dp, height = 164.dp),
                shape = RoundedCornerShape(18.dp),
                color = ext.cardSurface,
                border = BorderStroke(1.5.dp, ext.cyanAccent.copy(alpha = 0.7f)),
                shadowElevation = 8.dp
            ) {
                WebRtcVideoRenderer(
                    videoTrack = localVideoTrack,
                    eglContext = eglContext,
                    mirror = controlState.isFrontCamera,
                    isOverlayPip = true,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(18.dp))
                )
            }
        }

        // Top floating header bar
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = ext.dockSurface.copy(alpha = 0.92f),
                border = BorderStroke(
                    1.dp,
                    if (isReconnecting) ext.warning.copy(alpha = 0.5f) else ext.cardBorder
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onMinimize,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("call_minimize_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ExpandMore,
                            contentDescription = "Minimize call",
                            tint = ext.cyanAccent
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = peerDisplayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            SystemModeBadge(mode = SystemMode.BLACK)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SignalPulseDot(
                                color = if (isReconnecting) ext.warning else ext.success,
                                isActive = durationSec > 0 || isReconnecting
                            )
                            Text(
                                text = "$statusLabel · ${controlState.iceStatusLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isReconnecting) ext.warning else ext.cyanAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("call_status_timer_label")
                            )
                        }
                    }
                    HonestStatusChip(
                        label = if (controlState.hasTurnServer) "STUN+TURN" else "WEBRTC P2P",
                        accentColor = ext.cyanAccent
                    )
                }
            }

            if (!feedbackMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.warning.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, ext.warning.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = feedbackMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Bottom Floating Graphite Call Control Capsule
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = ext.dockSurface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, ext.cardBorder),
                shadowElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CallControlCircle(
                        icon = if (controlState.isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                        label = if (controlState.isMuted) "Unmute" else "Mute",
                        active = controlState.isMuted,
                        accent = ext.cyanAccent,
                        testTag = "call_mute_btn",
                        onClick = onToggleMute
                    )

                    CallControlCircle(
                        icon = if (controlState.isSpeakerEnabled) Icons.Filled.VolumeUp else Icons.Outlined.VolumeDown,
                        label = if (controlState.isSpeakerEnabled) "Speaker" else "Earpiece",
                        active = controlState.isSpeakerEnabled,
                        accent = ext.cyanAccent,
                        testTag = "call_speaker_btn",
                        onClick = onToggleSpeaker
                    )

                    if (isVideoCall) {
                        CallControlCircle(
                            icon = if (controlState.isCameraEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                            label = if (controlState.isCameraEnabled) "Cam On" else "Cam Off",
                            active = controlState.isCameraEnabled,
                            accent = ext.cyanAccent,
                            testTag = "call_camera_toggle_btn",
                            onClick = onToggleCamera
                        )

                        CallControlCircle(
                            icon = Icons.Filled.Cameraswitch,
                            label = "Flip",
                            active = false,
                            accent = ext.cyanAccent,
                            testTag = "call_switch_camera_btn",
                            onClick = onSwitchCamera
                        )
                    }

                    // Hangup Crimson Action
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape),
                            shape = CircleShape,
                            color = ext.danger
                        ) {
                            IconButton(
                                onClick = onEndCall,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .minimumInteractiveComponentSize()
                                    .testTag("call_end_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CallEnd,
                                    contentDescription = "End call",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Text(
                            text = "End",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.danger,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceOrWaitingStage(
    peerDisplayName: String,
    peerUsername: String,
    isVideoCall: Boolean,
    statusLabel: String,
    iceLabel: String,
    isReconnecting: Boolean,
    hasRemoteVideo: Boolean,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current
    val pulseTransition = rememberInfiniteTransition(label = "voice_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(164.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(152.dp)
                    .scale(pulseScale)
                    .clip(CircleShape)
                    .background(
                        (if (isReconnecting) ext.warning else ext.cyanAccent).copy(alpha = 0.12f)
                    )
            )
            BlackMonogramTile(
                name = peerDisplayName,
                mode = SystemMode.BLACK,
                sizeDp = 96
            )
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = peerDisplayName,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        if (peerUsername.isNotBlank()) {
            Text(
                text = "@$peerUsername",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.cyanAccent
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = statusLabel,
            style = MaterialTheme.typography.headlineMedium,
            color = if (isReconnecting) ext.warning else MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (isVideoCall && !hasRemoteVideo) "$iceLabel · Waiting for remote video stream" else iceLabel,
            style = MaterialTheme.typography.bodySmall,
            color = ext.subtleText,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun EndedCallSummaryView(
    ended: CallState.Ended?,
    onDismiss: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.voidBackground)
            .padding(24.dp)
            .testTag("call_ended_summary"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 380.dp).fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = ext.cardSurface,
            border = BorderStroke(1.dp, ext.cardBorder)
        ) {
            Column(
                modifier = Modifier.padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BlackMonogramTile(
                    name = ended?.peerDisplayName ?: "BLACK Peer",
                    mode = SystemMode.BLACK,
                    sizeDp = 64
                )
                Text(
                    text = ended?.peerDisplayName ?: "Call Ended",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                HonestStatusChip(
                    label = "${ended?.callType?.label ?: "Call"} · ${ended?.outcome?.label ?: "Ended"}",
                    accentColor = if (ended?.outcome == CallOutcomeStatus.COMPLETED) ext.success else ext.warning
                )
                if ((ended?.durationSeconds ?: 0) > 0) {
                    Text(
                        text = "Duration ${formatCallDurationMmSs(ended!!.durationSeconds)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = ext.cyanAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (!ended?.detailMessage.isNullOrBlank()) {
                    Text(
                        text = ended!!.detailMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.subtleText,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.cyanAccent,
                        contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("call_ended_done_btn")
                ) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun CallControlCircle(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape),
            shape = CircleShape,
            color = if (active) accent.copy(alpha = 0.22f) else ext.elevatedSurface,
            border = BorderStroke(1.dp, if (active) accent else ext.cardBorder)
        ) {
            IconButton(
                onClick = onClick,
                modifier = Modifier
                    .fillMaxSize()
                    .minimumInteractiveComponentSize()
                    .testTag(testTag)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) accent else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) accent else ext.subtleText
        )
    }
}

private data class CallHeaderInfo(
    val peerDisplayName: String,
    val peerUsername: String,
    val callType: CallType,
    val statusLabel: String,
    val durationSec: Int,
    val isReconnecting: Boolean
)

@Preview(showBackground = true)
@Composable
private fun ActiveVoiceCallDarkPreview() {
    BlackMessengerTheme(themePreference = ThemePreference.DARK) {
        ActiveCallScreen(
            callState = CallState.Active(
                callId = "call-1",
                peerUserId = "u2",
                peerUsername = "yeasin_ali",
                peerDisplayName = "Yeasin Ali",
                callType = CallType.VOICE,
                direction = CallDirection.OUTGOING,
                durationSeconds = 74
            ),
            controlState = CallControlState(
                isMuted = false,
                isSpeakerEnabled = true,
                iceStatusLabel = "Encrypted P2P Media Connected"
            ),
            localVideoTrack = null,
            remoteVideoTrack = null,
            eglContext = null,
            feedbackMessage = null,
            onToggleMute = {},
            onToggleSpeaker = {},
            onToggleCamera = {},
            onSwitchCamera = {},
            onEndCall = {},
            onMinimize = {},
            onDismissEnded = {}
        )
    }
}
