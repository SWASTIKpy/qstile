package com.qstile.coloros.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class ColorOsSettingsPalette(
    val isDark: Boolean,
    val background: Color,
    val cardSurface: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val trailingText: Color,
    val accentBlue: Color,
    val switchOffTrack: Color,
    val switchThumb: Color,
    val headerBadgeHighlight: Color,
    val rowRipple: Color
)

private val DarkSettingsPalette = ColorOsSettingsPalette(
    isDark = true,
    background = Color(0xFF000000),
    cardSurface = Color(0xFF1C1C1E),
    divider = Color(0xFF2A2A2D),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFF8E8E93),
    trailingText = Color(0xFF8E8E93),
    accentBlue = Color(0xFF1B77FF),
    switchOffTrack = Color(0xFF48484A),
    switchThumb = Color(0xFFFFFFFF),
    headerBadgeHighlight = Color.White.copy(alpha = 0.14f),
    rowRipple = Color.White.copy(alpha = 0.06f)
)

private val LightSettingsPalette = ColorOsSettingsPalette(
    isDark = false,
    background = Color(0xFFF5F5F7),
    cardSurface = Color(0xFFFFFFFF),
    divider = Color(0xFFE5E5EA),
    textPrimary = Color(0xFF111111),
    textSecondary = Color(0xFF8E8E93),
    trailingText = Color(0xFF8E8E93),
    accentBlue = Color(0xFF1B77FF),
    switchOffTrack = Color(0xFFD1D1D6),
    switchThumb = Color(0xFFFFFFFF),
    headerBadgeHighlight = Color.Black.copy(alpha = 0.08f),
    rowRipple = Color.Black.copy(alpha = 0.05f)
)

val LocalSettingsPalette = staticCompositionLocalOf { DarkSettingsPalette }

private val ColorOsSettingsTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 18.sp
    )
)

@Composable
fun ColorOsSettingsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkSettingsPalette else LightSettingsPalette
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.accentBlue,
            background = palette.background,
            surface = palette.cardSurface,
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        )
    } else {
        lightColorScheme(
            primary = palette.accentBlue,
            background = palette.background,
            surface = palette.cardSurface,
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        )
    }

    CompositionLocalProvider(LocalSettingsPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ColorOsSettingsTypography,
            content = content
        )
    }
}
