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

private val LivePinDarkColorScheme = darkColorScheme(
    primary = SignalCrimsonBright,
    onPrimary = Color.White,
    primaryContainer = SignalCrimsonSoft,
    onPrimaryContainer = Color(0xFFFFB3BC),
    secondary = MintPulse,
    onSecondary = Color(0xFF002419),
    secondaryContainer = Color(0xFF0B2F25),
    onSecondaryContainer = Color(0xFF7BF5D3),
    tertiary = ElectricAmber,
    onTertiary = Color(0xFF2B1700),
    tertiaryContainer = Color(0xFF332208),
    onTertiaryContainer = Color(0xFFFFD8A6),
    background = ObsidianBg,
    onBackground = InkPrimaryDark,
    surface = ObsidianSurface,
    onSurface = InkPrimaryDark,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = InkSecondaryDark,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    outline = ObsidianBorder,
    outlineVariant = Color(0xFF23232D),
    error = Color(0xFFFF5A6E),
    onError = Color.White
)

private val LivePinLightColorScheme = lightColorScheme(
    primary = SignalCrimson,
    onPrimary = Color.White,
    primaryContainer = SignalCrimsonLightContainer,
    onPrimaryContainer = Color(0xFF410006),
    secondary = MintPulseDark,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD2F9EC),
    onSecondaryContainer = Color(0xFF003828),
    tertiary = ElectricAmberDark,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFECCC),
    onTertiaryContainer = Color(0xFF3B2100),
    background = AlabasterBg,
    onBackground = InkPrimaryLight,
    surface = AlabasterSurface,
    onSurface = InkPrimaryLight,
    surfaceVariant = AlabasterSurfaceElevated,
    onSurfaceVariant = InkSecondaryLight,
    surfaceContainerLowest = AlabasterBg,
    surfaceContainerLow = AlabasterSurface,
    surfaceContainer = AlabasterSurfaceElevated,
    surfaceContainerHigh = Color(0xFFE6E4DD),
    outline = AlabasterBorder,
    outlineVariant = Color(0xFFEAE8E1),
    error = Color(0xFFD32F2F),
    onError = Color.White
)

val LivePinShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LivePinTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) LivePinDarkColorScheme else LivePinLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = LivePinTypography,
        shapes = LivePinShapes,
        content = content
    )
}
