package com.example.ui.callincoming

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Videocam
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.call.model.CallState
import com.example.call.model.CallType
import com.example.core.designsystem.BlackMonogramTile
import com.example.core.designsystem.SystemModeBadge
import com.example.core.model.SystemMode
import com.example.core.model.ThemePreference
import com.example.ui.theme.BlackMessengerTheme
import com.example.ui.theme.LocalBlackExtendedColors

@Composable
fun IncomingCallScreen(
    incomingState: CallState.IncomingRinging,
    onAccept: (cameraGranted: Boolean) -> Unit,
    onReject: () -> Unit,
    onPermissionDenied: () -> Unit
) {
    val context = LocalContext.current
    val requiredPermissions = if (incomingState.callType == CallType.VIDEO) {
        arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
    } else {
        arrayOf(Manifest.permission.RECORD_AUDIO)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val micGranted = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val camGranted = results[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (micGranted) {
            onAccept(camGranted)
        } else {
            onPermissionDenied()
        }
    }

    IncomingCallContent(
        incomingState = incomingState,
        onAcceptClick = {
            val micGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            val camGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
            if (micGranted && (incomingState.callType != CallType.VIDEO || camGranted)) {
                onAccept(camGranted)
            } else {
                permissionLauncher.launch(requiredPermissions)
            }
        },
        onRejectClick = onReject
    )
}

@Composable
fun IncomingCallContent(
    incomingState: CallState.IncomingRinging,
    onAcceptClick: () -> Unit,
    onRejectClick: () -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val pulseTransition = rememberInfiniteTransition(label = "incoming_pulse")
    val outerScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "outer_scale"
    )
    val midScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.13f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mid_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.voidBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
            .testTag("incoming_call_screen")
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top call engine header
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ext.cardSurface,
                border = BorderStroke(1.dp, ext.cyanAccent.copy(alpha = 0.40f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SystemModeBadge(mode = SystemMode.BLACK)
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = ext.cyanAccent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (incomingState.callType == CallType.VIDEO) {
                            "INCOMING BLACK VIDEO CALL"
                        } else {
                            "INCOMING BLACK VOICE CALL"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.cyanAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Center radar pulse & peer identity
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier.size(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(170.dp)
                            .scale(outerScale)
                            .clip(CircleShape)
                            .background(ext.cyanAccent.copy(alpha = 0.08f))
                    )
                    Box(
                        modifier = Modifier
                            .size(134.dp)
                            .scale(midScale)
                            .clip(CircleShape)
                            .background(ext.cyanAccent.copy(alpha = 0.16f))
                    )
                    BlackMonogramTile(
                        name = incomingState.peerDisplayName,
                        mode = SystemMode.BLACK,
                        sizeDp = 92
                    )
                }

                Text(
                    text = incomingState.peerDisplayName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "@${incomingState.peerUsername}",
                    style = MaterialTheme.typography.titleSmall,
                    color = ext.cyanAccent
                )
                Text(
                    text = "Peer-to-peer WebRTC via BLACK Server signaling",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.subtleText,
                    textAlign = TextAlign.Center
                )
            }

            // Bottom Decline / Accept buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape),
                        shape = CircleShape,
                        color = ext.danger
                    ) {
                        IconButton(
                            onClick = onRejectClick,
                            modifier = Modifier
                                .fillMaxSize()
                                .minimumInteractiveComponentSize()
                                .testTag("incoming_reject_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CallEnd,
                                contentDescription = "Reject call",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    Text(
                        text = "Decline",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.danger,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape),
                        shape = CircleShape,
                        color = ext.cyanAccent
                    ) {
                        IconButton(
                            onClick = onAcceptClick,
                            modifier = Modifier
                                .fillMaxSize()
                                .minimumInteractiveComponentSize()
                                .testTag("incoming_accept_btn")
                        ) {
                            Icon(
                                imageVector = if (incomingState.callType == CallType.VIDEO) {
                                    Icons.Filled.Videocam
                                } else {
                                    Icons.Filled.Call
                                },
                                contentDescription = "Accept call",
                                tint = Color(0xFF05070A),
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    Text(
                        text = "Accept",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.cyanAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun IncomingCallDarkPreview() {
    BlackMessengerTheme(themePreference = ThemePreference.DARK) {
        IncomingCallContent(
            incomingState = CallState.IncomingRinging(
                callId = "preview-1",
                peerUserId = "u1",
                peerUsername = "sara_sec",
                peerDisplayName = "Sara Ahmed",
                callType = CallType.VIDEO
            ),
            onAcceptClick = {},
            onRejectClick = {}
        )
    }
}
