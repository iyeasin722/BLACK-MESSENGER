package com.example.ui.calls

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.call.model.BlackPeerUserDto
import com.example.call.model.CallDirection
import com.example.call.model.CallHistoryItem
import com.example.call.model.CallOutcomeStatus
import com.example.call.model.CallType
import com.example.call.model.formatCallDurationMmSs
import com.example.core.designsystem.BannerTone
import com.example.core.designsystem.BlackMastheadBar
import com.example.core.designsystem.BlackMonogramTile
import com.example.core.designsystem.HonestStatusChip
import com.example.core.designsystem.IntegrationBanner
import com.example.core.designsystem.SectionHeader
import com.example.core.designsystem.SignalPulseDot
import com.example.core.designsystem.SystemModeBadge
import com.example.core.model.SystemMode
import com.example.ui.theme.LocalBlackExtendedColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CallsScreen(
    onBack: () -> Unit = {},
    onOpenBlackAuth: () -> Unit = {},
    onCallStarted: () -> Unit = {},
    viewModel: CallsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingCallAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingRequiresCamera by remember { mutableStateOf(false) }
    var permissionError by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val micGranted = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val camGranted = results[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (!micGranted) {
            permissionError = "Microphone permission (RECORD_AUDIO) is required to start voice or video calls."
            pendingCallAction = null
        } else if (pendingRequiresCamera && !camGranted) {
            permissionError = "Camera permission (CAMERA) is required for BLACK Video calls."
            pendingCallAction = null
        } else {
            permissionError = null
            val action = pendingCallAction
            pendingCallAction = null
            action?.invoke()
        }
    }

    fun launchWithPermissions(callType: CallType, action: () -> Unit) {
        val micGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val camGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        val needsCamera = callType == CallType.VIDEO
        if (micGranted && (!needsCamera || camGranted)) {
            permissionError = null
            action()
        } else {
            pendingRequiresCamera = needsCamera
            pendingCallAction = action
            val perms = if (needsCamera) {
                arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
            } else {
                arrayOf(Manifest.permission.RECORD_AUDIO)
            }
            permissionLauncher.launch(perms)
        }
    }

    CallsScreenContent(
        state = state,
        permissionError = permissionError,
        onBack = onBack,
        onOpenBlackAuth = onOpenBlackAuth,
        onQueryChange = viewModel::updatePeerQuery,
        onRefresh = viewModel::refreshAll,
        onDialHandle = { callType ->
            launchWithPermissions(callType) {
                viewModel.dialHandle(state.peerSearchQuery, callType, onCallStarted)
            }
        },
        onDialPeer = { peerId, username, displayName, callType ->
            launchWithPermissions(callType) {
                viewModel.dialPeer(peerId, username, displayName, callType, onCallStarted)
            }
        }
    )
}

@Composable
fun CallsScreenContent(
    state: CallsUiState,
    permissionError: String? = null,
    onBack: () -> Unit = {},
    onOpenBlackAuth: () -> Unit = {},
    onQueryChange: (String) -> Unit = {},
    onRefresh: () -> Unit = {},
    onDialHandle: (CallType) -> Unit = {},
    onDialPeer: (peerId: String?, username: String, displayName: String, CallType) -> Unit = { _, _, _, _ -> }
) {
    val ext = LocalBlackExtendedColors.current

    Scaffold(
        containerColor = ext.voidBackground,
        topBar = {
            BlackMastheadBar(
                title = "BLACK CALLING",
                subtitle = state.blackUsername?.let {
                    "@$it · ${if (state.isBlackWsConnected) "WSS SIGNALING LIVE" else "WSS STANDBY"}"
                } ?: "BLACK WEBRTC ENGINE · TDLIB PENDING",
                showBack = true,
                onBack = onBack,
                backTestTag = "calls_back_btn",
                actions = {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("calls_refresh_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh call history and peers",
                            tint = ext.cyanAccent
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(ext.voidBackground),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!permissionError.isNullOrBlank()) {
                    item {
                        IntegrationBanner(
                            title = "Call Permission Required",
                            body = permissionError,
                            tone = BannerTone.WARNING
                        )
                    }
                }

                if (!state.statusBanner.isNullOrBlank()) {
                    item {
                        IntegrationBanner(
                            title = "Calling Notice",
                            body = state.statusBanner,
                            tone = BannerTone.INFO
                        )
                    }
                }

                // BLACK WebRTC Quick Dialer Card
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.extraLarge,
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, ext.cyanAccent.copy(alpha = 0.36f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SystemModeBadge(mode = SystemMode.BLACK)
                                    Text(
                                        text = "WebRTC Voice & Video Dialer",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                SignalPulseDot(
                                    color = if (state.isBlackWsConnected) ext.success else ext.warning,
                                    isActive = state.isBlackWsConnected
                                )
                            }

                            if (state.blackUsername == null) {
                                Text(
                                    text = "Sign in to your BLACK Mode account to discover peers and place real-time encrypted WebRTC voice & video calls.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.subtleText
                                )
                                Button(
                                    onClick = onOpenBlackAuth,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ext.cyanAccent,
                                        contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("calls_open_black_auth_btn")
                                ) {
                                    Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Sign In to BLACK Mode", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                OutlinedTextField(
                                    value = state.peerSearchQuery,
                                    onValueChange = onQueryChange,
                                    label = { Text("Peer @username or display name") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("calls_peer_handle_input")
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = { onDialHandle(CallType.VOICE) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ext.cyanAccent,
                                            contentColor = if (ext.isDark) Color(0xFF05070A) else Color.White
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("calls_dial_voice_btn")
                                    ) {
                                        Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Voice Call", fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { onDialHandle(CallType.VIDEO) },
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, ext.cyanAccent),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("calls_dial_video_btn")
                                    ) {
                                        Icon(
                                            Icons.Filled.Videocam,
                                            contentDescription = null,
                                            tint = ext.cyanAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Video Call", color = ext.cyanAccent, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                // Selectable BLACK Directory Peers when signed in
                if (state.blackUsername != null && (state.isSearchingPeers || state.searchablePeers.isNotEmpty())) {
                    item {
                        SectionHeader(
                            title = "BLACK Peers Online Directory",
                            subtitle = if (state.isSearchingPeers) "Searching BLACK backend..." else "${state.searchablePeers.size} accounts available",
                            trailing = if (state.isSearchingPeers) {
                                { CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp) }
                            } else null
                        )
                    }
                    items(state.searchablePeers, key = { "peer_${it.id}" }) { peer ->
                        CallablePeerCard(
                            peer = peer,
                            onCall = { type -> onDialPeer(peer.id, peer.username, peer.displayName, type) }
                        )
                    }
                }

                // Honest Telegram Mode Calling Status Card
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("telegram_calls_capability_card"),
                        shape = MaterialTheme.shapes.large,
                        color = ext.cardSurface,
                        border = BorderStroke(1.dp, ext.telegramAccent.copy(alpha = 0.36f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SystemModeBadge(mode = SystemMode.TELEGRAM)
                                    Text(
                                        text = "Telegram MTProto Calling",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                HonestStatusChip(
                                    label = "PENDING · NO LIBTGCALLS",
                                    accentColor = ext.warning
                                )
                            }
                            Text(
                                text = state.telegramCapability.technicalBlocker,
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.subtleText
                            )
                        }
                    }
                }

                // Call History Section
                item {
                    SectionHeader(
                        title = "BLACK Call History",
                        subtitle = if (state.isRefreshingHistory) "Syncing with BLACK server..." else "${state.history.size} recorded sessions",
                        trailing = if (state.isRefreshingHistory) {
                            { CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp) }
                        } else null
                    )
                }

                if (state.history.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.extraLarge,
                            color = ext.cardSurface,
                            border = BorderStroke(1.dp, ext.cardBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(ext.cyanAccent.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Call,
                                        contentDescription = "No calls yet",
                                        tint = ext.cyanAccent,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "No BLACK Calls Yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Completed, missed, and declined BLACK Mode WebRTC calls sync across your Room cache and PostgreSQL call_sessions table.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.subtleText,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(state.history, key = { it.callId }) { item ->
                        CallHistoryRowCard(
                            item = item,
                            onRedial = { type ->
                                onDialPeer(item.peerUserId, item.peerUsername, item.peerDisplayName, type)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CallablePeerCard(
    peer: BlackPeerUserDto,
    onCall: (CallType) -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("callable_peer_${peer.username}"),
        shape = MaterialTheme.shapes.large,
        color = ext.cardSurface,
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BlackMonogramTile(name = peer.displayName, mode = SystemMode.BLACK, sizeDp = 44)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = peer.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "@${peer.username}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.cyanAccent
                )
            }
            IconButton(
                onClick = { onCall(CallType.VOICE) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("peer_voice_call_${peer.username}")
            ) {
                Icon(Icons.Filled.Call, contentDescription = "Voice call ${peer.displayName}", tint = ext.cyanAccent)
            }
            IconButton(
                onClick = { onCall(CallType.VIDEO) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("peer_video_call_${peer.username}")
            ) {
                Icon(Icons.Filled.Videocam, contentDescription = "Video call ${peer.displayName}", tint = ext.cyanAccent)
            }
        }
    }
}

@Composable
private fun CallHistoryRowCard(
    item: CallHistoryItem,
    onRedial: (CallType) -> Unit
) {
    val ext = LocalBlackExtendedColors.current
    val isBadOutcome = item.outcome == CallOutcomeStatus.MISSED ||
        item.outcome == CallOutcomeStatus.REJECTED ||
        item.outcome == CallOutcomeStatus.FAILED ||
        item.outcome == CallOutcomeStatus.PERMISSION_DENIED
    val statusColor = when (item.outcome) {
        CallOutcomeStatus.COMPLETED -> ext.success
        CallOutcomeStatus.MISSED, CallOutcomeStatus.FAILED, CallOutcomeStatus.PERMISSION_DENIED -> ext.danger
        else -> ext.warning
    }
    val timeLabel = remember(item.startedAtEpochMs) {
        SimpleDateFormat("MMM d · HH:mm", Locale.US).format(Date(item.startedAtEpochMs))
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("call_history_card_${item.callId}"),
        shape = MaterialTheme.shapes.large,
        color = ext.cardSurface,
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BlackMonogramTile(name = item.peerDisplayName, mode = SystemMode.BLACK, sizeDp = 46)
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.peerDisplayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    HonestStatusChip(
                        label = item.outcome.label,
                        accentColor = statusColor
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (item.direction == CallDirection.OUTGOING) {
                            Icons.AutoMirrored.Filled.CallMade
                        } else {
                            Icons.AutoMirrored.Filled.CallReceived
                        },
                        contentDescription = item.direction.label,
                        tint = if (isBadOutcome) ext.danger else ext.cyanAccent,
                        modifier = Modifier.size(14.dp)
                    )
                    val durationPart = if (item.durationSeconds > 0) {
                        " · ${formatCallDurationMmSs(item.durationSeconds)}"
                    } else ""
                    Text(
                        text = "${item.callType.label}$durationPart · $timeLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.subtleText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = { onRedial(item.callType) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("call_history_redial_${item.callId}")
            ) {
                Icon(
                    imageVector = if (item.callType == CallType.VIDEO) Icons.Filled.Videocam else Icons.Filled.Call,
                    contentDescription = "Redial ${item.peerDisplayName}",
                    tint = ext.cyanAccent
                )
            }
        }
    }
}
