package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Telegram-Aligned BLACK Dark Palette ("AMOLED Night + Telegram Sky Cyan")
val BlackVoid = Color(0xFF0A0E14)
val GraphiteBase = Color(0xFF131A22)
val GraphiteElevated = Color(0xFF1A232E)
val GraphiteHighlight = Color(0xFF222E3D)
val GraphiteBorder = Color(0xFF232F3E)

val ElectricCyan = Color(0xFF29B6F6)
val CyanSoft = Color(0xFF67E8F9)
val CyanDeepTint = Color(0xFF0B293D)
val OutgoingDarkSurface = Color(0xFF1A4B6E)

val TelegramIceBlue = Color(0xFF2AABEE)
val TelegramIceTint = Color(0xFF102A3F)

val PureSignalWhite = Color(0xFFF3F6FA)
val GraphiteMuted = Color(0xFF8A9AA9)

// Telegram-Aligned Light Palette ("Crisp White + Telegram Blue")
val DaylightCanvas = Color(0xFFF4F6F9)
val DaylightSurface = Color(0xFFFFFFFF)
val DaylightElevated = Color(0xFFE9EEF3)
val DaylightBorder = Color(0xFFDCE3EC)

val DaylightCyan = Color(0xFF2AABEE)
val DaylightCyanBright = Color(0xFF0099E5)
val DaylightCyanTint = Color(0xFFE3F4FD)
val OutgoingLightSurface = Color(0xFFE3F5FF)

val DaylightIceBlue = Color(0xFF517DA2)
val DaylightInk = Color(0xFF111827)
val DaylightMuted = Color(0xFF6B7C8D)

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
