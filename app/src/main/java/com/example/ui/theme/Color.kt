package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// BLACK MESSENGER Signature Dark Palette ("Obsidian Black, Dark Grey & Electric Cyan")
val BlackVoid = Color(0xFF050505)
val GraphiteBase = Color(0xFF121212)
val GraphiteElevated = Color(0xFF1B1B1F)
val GraphiteHighlight = Color(0xFF242429)
val GraphiteBorder = Color(0xFF26262C)

val ElectricCyan = Color(0xFF2F81F7)
val CyanSoft = Color(0xFF93C5FD)
val CyanDeepTint = Color(0xFF0A1D3D)
val OutgoingDarkSurface = Color(0xFF102A52)

val TelegramIceBlue = Color(0xFF38BDF8)
val TelegramIceTint = Color(0xFF092038)

val PureSignalWhite = Color(0xFFF5F7FA)
val GraphiteMuted = Color(0xFF8E949E)

// Official Blue-Aligned Light Palette ("Crisp White + Sapphire Blue")
val DaylightCanvas = Color(0xFFF4F6FA)
val DaylightSurface = Color(0xFFFFFFFF)
val DaylightElevated = Color(0xFFEAF0F8)
val DaylightBorder = Color(0xFFD8E2EF)

val DaylightCyan = Color(0xFF1D63ED)
val DaylightCyanBright = Color(0xFF1551C9)
val DaylightCyanTint = Color(0xFFE5EEFF)
val OutgoingLightSurface = Color(0xFFE6F0FF)

val DaylightIceBlue = Color(0xFF2563EB)
val DaylightInk = Color(0xFF0F172A)
val DaylightMuted = Color(0xFF64748B)

// Semantic Signal Tokens
val SignalEmerald = Color(0xFF22C55E)
val SignalAmber = Color(0xFFF59E0B)
val SignalCrimson = Color(0xFFEF4444)

// Classic Telegram Avatar Gradient Pairs (top -> bottom)
val TelegramAvatarGradientPairs: List<Pair<Color, Color>> = listOf(
    Color(0xFFFF885E) to Color(0xFFE55039),
    Color(0xFF72D5FD) to Color(0xFF2A9EF1),
    Color(0xFFA0DE7E) to Color(0xFF4FB356),
    Color(0xFF9F8BFF) to Color(0xFF6C5CE7),
    Color(0xFFFFCD6A) to Color(0xFFE88B38),
    Color(0xFF66D3E8) to Color(0xFF16A0B8),
    Color(0xFFFF7EB3) to Color(0xFFD63B7A)
)

val BlackMonogramSwatches = TelegramAvatarGradientPairs.map { it.second }
