package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DrawMateDarkColorScheme = darkColorScheme(
    primary = AmberPrimary,
    onPrimary = OnAmber,
    primaryContainer = AmberContainer,
    onPrimaryContainer = AmberPrimaryBright,
    secondary = StudioCyan,
    onSecondary = Color(0xFF00243C),
    secondaryContainer = StudioCyanContainer,
    onSecondaryContainer = Color(0xFFCBE6FF),
    tertiary = StatusComplete,
    onTertiary = Color(0xFF00321B),
    tertiaryContainer = StatusCompleteContainer,
    onTertiaryContainer = StatusComplete,
    background = GraphiteVoid,
    onBackground = ChalkWhite,
    surface = GraphiteSurface,
    onSurface = ChalkWhite,
    surfaceVariant = GraphiteSurfaceElevated,
    onSurfaceVariant = ChalkMuted,
    surfaceContainerLowest = GraphiteVoid,
    surfaceContainerLow = GraphiteSurface,
    surfaceContainer = GraphiteSurfaceElevated,
    surfaceContainerHigh = GraphiteSurfaceHigh,
    surfaceContainerHighest = Color(0xFF313642),
    outline = GraphiteOutline,
    outlineVariant = GraphiteOutlineSubtle,
    error = DangerCoral,
    onError = Color(0xFF3A0004),
    errorContainer = DangerContainer,
    onErrorContainer = Color(0xFFFFB3B5)
)

private val DrawMateLightColorScheme = lightColorScheme(
    primary = AmberDark,
    onPrimary = Color.White,
    primaryContainer = AmberLightContainer,
    onPrimaryContainer = Color(0xFF3B2200),
    secondary = Color(0xFF1565C0),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD6E8FF),
    onSecondaryContainer = Color(0xFF00244D),
    tertiary = Color(0xFF1F7A4C),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD1F2DF),
    onTertiaryContainer = Color(0xFF002915),
    background = PaperBackground,
    onBackground = InkDark,
    surface = PaperSurface,
    onSurface = InkDark,
    surfaceVariant = PaperSurfaceVariant,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = PaperBackground,
    surfaceContainer = PaperSurfaceVariant,
    surfaceContainerHigh = Color(0xFFE4DFD5),
    surfaceContainerHighest = Color(0xFFDAD4C8),
    outline = PaperOutline,
    outlineVariant = Color(0xFFE6E1D7),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

val DrawMateShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DrawMateTheme(
    themeMode: String = "DARK",
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        "LIGHT" -> false
        "SYSTEM" -> isSystemInDarkTheme()
        else -> true
    }

    MaterialTheme(
        colorScheme = if (isDark) DrawMateDarkColorScheme else DrawMateLightColorScheme,
        typography = DrawMateTypography,
        shapes = DrawMateShapes,
        content = content
    )
}
