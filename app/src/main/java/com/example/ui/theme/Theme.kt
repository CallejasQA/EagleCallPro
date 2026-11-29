package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldBeacon,
    onPrimary = SlateObsidian,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = TextPrimaryDark,
    secondary = CyanWave,
    onSecondary = SlateObsidian,
    secondaryContainer = CyanContainer,
    onSecondaryContainer = TextPrimaryDark,
    tertiary = AmberWarning,
    onTertiary = SlateObsidian,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = TextPrimaryDark,
    error = CrimsonLive,
    onError = Color.White,
    errorContainer = CrimsonContainer,
    onErrorContainer = TextPrimaryDark,
    background = SlateObsidian,
    onBackground = TextPrimaryDark,
    surface = SlateDeep,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateSurface,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLow = SlateDeep,
    surfaceContainer = SlateSurface,
    surfaceContainerHigh = SlateElevated,
    outline = SlateBorder
)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = Color(0xFF0891B2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFFAFE),
    onSecondaryContainer = Color(0xFF164E63),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    error = CrimsonLive,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = LightBackground,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    outline = Color(0xFFCBD5E1)
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun CallVaultTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
