package com.example.ui.calls

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.BlackMonogramTile
import com.example.core.designsystem.SignalPulseDot
import com.example.tdlib.ActiveCallUi
import com.example.tdlib.TelegramCallPhase
import com.example.ui.theme.LocalBlackExtendedColors
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Telegram-inspired central call stage featuring concentric pulse ripples around the peer avatar,
 * display name, call modality indicator, and tabular live duration timer.
 */
@Composable
internal fun CallAvatarPulseStage(
    call: ActiveCallUi,
    showAvatar: Boolean,
    nowMs: Long,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current
    val transition = rememberInfiniteTransition(label = "tg_call_avatar_pulse")

    val breathTarget = when {
        call.phase == TelegramCallPhase.RINGING_INCOMING -> 1.052f
        call.phase == TelegramCallPhase.EXCHANGING_KEYS -> 1.028f
        call.phase == TelegramCallPhase.ACTIVE && !call.isReconnecting -> 1.018f
        else -> 1.036f
    }
    val breathDurationMs = when (call.phase) {
        TelegramCallPhase.RINGING_INCOMING -> 975
        TelegramCallPhase.EXCHANGING_KEYS -> 1100
        TelegramCallPhase.ACTIVE -> 1600
        else -> 1300
    }
    val breathScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = breathTarget,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = breathDurationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath_scale"
    )
    val keyBorderPulse by transition.animateFloat(
        initialValue = 0.34f,
        targetValue = 0.78f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 860, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "key_border_pulse"
    )

    val phasePopScale = remember { Animatable(1f) }
    var lastPopPhase by remember { mutableStateOf(call.phase) }
    LaunchedEffect(call.phase) {
        val shouldPop = lastPopPhase != call.phase &&
            (call.phase == TelegramCallPhase.EXCHANGING_KEYS || call.phase == TelegramCallPhase.ACTIVE)
        lastPopPhase = call.phase
        if (shouldPop) {
            phasePopScale.snapTo(0.94f)
            phasePopScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.58f, stiffness = 360f)
            )
        }
    }

    val targetRingColor = when {
        call.isReconnecting -> ext.warning
        call.phase == TelegramCallPhase.ACTIVE -> ext.success
        call.phase == TelegramCallPhase.RINGING_INCOMING -> ext.success
        call.phase == TelegramCallPhase.EXCHANGING_KEYS -> ext.cyanAccent
        else -> ext.cyanAccent
    }
    val secondaryRingColor = when {
        call.isReconnecting -> ext.cyanAccent
        call.phase == TelegramCallPhase.RINGING_INCOMING -> ext.cyanAccent
        call.phase == TelegramCallPhase.EXCHANGING_KEYS -> ext.success
        else -> ext.telegramAccent
    }
    val ringColor by animateColorAsState(
        targetValue = targetRingColor,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "avatar_ring_color"
    )

    val rippleStageDp = if (compact) 138.dp else 212.dp
    val avatarHaloDp = if (compact) 94.dp else 134.dp
    val monogramSizeDp = if (compact) 84 else 120
    val innerRadiusFraction = avatarHaloDp.value / rippleStageDp.value

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
    ) {
        if (showAvatar) {
            Box(
                modifier = Modifier.size(rippleStageDp),
                contentAlignment = Alignment.Center
            ) {
                CallAvatarAnimationRing(
                    phase = call.phase,
                    isReconnecting = call.isReconnecting,
                    primaryColor = targetRingColor,
                    secondaryColor = secondaryRingColor,
                    innerRadiusFraction = innerRadiusFraction,
                    modifier = Modifier.fillMaxSize()
                )

                val combinedScale = breathScale * phasePopScale.value
                Box(
                    modifier = Modifier
                        .size(avatarHaloDp)
                        .graphicsLayer {
                            scaleX = combinedScale
                            scaleY = combinedScale
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(ringColor.copy(alpha = 0.14f))
                            .border(
                                width = if (call.phase == TelegramCallPhase.EXCHANGING_KEYS) 2.2.dp else 2.dp,
                                color = ringColor.copy(
                                    alpha = if (call.phase == TelegramCallPhase.EXCHANGING_KEYS) {
                                        keyBorderPulse
                                    } else {
                                        0.58f
                                    }
                                ),
                                shape = CircleShape
                            )
                            .testTag("call_peer_avatar"),
                        contentAlignment = Alignment.Center
                    ) {
                        BlackMonogramTile(
                            name = call.peerName,
                            sizeDp = monogramSizeDp,
                            photoPath = call.peerPhotoPath
                        )
                    }

                    KeyExchangeAvatarBadge(
                        visible = call.phase == TelegramCallPhase.EXCHANGING_KEYS,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 2.dp, y = 2.dp)
                    )
                }
            }
        }

        Text(
            text = call.peerName,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("call_peer_name")
        )

        val timerText = call.connectedAtEpochMs?.let { started ->
            if (call.phase == TelegramCallPhase.ACTIVE) {
                formatCallDuration((nowMs - started) / 1000L)
            } else {
                null
            }
        }
        val statusLabel = when {
            call.isReconnecting -> "Reconnecting C++ media..."
            timerText != null -> timerText
            else -> call.statusSubtitle.ifBlank {
                when (call.phase) {
                    TelegramCallPhase.DIALING -> "Requesting Telegram call..."
                    TelegramCallPhase.RINGING_INCOMING ->
                        if (call.isVideo) "Incoming Telegram Video Call" else "Incoming Telegram Voice Call"
                    TelegramCallPhase.EXCHANGING_KEYS -> "Exchanging encryption keys..."
                    TelegramCallPhase.CONNECTING -> "Connecting encrypted media..."
                    TelegramCallPhase.ACTIVE -> "00:00"
                    TelegramCallPhase.ENDED -> "Call ended"
                    TelegramCallPhase.ERROR -> "Call failed"
                }
            }
        }

        val targetStatusAccent = when {
            call.isReconnecting -> ext.warning
            call.phase == TelegramCallPhase.ACTIVE -> ext.success
            call.phase == TelegramCallPhase.RINGING_INCOMING -> ext.success
            else -> ext.cyanAccent
        }
        val statusAccent by animateColorAsState(
            targetValue = targetStatusAccent,
            animationSpec = tween(durationMillis = 300),
            label = "status_accent"
        )
        val statusBorderColor = when {
            call.phase == TelegramCallPhase.EXCHANGING_KEYS -> statusAccent.copy(alpha = keyBorderPulse)
            call.isReconnecting || call.phase == TelegramCallPhase.ACTIVE -> statusAccent.copy(alpha = 0.42f)
            call.phase == TelegramCallPhase.RINGING_INCOMING -> statusAccent.copy(alpha = 0.32f)
            else -> Color.White.copy(alpha = 0.12f)
        }
        val statusTextColor by animateColorAsState(
            targetValue = if (call.isReconnecting || call.phase == TelegramCallPhase.ACTIVE) {
                statusAccent
            } else {
                Color.White.copy(alpha = 0.92f)
            },
            animationSpec = tween(durationMillis = 260),
            label = "status_text_color"
        )

        Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.42f),
            border = BorderStroke(1.dp, statusBorderColor),
            modifier = Modifier
                .semantics(mergeDescendants = true) {}
                .testTag("call_status_timer")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SignalPulseDot(
                    color = statusAccent,
                    isActive = true
                )
                val isTickingTimer = call.phase == TelegramCallPhase.ACTIVE && !call.isReconnecting && timerText != null
                AnimatedContent(
                    targetState = statusLabel,
                    contentKey = { label -> if (isTickingTimer) "active_timer" else label },
                    transitionSpec = {
                        (fadeIn(tween(200)) + slideInVertically(tween(200)) { it / 4 }) togetherWith
                            (fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 4 })
                    },
                    label = "call_status_label_transition"
                ) { animatedLabel ->
                    Text(
                        text = animatedLabel,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = statusTextColor,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Telegram-inspired incoming call action bar supporting both:
 * - Dragging the center handle left to Decline or right to Answer
 * - Direct one-tap Decline / Accept end buttons for accessibility and quick interaction
 */
@Composable
internal fun IncomingCallSwipeBar(
    isVideo: Boolean,
    onDecline: () -> Unit,
    onAccept: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val dragOffsetPx = remember { Animatable(0f) }
    var triggered by remember { mutableStateOf(false) }

    val transition = rememberInfiniteTransition(label = "incoming_chevron_pulse")
    val chevronInnerAlpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 820, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "incoming_chevrons_inner"
    )
    val chevronOuterAlpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 820, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
            initialStartOffset = StartOffset(210, StartOffsetType.FastForward)
        ),
        label = "incoming_chevrons_outer"
    )
    val thumbPulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "incoming_thumb_pulse"
    )
    val ringCycle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "incoming_ring_tilt"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 360.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.10f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                .padding(horizontal = 7.dp)
                .testTag("call_incoming_slider"),
            contentAlignment = Alignment.Center
        ) {
            val thumbSize = 58.dp
            val maxTravelPx = with(density) { ((maxWidth - thumbSize) / 2f).toPx().coerceAtLeast(1f) }
            val thresholdPx = maxTravelPx * 0.68f
            val progress = (dragOffsetPx.value / maxTravelPx).coerceIn(-1f, 1f)

            // Dynamic color wash when dragging left (decline) or right (accept)
            if (abs(progress) > 0.04f) {
                val washColor = if (progress > 0f) ext.success else ext.danger
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(CircleShape)
                        .background(washColor.copy(alpha = abs(progress) * 0.30f))
                )
            }

            // Left Decline target (tappable OR slide-left target)
            Surface(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(thumbSize)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .testTag("call_decline_btn")
                    .clickable(enabled = !triggered) {
                        triggered = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onDecline()
                    },
                shape = CircleShape,
                color = ext.danger
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.CallEnd,
                        contentDescription = "Decline call",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            // Directional chevrons with staggered outward wave
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 66.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(modifier = Modifier.graphicsLayer { alpha = 1f - progress.coerceAtLeast(0f) }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = null,
                        tint = ext.danger.copy(alpha = 0.92f),
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer { alpha = chevronOuterAlpha }
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = null,
                        tint = ext.danger.copy(alpha = 0.65f),
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer { alpha = chevronInnerAlpha }
                    )
                }
                Row(modifier = Modifier.graphicsLayer { alpha = 1f + progress.coerceAtMost(0f) }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = ext.success.copy(alpha = 0.65f),
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer { alpha = chevronInnerAlpha }
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = ext.success.copy(alpha = 0.92f),
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer { alpha = chevronOuterAlpha }
                    )
                }
            }

            // Right Accept target (tappable OR slide-right target) with expanding pulse halo
            Box(
                modifier = Modifier.align(Alignment.CenterEnd),
                contentAlignment = Alignment.Center
            ) {
                AcceptButtonPulseHalo(
                    color = ext.success,
                    modifier = Modifier.size(thumbSize)
                )
                Surface(
                    modifier = Modifier
                        .size(thumbSize)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .testTag("call_accept_btn")
                        .clickable(enabled = !triggered) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onAccept()
                        },
                    shape = CircleShape,
                    color = ext.success
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isVideo) Icons.Filled.Videocam else Icons.Filled.Call,
                            contentDescription = "Accept call",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            // Center draggable thumb
            val centerTint = when {
                progress > 0.25f -> ext.success
                progress < -0.25f -> ext.danger
                else -> Color.White
            }
            val centerIconTint = if (abs(progress) > 0.25f) Color.White else Color(0xFF070C14)
            val thumbScale = if (abs(progress) < 0.05f) thumbPulse else 1.05f
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset { IntOffset(dragOffsetPx.value.roundToInt(), 0) }
                    .graphicsLayer {
                        scaleX = thumbScale
                        scaleY = thumbScale
                    }
                    .size(54.dp)
                    .clip(CircleShape)
                    .pointerInput(maxTravelPx) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                scope.launch {
                                    when {
                                        dragOffsetPx.value >= thresholdPx -> {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            dragOffsetPx.animateTo(maxTravelPx, tween(140))
                                            onAccept()
                                            dragOffsetPx.snapTo(0f)
                                        }
                                        dragOffsetPx.value <= -thresholdPx -> {
                                            triggered = true
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            dragOffsetPx.animateTo(-maxTravelPx, tween(140))
                                            onDecline()
                                        }
                                        else -> {
                                            dragOffsetPx.animateTo(
                                                0f,
                                                spring(dampingRatio = 0.65f, stiffness = 420f)
                                            )
                                        }
                                    }
                                }
                            },
                            onDragCancel = {
                                scope.launch {
                                    dragOffsetPx.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = 420f))
                                }
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                if (triggered) return@detectHorizontalDragGestures
                                val next = (dragOffsetPx.value + dragAmount).coerceIn(-maxTravelPx, maxTravelPx)
                                scope.launch { dragOffsetPx.snapTo(next) }
                            }
                        )
                    },
                shape = CircleShape,
                color = centerTint,
                shadowElevation = 6.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = when {
                            progress < -0.25f -> Icons.Filled.CallEnd
                            isVideo -> Icons.Filled.Videocam
                            else -> Icons.Filled.Call
                        },
                        contentDescription = "Swipe right to accept or left to decline",
                        tint = centerIconTint,
                        modifier = Modifier
                            .size(24.dp)
                            .graphicsLayer {
                                rotationZ = if (abs(progress) < 0.05f && !isVideo) {
                                    incomingRingTiltDeg(ringCycle)
                                } else {
                                    0f
                                }
                            }
                    )
                }
            }
        }

        Text(
            text = "Swipe or tap to answer / decline",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.68f),
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Telegram-style horizontal End-Call Slider for active/outgoing calls.
 * - Dragging the red call handle >= 70% right ends the call with haptic feedback.
 * - Tapping the end destination cap (`call_end_btn`) also ends the call for accessibility/TalkBack.
 */
@Composable
internal fun CallEndSlider(
    onEndCall: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val dragPx = remember { Animatable(0f) }
    var endingTriggered by remember { mutableStateOf(false) }

    val transition = rememberInfiniteTransition(label = "end_slider_shimmer")
    val arrowWave by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "end_arrow_wave"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 328.dp)
            .height(64.dp)
            .clip(CircleShape)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        ext.danger.copy(alpha = 0.22f),
                        Color.White.copy(alpha = 0.08f)
                    )
                )
            )
            .border(1.dp, ext.danger.copy(alpha = 0.42f), CircleShape)
            .padding(4.dp)
            .testTag("call_end_slider"),
        contentAlignment = Alignment.CenterStart
    ) {
        val thumbSize = 56.dp
        val maxTravelPx = with(density) { (maxWidth - thumbSize - 8.dp).toPx().coerceAtLeast(1f) }
        val thresholdPx = maxTravelPx * 0.70f
        val progress = (dragPx.value / maxTravelPx).coerceIn(0f, 1f)

        // Progressive crimson fill behind the sliding thumb
        if (progress > 0.01f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(CircleShape)
                    .background(ext.danger.copy(alpha = 0.25f + 0.55f * progress))
            )
        }

        // Centered prompt + animated directional chevrons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 66.dp, end = 58.dp)
                .alpha((1f - progress * 1.45f).coerceIn(0f, 1f)),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Slide to end call",
                style = MaterialTheme.typography.titleSmall,
                color = Color.White.copy(alpha = 0.90f),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = arrowWave),
                modifier = Modifier.size(18.dp)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = arrowWave * 0.65f),
                modifier = Modifier.size(18.dp)
            )
        }

        // Right-end accessible hangup dock button
        Surface(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(48.dp)
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .testTag("call_end_btn")
                .semantics { contentDescription = "End Call" }
                .clickable(enabled = !endingTriggered) {
                    endingTriggered = true
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onEndCall()
                },
            shape = CircleShape,
            color = ext.danger.copy(alpha = 0.24f + 0.45f * progress),
            border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.55f))
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.CallEnd,
                    contentDescription = "End Call",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Left draggable red call-end thumb
        Surface(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset { IntOffset(dragPx.value.roundToInt(), 0) }
                .graphicsLayer {
                    val s = 1f + 0.04f * progress
                    scaleX = s
                    scaleY = s
                }
                .size(thumbSize)
                .clip(CircleShape)
                .testTag("call_end_slider_thumb")
                .pointerInput(maxTravelPx) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                if (dragPx.value >= thresholdPx && !endingTriggered) {
                                    endingTriggered = true
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    dragPx.animateTo(maxTravelPx, tween(130))
                                    onEndCall()
                                } else {
                                    dragPx.animateTo(
                                        0f,
                                        spring(dampingRatio = 0.68f, stiffness = 420f)
                                    )
                                }
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                dragPx.animateTo(0f, spring(dampingRatio = 0.68f, stiffness = 420f))
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            if (endingTriggered) return@detectHorizontalDragGestures
                            val next = (dragPx.value + dragAmount).coerceIn(0f, maxTravelPx)
                            scope.launch { dragPx.snapTo(next) }
                        }
                    )
                },
            shape = CircleShape,
            color = ext.danger,
            shadowElevation = 6.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.CallEnd,
                    contentDescription = "Slide right to end call",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
internal fun CallRoundAction(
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
            color = Color.White.copy(alpha = 0.88f)
        )
    }
}

internal fun formatCallDuration(totalSeconds: Long): String {
    val clamped = totalSeconds.coerceAtLeast(0L)
    val hours = clamped / 3600L
    val mins = (clamped % 3600L) / 60L
    val secs = clamped % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%02d:%02d:%02d", hours, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}
