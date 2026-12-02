package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.core.model.ThemePreference

@Immutable
data class BlackExtendedColors(
    val cyanAccent: Color,
    val telegramAccent: Color,
    val voidBackground: Color,
    val cardSurface: Color,
    val elevatedSurface: Color,
    val cardBorder: Color,
    val divider: Color,
    val chatCanvas: Color,
    val incomingBubble: Color,
    val outgoingBubble: Color,
    val outgoingBorder: Color,
    val dockSurface: Color,
    val unreadBadge: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val subtleText: Color,
    val isDark: Boolean
)

val LocalBlackExtendedColors = staticCompositionLocalOf {
    BlackExtendedColors(
        cyanAccent = ElectricCyan,
        telegramAccent = TelegramIceBlue,
        voidBackground = BlackVoid,
        cardSurface = GraphiteBase,
        elevatedSurface = GraphiteElevated,
        cardBorder = GraphiteBorder,
        divider = Color(0xFF1A222E),
        chatCanvas = BlackVoid,
        incomingBubble = GraphiteElevated,
        outgoingBubble = OutgoingDarkSurface,
        outgoingBorder = ElectricCyan.copy(alpha = 0.42f),
        dockSurface = GraphiteElevated,
        unreadBadge = ElectricCyan,
        success = SignalEmerald,
        warning = SignalAmber,
        danger = SignalCrimson,
        subtleText = GraphiteMuted,
        isDark = true
    )
}

private val BlackOriginalDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = BlackVoid,
    primaryContainer = CyanDeepTint,
    onPrimaryContainer = CyanSoft,
    secondary = TelegramIceBlue,
    onSecondary = BlackVoid,
    secondaryContainer = TelegramIceTint,
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = SignalEmerald,
    onTertiary = BlackVoid,
    background = BlackVoid,
    onBackground = PureSignalWhite,
    surface = GraphiteBase,
    onSurface = PureSignalWhite,
    surfaceVariant = GraphiteElevated,
    onSurfaceVariant = GraphiteMuted,
    outline = GraphiteBorder,
    outlineVariant = Color(0xFF1A222E),
    error = SignalCrimson,
    onError = Color.White
)

private val BlackOriginalLightColorScheme = lightColorScheme(
    primary = DaylightCyan,
    onPrimary = Color.White,
    primaryContainer = DaylightCyanTint,
    onPrimaryContainer = Color(0xFF00262D),
    secondary = DaylightIceBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF082F49),
    tertiary = SignalEmerald,
    onTertiary = Color.White,
    background = DaylightCanvas,
    onBackground = DaylightInk,
    surface = DaylightSurface,
    onSurface = DaylightInk,
    surfaceVariant = DaylightElevated,
    onSurfaceVariant = DaylightMuted,
    outline = DaylightBorder,
    outlineVariant = Color(0xFFE1E8F0),
    error = SignalCrimson,
    onError = Color.White
)

val BlackMessengerShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun BlackMessengerTheme(
    themePreference: ThemePreference = ThemePreference.DARK,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themePreference) {
        ThemePreference.SYSTEM -> systemDark
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
    }

    val colorScheme = if (useDark) {
        BlackOriginalDarkColorScheme
    } else {
        BlackOriginalLightColorScheme
    }

    val extendedColors = if (useDark) {
        BlackExtendedColors(
            cyanAccent = ElectricCyan,
            telegramAccent = TelegramIceBlue,
            voidBackground = BlackVoid,
            cardSurface = GraphiteBase,
            elevatedSurface = GraphiteElevated,
            cardBorder = GraphiteBorder,
            divider = Color(0xFF1A222E),
            chatCanvas = BlackVoid,
            incomingBubble = GraphiteElevated,
            outgoingBubble = OutgoingDarkSurface,
            outgoingBorder = ElectricCyan.copy(alpha = 0.42f),
            dockSurface = GraphiteElevated,
            unreadBadge = ElectricCyan,
            success = SignalEmerald,
            warning = SignalAmber,
            danger = SignalCrimson,
            subtleText = GraphiteMuted,
            isDark = true
        )
    } else {
        BlackExtendedColors(
            cyanAccent = DaylightCyan,
            telegramAccent = DaylightIceBlue,
            voidBackground = DaylightCanvas,
            cardSurface = DaylightSurface,
            elevatedSurface = DaylightElevated,
            cardBorder = DaylightBorder,
            divider = Color(0xFFE1E8F0),
            chatCanvas = DaylightCanvas,
            incomingBubble = DaylightSurface,
            outgoingBubble = OutgoingLightSurface,
            outgoingBorder = DaylightCyan.copy(alpha = 0.35f),
            dockSurface = DaylightSurface,
            unreadBadge = DaylightCyan,
            success = SignalEmerald,
            warning = SignalAmber,
            danger = SignalCrimson,
            subtleText = DaylightMuted,
            isDark = false
        )
    }

    CompositionLocalProvider(LocalBlackExtendedColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BlackMessengerTypography,
            shapes = BlackMessengerShapes,
            content = content
        )
    }
}
