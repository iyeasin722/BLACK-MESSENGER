package com.example.ui.calls

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.tdlib.TelegramCallPhase
import com.example.ui.theme.BlackVoid
import com.example.ui.theme.CyanDeepTint
import com.example.ui.theme.CyanSoft
import com.example.ui.theme.GraphiteBase
import com.example.ui.theme.LocalBlackExtendedColors
import com.example.ui.theme.PureSignalWhite
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal enum class CallPhaseVisualMode {
    RINGING,
    KEY_EXCHANGE,
    CONNECTING,
    ACTIVE_STEADY,
    IDLE
}

internal fun resolveCallPhaseVisualMode(
    phase: TelegramCallPhase,
    isReconnecting: Boolean
): CallPhaseVisualMode = when {
    phase == TelegramCallPhase.RINGING_INCOMING -> CallPhaseVisualMode.RINGING
    phase == TelegramCallPhase.EXCHANGING_KEYS -> CallPhaseVisualMode.KEY_EXCHANGE
    isReconnecting && phase == TelegramCallPhase.ACTIVE -> CallPhaseVisualMode.CONNECTING
    phase == TelegramCallPhase.DIALING || phase == TelegramCallPhase.CONNECTING -> CallPhaseVisualMode.CONNECTING
    phase == TelegramCallPhase.ACTIVE -> CallPhaseVisualMode.ACTIVE_STEADY
    else -> CallPhaseVisualMode.IDLE
}

private val RingExpandEasing = CubicBezierEasing(0.18f, 0.72f, 0.32f, 1f)

/**
 * Smooth alpha envelope for expanding sonar/ringing waves: quick ramp-in at the avatar perimeter
 * followed by a gentle quadratic fade-out toward the outer boundary.
 */
internal fun incomingRingWaveAlpha(progress: Float, peakAlpha: Float = 0.62f): Float {
    val p = progress.coerceIn(0f, 1f)
    val fadeInFactor = (p / 0.14f).coerceIn(0f, 1f)
    val remaining = 1f - p
    val fadeOutFactor = remaining * remaining
    return peakAlpha * fadeInFactor * fadeOutFactor
}

/**
 * Periodic handset-ring tilt cadence in degrees: lively dampened burst across the first ~46% of
 * each cycle, followed by a calm rest interval.
 */
internal fun incomingRingTiltDeg(cycleProgress: Float, maxAmplitudeDeg: Float = 15f): Float {
    val p = cycleProgress.coerceIn(0f, 1f)
    if (p >= 0.46f) return 0f
    val local = p / 0.46f
    val envelope = sin(local * PI).toFloat()
    val oscillation = sin(local * 6.0 * PI).toFloat()
    return oscillation * envelope * maxAmplitudeDeg
}

/**
 * Full-screen obsidian call backdrop with smoothly animated phase-aware ambient glow.
 */
@Composable
internal fun CallAmbientBackdropPulse(
    phase: TelegramCallPhase,
    isReconnecting: Boolean,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current
    val mode = resolveCallPhaseVisualMode(phase, isReconnecting)

    val targetTopTint = when {
        phase == TelegramCallPhase.ERROR -> lerp(BlackVoid, ext.danger, 0.22f)
        phase == TelegramCallPhase.ENDED -> GraphiteBase
        mode == CallPhaseVisualMode.RINGING -> lerp(BlackVoid, ext.success, 0.20f)
        mode == CallPhaseVisualMode.KEY_EXCHANGE -> lerp(CyanDeepTint, ext.cyanAccent, 0.22f)
        isReconnecting -> lerp(BlackVoid, ext.warning, 0.18f)
        mode == CallPhaseVisualMode.ACTIVE_STEADY -> lerp(BlackVoid, ext.success, 0.14f)
        else -> CyanDeepTint
    }
    val targetGlowAccent = when {
        phase == TelegramCallPhase.ERROR -> ext.danger
        mode == CallPhaseVisualMode.RINGING -> ext.success
        mode == CallPhaseVisualMode.KEY_EXCHANGE -> ext.cyanAccent
        isReconnecting -> ext.warning
        mode == CallPhaseVisualMode.ACTIVE_STEADY -> ext.success
        mode == CallPhaseVisualMode.CONNECTING -> ext.telegramAccent
        else -> ext.cyanAccent
    }
    val animatedTopTint by animateColorAsState(
        targetValue = targetTopTint,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "call_backdrop_top_tint"
    )
    val animatedGlowAccent by animateColorAsState(
        targetValue = targetGlowAccent,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "call_backdrop_glow_accent"
    )

    val pulseActive = mode == CallPhaseVisualMode.RINGING ||
        mode == CallPhaseVisualMode.KEY_EXCHANGE ||
        mode == CallPhaseVisualMode.CONNECTING
    val targetGlowStrength = when (mode) {
        CallPhaseVisualMode.RINGING -> 0.24f
        CallPhaseVisualMode.KEY_EXCHANGE -> 0.28f
        CallPhaseVisualMode.CONNECTING -> 0.18f
        CallPhaseVisualMode.ACTIVE_STEADY -> 0.12f
        CallPhaseVisualMode.IDLE -> 0.06f
    }
    val baseGlowAlpha by animateFloatAsState(
        targetValue = targetGlowStrength,
        animationSpec = tween(durationMillis = 360),
        label = "call_backdrop_glow_alpha"
    )

    val pulseTransition = if (pulseActive) {
        rememberInfiniteTransition(label = "call_backdrop_breath")
    } else {
        null
    }
    val breathFactor = if (pulseTransition != null) {
        val animated by pulseTransition.animateFloat(
            initialValue = 0.72f,
            targetValue = 1.18f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = if (mode == CallPhaseVisualMode.KEY_EXCHANGE) 1400 else 1900,
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "call_backdrop_breath_factor"
        )
        animated
    } else {
        1f
    }

    Box(
        modifier = modifier.background(
            Brush.verticalGradient(
                colors = listOf(
                    animatedTopTint,
                    BlackVoid,
                    lerp(BlackVoid, GraphiteBase, 0.75f)
                )
            )
        )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val spotlightCenter = Offset(x = size.width * 0.5f, y = size.height * 0.34f)
            val spotlightRadius = size.minDimension * (0.68f * breathFactor).coerceAtLeast(0.2f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        animatedGlowAccent.copy(alpha = (baseGlowAlpha * breathFactor).coerceIn(0f, 0.42f)),
                        Color.Transparent
                    ),
                    center = spotlightCenter,
                    radius = spotlightRadius
                ),
                radius = spotlightRadius,
                center = spotlightCenter
            )
        }
    }
}

/**
 * GPU-friendly avatar ring stage switching smoothly between:
 * - Staggered 3-wave emerald/cyan sonar rings for [TelegramCallPhase.RINGING_INCOMING]
 * - Counter-rotating dual cryptographic orbital arcs with orbiting key nodes for [TelegramCallPhase.EXCHANGING_KEYS]
 * - Calm dual sonar waves for dialing, connecting, or reconnecting states
 * - A one-shot settled burst ring when transitioning out of key exchange
 */
@Composable
internal fun CallAvatarAnimationRing(
    phase: TelegramCallPhase,
    isReconnecting: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    innerRadiusFraction: Float,
    modifier: Modifier = Modifier
) {
    val mode = resolveCallPhaseVisualMode(phase, isReconnecting)
    val animatedPrimary by animateColorAsState(
        targetValue = primaryColor,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "call_ring_primary_color"
    )
    val animatedSecondary by animateColorAsState(
        targetValue = secondaryColor,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "call_ring_secondary_color"
    )
    val auraAlpha by animateFloatAsState(
        targetValue = when (mode) {
            CallPhaseVisualMode.RINGING -> 0.28f
            CallPhaseVisualMode.KEY_EXCHANGE -> 0.32f
            CallPhaseVisualMode.CONNECTING -> 0.20f
            CallPhaseVisualMode.ACTIVE_STEADY -> 0.16f
            CallPhaseVisualMode.IDLE -> 0f
        },
        animationSpec = tween(durationMillis = 340),
        label = "call_ring_aura_alpha"
    )

    // One-shot verification lock-in ring burst after exiting EXCHANGING_KEYS
    var previousPhase by remember { mutableStateOf(phase) }
    val settledBurst = remember { Animatable(1f) }
    LaunchedEffect(phase) {
        val leftKeyExchange = previousPhase == TelegramCallPhase.EXCHANGING_KEYS &&
            (phase == TelegramCallPhase.ACTIVE || phase == TelegramCallPhase.CONNECTING)
        previousPhase = phase
        if (leftKeyExchange) {
            settledBurst.snapTo(0f)
            settledBurst.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 540, easing = RingExpandEasing)
            )
        }
    }

    val ringingDesc = stringResource(R.string.call_ringing_indicator_desc)
    val keyExchangeDesc = stringResource(R.string.call_key_exchange_badge_desc)
    val connectingDesc = stringResource(R.string.call_connecting_indicator_desc)

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        // Persistent soft ambient aura directly behind the avatar halo
        Canvas(modifier = Modifier.fillMaxSize()) {
            val maxR = size.minDimension / 2f
            if (maxR <= 0f) return@Canvas
            val innerR = maxR * innerRadiusFraction.coerceIn(0.3f, 0.85f)
            if (auraAlpha > 0.005f) {
                val auraR = (innerR + (maxR - innerR) * 0.72f).coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            animatedPrimary.copy(alpha = auraAlpha),
                            animatedPrimary.copy(alpha = auraAlpha * 0.22f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = auraR
                    ),
                    radius = auraR,
                    center = center
                )
            }
            val burst = settledBurst.value
            if (burst in 0.001f..0.995f) {
                val burstR = innerR + (maxR - innerR) * burst
                val burstAlpha = (1f - burst) * 0.78f
                drawCircle(
                    color = animatedPrimary.copy(alpha = burstAlpha),
                    radius = burstR,
                    center = center,
                    style = Stroke(width = (3.2f - 1.6f * burst).dp.toPx())
                )
            }
        }

        // Incoming call: 3 staggered concentric pulse rings
        AnimatedVisibility(
            visible = mode == CallPhaseVisualMode.RINGING,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(200)) + scaleOut(targetScale = 1.06f, animationSpec = tween(200)),
            modifier = Modifier.fillMaxSize()
        ) {
            RingingPulseRingsLayer(
                primaryColor = animatedPrimary,
                secondaryColor = animatedSecondary,
                innerRadiusFraction = innerRadiusFraction,
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = ringingDesc }
                    .testTag("call_ringing_pulse_rings")
            )
        }

        // Key exchange: dual counter-rotating orbital arcs + orbiting key nodes
        AnimatedVisibility(
            visible = mode == CallPhaseVisualMode.KEY_EXCHANGE,
            enter = fadeIn(tween(260)) + scaleIn(
                initialScale = 0.84f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 380f)
            ),
            exit = fadeOut(tween(200)) + scaleOut(targetScale = 1.08f, animationSpec = tween(200)),
            modifier = Modifier.fillMaxSize()
        ) {
            KeyExchangeOrbitalLayer(
                primaryColor = animatedPrimary,
                secondaryColor = animatedSecondary,
                innerRadiusFraction = innerRadiusFraction,
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = keyExchangeDesc }
                    .testTag("call_key_exchange_ring")
            )
        }

        // Dialing / connecting / reconnecting: 2 calm sonar waves
        AnimatedVisibility(
            visible = mode == CallPhaseVisualMode.CONNECTING,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(200)),
            modifier = Modifier.fillMaxSize()
        ) {
            ConnectingPulseRingsLayer(
                color = animatedPrimary,
                innerRadiusFraction = innerRadiusFraction,
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = connectingDesc }
                    .testTag("call_connecting_pulse_rings")
            )
        }
    }
}

@Composable
private fun RingingPulseRingsLayer(
    primaryColor: Color,
    secondaryColor: Color,
    innerRadiusFraction: Float,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "incoming_ringing_waves")
    val durationMs = 1950
    val wave0 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_wave_0"
    )
    val wave1 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
            initialStartOffset = StartOffset(durationMs / 3, StartOffsetType.FastForward)
        ),
        label = "ring_wave_1"
    )
    val wave2 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
            initialStartOffset = StartOffset((durationMs * 2) / 3, StartOffsetType.FastForward)
        ),
        label = "ring_wave_2"
    )
    val coreBloom by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs / 2, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ring_core_bloom"
    )

    Canvas(modifier = modifier) {
        val maxR = size.minDimension / 2f
        if (maxR <= 0f) return@Canvas
        val innerR = maxR * innerRadiusFraction.coerceIn(0.3f, 0.85f)
        val travel = (maxR - innerR - 2.dp.toPx()).coerceAtLeast(1f)

        // Subtle rhythmic perimeter halo matching incoming cadence
        val haloRadius = (innerR + travel * (0.20f + 0.14f * coreBloom)).coerceAtLeast(1f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryColor.copy(alpha = 0.22f * coreBloom),
                    Color.Transparent
                ),
                center = center,
                radius = haloRadius
            ),
            radius = haloRadius,
            center = center
        )

        val waves = floatArrayOf(wave0, wave1, wave2)
        for (raw in waves) {
            val eased = RingExpandEasing.transform(raw)
            val alpha = incomingRingWaveAlpha(raw, peakAlpha = 0.68f)
            if (alpha <= 0.005f) continue
            val radius = innerR + travel * eased
            val tint = lerp(primaryColor, secondaryColor, eased * 0.42f)
            val crispStroke = (2.2f - 0.9f * eased).dp.toPx()

            // Soft outer glow stroke
            drawCircle(
                color = tint.copy(alpha = alpha * 0.26f),
                radius = radius,
                center = center,
                style = Stroke(width = crispStroke * 2.8f)
            )
            // Crisp inner ring
            drawCircle(
                color = tint.copy(alpha = alpha),
                radius = radius,
                center = center,
                style = Stroke(width = crispStroke)
            )
        }
    }
}

@Composable
private fun KeyExchangeOrbitalLayer(
    primaryColor: Color,
    secondaryColor: Color,
    innerRadiusFraction: Float,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "key_exchange_orbital")
    val outerAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "key_outer_angle"
    )
    val innerAngle by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1850, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "key_inner_angle"
    )
    val scanWave by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1650, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "key_scan_wave"
    )
    val glowPulse by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "key_glow_pulse"
    )
    val density = LocalDensity.current
    val dashEffect = remember(density) {
        with(density) {
            PathEffect.dashPathEffect(
                intervals = floatArrayOf(5.dp.toPx(), 4.dp.toPx()),
                phase = 0f
            )
        }
    }

    Canvas(modifier = modifier) {
        val maxR = size.minDimension / 2f
        if (maxR <= 0f) return@Canvas
        val innerR = maxR * innerRadiusFraction.coerceIn(0.3f, 0.85f)
        val band = (maxR - innerR - 4.dp.toPx()).coerceAtLeast(6.dp.toPx())
        val outerOrbitalR = innerR + band * 0.82f
        val innerOrbitalR = innerR + band * 0.40f

        // Subtle verification pulse wave crossing between inner and outer orbits
        val waveEased = RingExpandEasing.transform(scanWave)
        val waveAlpha = incomingRingWaveAlpha(scanWave, peakAlpha = 0.36f)
        if (waveAlpha > 0.005f) {
            drawCircle(
                color = primaryColor.copy(alpha = waveAlpha),
                radius = innerR + band * 0.96f * waveEased,
                center = center,
                style = Stroke(width = 1.4.dp.toPx())
            )
        }

        // Precision outer guide rail
        drawCircle(
            color = primaryColor.copy(alpha = 0.14f),
            radius = outerOrbitalR,
            center = center,
            style = Stroke(width = 1.dp.toPx())
        )

        // Outer clockwise segmented cryptographic arcs (3 symmetric arcs)
        val outerTopLeft = Offset(center.x - outerOrbitalR, center.y - outerOrbitalR)
        val outerSize = Size(outerOrbitalR * 2f, outerOrbitalR * 2f)
        val outerStrokePx = 2.6.dp.toPx()
        val outerGlowPx = 6.2.dp.toPx()
        for (i in 0 until 3) {
            val start = outerAngle + i * 120f
            drawArc(
                color = primaryColor.copy(alpha = 0.22f * glowPulse),
                startAngle = start,
                sweepAngle = 74f,
                useCenter = false,
                topLeft = outerTopLeft,
                size = outerSize,
                style = Stroke(width = outerGlowPx, cap = StrokeCap.Round)
            )
            drawArc(
                color = primaryColor.copy(alpha = 0.92f * glowPulse),
                startAngle = start,
                sweepAngle = 74f,
                useCenter = false,
                topLeft = outerTopLeft,
                size = outerSize,
                style = Stroke(width = outerStrokePx, cap = StrokeCap.Round)
            )
        }

        // Inner counter-clockwise dashed handshake arcs (2 opposing arcs)
        val innerTopLeft = Offset(center.x - innerOrbitalR, center.y - innerOrbitalR)
        val innerSize = Size(innerOrbitalR * 2f, innerOrbitalR * 2f)
        for (i in 0 until 2) {
            val start = innerAngle + i * 180f
            drawArc(
                color = secondaryColor.copy(alpha = 0.80f * glowPulse),
                startAngle = start,
                sweepAngle = 118f,
                useCenter = false,
                topLeft = innerTopLeft,
                size = innerSize,
                style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, pathEffect = dashEffect)
            )
        }

        // Two opposing orbiting outer key-node dots (dual-party handshake)
        val outerNodeGlowR = 6.dp.toPx() * (0.9f + 0.2f * glowPulse)
        val outerNodeCoreR = 3.dp.toPx()
        for (i in 0 until 2) {
            val rad = Math.toRadians((outerAngle + 37f + i * 180f).toDouble())
            val nodePos = Offset(
                x = center.x + (cos(rad) * outerOrbitalR).toFloat(),
                y = center.y + (sin(rad) * outerOrbitalR).toFloat()
            )
            drawCircle(
                color = CyanSoft.copy(alpha = 0.45f * glowPulse),
                radius = outerNodeGlowR,
                center = nodePos
            )
            drawCircle(
                color = PureSignalWhite,
                radius = outerNodeCoreR,
                center = nodePos
            )
        }

        // Two opposing smaller counter-orbiting inner nodes
        val innerNodeR = 2.2.dp.toPx()
        for (i in 0 until 2) {
            val rad = Math.toRadians((innerAngle + 59f + i * 180f).toDouble())
            val nodePos = Offset(
                x = center.x + (cos(rad) * innerOrbitalR).toFloat(),
                y = center.y + (sin(rad) * innerOrbitalR).toFloat()
            )
            drawCircle(
                color = secondaryColor.copy(alpha = 0.95f),
                radius = innerNodeR,
                center = nodePos
            )
        }
    }
}

@Composable
private fun ConnectingPulseRingsLayer(
    color: Color,
    innerRadiusFraction: Float,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "connecting_sonar_waves")
    val durationMs = 2300
    val wave0 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "connect_wave_0"
    )
    val wave1 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
            initialStartOffset = StartOffset(durationMs / 2, StartOffsetType.FastForward)
        ),
        label = "connect_wave_1"
    )

    Canvas(modifier = modifier) {
        val maxR = size.minDimension / 2f
        if (maxR <= 0f) return@Canvas
        val innerR = maxR * innerRadiusFraction.coerceIn(0.3f, 0.85f)
        val travel = (maxR - innerR - 2.dp.toPx()).coerceAtLeast(1f)
        val waves = floatArrayOf(wave0, wave1)
        for (raw in waves) {
            val eased = RingExpandEasing.transform(raw)
            val alpha = incomingRingWaveAlpha(raw, peakAlpha = 0.48f)
            if (alpha <= 0.005f) continue
            drawCircle(
                color = color.copy(alpha = alpha),
                radius = innerR + travel * eased,
                center = center,
                style = Stroke(width = 1.8.dp.toPx())
            )
        }
    }
}

/**
 * Compact animated key emblem anchored on the avatar rim while [TelegramCallPhase.EXCHANGING_KEYS]
 * is active. Non-interactive status indicator.
 */
@Composable
internal fun KeyExchangeAvatarBadge(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current
    val badgeDesc = stringResource(R.string.call_key_exchange_badge_desc)

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)) + scaleIn(
            initialScale = 0.52f,
            animationSpec = spring(dampingRatio = 0.60f, stiffness = 420f)
        ),
        exit = fadeOut(tween(170)) + scaleOut(targetScale = 0.62f, animationSpec = tween(170)),
        modifier = modifier
    ) {
        val transition = rememberInfiniteTransition(label = "key_badge_pulse")
        val tilt by transition.animateFloat(
            initialValue = -10f,
            targetValue = 10f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 780, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "key_badge_tilt"
        )
        val borderAlpha by transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 780, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "key_badge_border"
        )

        Surface(
            modifier = Modifier
                .size(32.dp)
                .testTag("call_key_exchange_badge"),
            shape = CircleShape,
            color = GraphiteBase,
            border = BorderStroke(1.6.dp, ext.cyanAccent.copy(alpha = borderAlpha)),
            shadowElevation = 6.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Key,
                    contentDescription = badgeDesc,
                    tint = ext.cyanAccent,
                    modifier = Modifier
                        .size(17.dp)
                        .graphicsLayer { rotationZ = tilt }
                )
            }
        }
    }
}

/**
 * Dual staggered expanding pulse ring drawn behind the incoming call Accept button without
 * changing button layout bounds or touch targets.
 */
@Composable
internal fun AcceptButtonPulseHalo(
    color: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "accept_btn_pulse")
    val durationMs = 1550
    val wave0 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "accept_wave_0"
    )
    val wave1 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
            initialStartOffset = StartOffset(durationMs / 2, StartOffsetType.FastForward)
        ),
        label = "accept_wave_1"
    )

    Canvas(
        modifier = modifier.testTag("call_accept_pulse_halo")
    ) {
        val baseR = size.minDimension / 2f
        if (baseR <= 0f) return@Canvas
        val waves = floatArrayOf(wave0, wave1)
        for (raw in waves) {
            val eased = RingExpandEasing.transform(raw)
            val alpha = incomingRingWaveAlpha(raw, peakAlpha = 0.72f)
            if (alpha <= 0.005f) continue
            drawCircle(
                color = color.copy(alpha = alpha),
                radius = baseR * (0.98f + 0.22f * eased),
                center = center,
                style = Stroke(width = (2.dp.toPx() * (1f - 0.4f * eased)).coerceAtLeast(1f))
            )
        }
    }
}

/**
 * Top E2E encryption status pill that pulses and shifts to the key-exchange icon/label during
 * [TelegramCallPhase.EXCHANGING_KEYS].
 */
@Composable
internal fun CallEncryptionHeaderBadge(
    phase: TelegramCallPhase,
    modifier: Modifier = Modifier
) {
    val ext = LocalBlackExtendedColors.current
    val isExchanging = phase == TelegramCallPhase.EXCHANGING_KEYS
    val iconTint by animateColorAsState(
        targetValue = if (isExchanging) ext.cyanAccent else ext.success,
        animationSpec = tween(durationMillis = 300),
        label = "e2e_badge_tint"
    )
    val pulseTransition = if (isExchanging) {
        rememberInfiniteTransition(label = "e2e_badge_pulse")
    } else {
        null
    }
    val iconScale = if (pulseTransition != null) {
        val s by pulseTransition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.18f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 720, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "e2e_icon_scale"
        )
        s
    } else {
        1f
    }
    val borderColor by animateColorAsState(
        targetValue = if (isExchanging) ext.cyanAccent.copy(alpha = 0.62f) else PureSignalWhite.copy(alpha = 0.14f),
        animationSpec = tween(durationMillis = 300),
        label = "e2e_badge_border"
    )

    val e2eLabel = stringResource(R.string.call_badge_e2e_voip)
    val exchangingLabel = stringResource(R.string.call_badge_exchanging_keys)
    val keyDesc = stringResource(R.string.call_key_exchange_badge_desc)

    Surface(
        modifier = modifier
            .semantics(mergeDescendants = true) {}
            .testTag("call_encryption_badge"),
        shape = RoundedCornerShape(50),
        color = if (isExchanging) ext.cyanAccent.copy(alpha = 0.12f) else PureSignalWhite.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (isExchanging) Icons.Filled.Key else Icons.Filled.Lock,
                contentDescription = if (isExchanging) keyDesc else e2eLabel,
                tint = iconTint,
                modifier = Modifier
                    .size(14.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
            )
            AnimatedContent(
                targetState = isExchanging,
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                label = "e2e_badge_label"
            ) { exchanging ->
                Text(
                    text = if (exchanging) exchangingLabel else e2eLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (exchanging) CyanSoft else PureSignalWhite.copy(alpha = 0.90f),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
