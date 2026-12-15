package com.example.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.core.view.WindowCompat

@Immutable
data class TrackStackExtraColors(
    val isDark: Boolean,
    val glassSurface: Color,
    val glassBorder: Color,
    val accentCyan: Color,
    val accentViolet: Color,
    val positive: Color,
    val warning: Color,
    val danger: Color,
    val heroGradientStart: Color,
    val heroGradientEnd: Color,
    val mutedText: Color,
)

private val DarkExtraColors = TrackStackExtraColors(
    isDark = true,
    glassSurface = Color(0xCC131D35),
    glassBorder = NavyBorder,
    accentCyan = ElectricCyan,
    accentViolet = ElectricViolet,
    positive = EmeraldPositive,
    warning = AmberWarning,
    danger = RoseDanger,
    heroGradientStart = Color(0xFF1D3B8B),
    heroGradientEnd = Color(0xFF5B21B6),
    mutedText = TextSecondaryDark,
)

private val LightExtraColors = TrackStackExtraColors(
    isDark = false,
    glassSurface = Color(0xF2FFFFFF),
    glassBorder = LightBorder,
    accentCyan = Color(0xFF0284C7),
    accentViolet = ElectricVioletDark,
    positive = Color(0xFF059669),
    warning = Color(0xFFD97706),
    danger = Color(0xFFE11D48),
    heroGradientStart = Color(0xFF2563EB),
    heroGradientEnd = Color(0xFF6D28D9),
    mutedText = TextSecondaryLight,
)

val LocalTrackStackColors = staticCompositionLocalOf { DarkExtraColors }

private val TrackStackDarkColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1D3566),
    onPrimaryContainer = ElectricBlueBright,
    secondary = ElectricViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF2E1E5B),
    onSecondaryContainer = ElectricVioletBright,
    tertiary = ElectricCyan,
    onTertiary = Color(0xFF042233),
    background = NavyCanvas,
    onBackground = TextPrimaryDark,
    surface = NavySurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = NavySurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = NavyCanvas,
    surfaceContainerLow = NavySurface,
    surfaceContainer = NavySurfaceElevated,
    surfaceContainerHigh = NavySurfaceHighest,
    outline = NavyBorder,
    outlineVariant = Color(0xFF1E293B),
    error = RoseDanger,
    onError = Color.White,
)

private val TrackStackLightColorScheme = lightColorScheme(
    primary = ElectricBlueDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = ElectricVioletDark,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = Color(0xFF4C1D95),
    tertiary = Color(0xFF0284C7),
    onTertiary = Color.White,
    background = LightCanvas,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = LightSurfaceElevated,
    surfaceContainerHigh = Color(0xFFE2E8F0),
    outline = LightBorder,
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFE11D48),
    onError = Color.White,
)

val TrackStackShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun TrackStackTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) TrackStackDarkColorScheme else TrackStackLightColorScheme
    val extraColors = if (darkTheme) DarkExtraColors else LightExtraColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(LocalTrackStackColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = TrackStackShapes,
            content = content,
        )
    }
}
