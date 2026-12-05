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
    val topBarSurface: Color,
    val drawerHeaderBackground: Color,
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
        divider = Color(0xFF1D2632),
        chatCanvas = Color(0xFF080C11),
        incomingBubble = Color(0xFF18222D),
        outgoingBubble = OutgoingDarkSurface,
        outgoingBorder = ElectricCyan.copy(alpha = 0.25f),
        dockSurface = GraphiteBase,
        unreadBadge = ElectricCyan,
        success = SignalEmerald,
        warning = SignalAmber,
        danger = SignalCrimson,
        subtleText = GraphiteMuted,
        topBarSurface = Color(0xFF141C25),
        drawerHeaderBackground = Color(0xFF17222E),
        isDark = true
    )
}

private val BlackOriginalDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = Color(0xFF061018),
    primaryContainer = CyanDeepTint,
    onPrimaryContainer = CyanSoft,
    secondary = TelegramIceBlue,
    onSecondary = Color(0xFF061018),
    secondaryContainer = TelegramIceTint,
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = SignalEmerald,
    onTertiary = Color(0xFF061018),
    background = BlackVoid,
    onBackground = PureSignalWhite,
    surface = GraphiteBase,
    onSurface = PureSignalWhite,
    surfaceVariant = GraphiteElevated,
    onSurfaceVariant = GraphiteMuted,
    outline = GraphiteBorder,
    outlineVariant = Color(0xFF1D2632),
    error = SignalCrimson,
    onError = Color.White
)

private val BlackOriginalLightColorScheme = lightColorScheme(
    primary = DaylightCyan,
    onPrimary = Color.White,
    primaryContainer = DaylightCyanTint,
    onPrimaryContainer = Color(0xFF00273D),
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
    outlineVariant = Color(0xFFE5EAF0),
    error = SignalCrimson,
    onError = Color.White
)

val BlackMessengerShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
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
            divider = Color(0xFF1D2632),
            chatCanvas = Color(0xFF080C11),
            incomingBubble = Color(0xFF18222D),
            outgoingBubble = OutgoingDarkSurface,
            outgoingBorder = ElectricCyan.copy(alpha = 0.25f),
            dockSurface = GraphiteBase,
            unreadBadge = ElectricCyan,
            success = SignalEmerald,
            warning = SignalAmber,
            danger = SignalCrimson,
            subtleText = GraphiteMuted,
            topBarSurface = Color(0xFF141C25),
            drawerHeaderBackground = Color(0xFF17222E),
            isDark = true
        )
    } else {
        BlackExtendedColors(
            cyanAccent = DaylightCyan,
            telegramAccent = DaylightIceBlue,
            voidBackground = DaylightSurface,
            cardSurface = DaylightSurface,
            elevatedSurface = DaylightElevated,
            cardBorder = DaylightBorder,
            divider = Color(0xFFE6ECF2),
            chatCanvas = Color(0xFFE3EBF1),
            incomingBubble = DaylightSurface,
            outgoingBubble = OutgoingLightSurface,
            outgoingBorder = DaylightCyan.copy(alpha = 0.18f),
            dockSurface = DaylightSurface,
            unreadBadge = DaylightCyan,
            success = SignalEmerald,
            warning = SignalAmber,
            danger = SignalCrimson,
            subtleText = DaylightMuted,
            topBarSurface = DaylightSurface,
            drawerHeaderBackground = Color(0xFF517DA2),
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
