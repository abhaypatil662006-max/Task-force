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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.AppBackdropStyle
import com.example.data.AppThemeMode
import com.example.data.CapsuleRightStyle
import com.example.data.CardDensity
import com.example.data.LivePinSettings

@Immutable
data class LivePinStyle(
    val isDark: Boolean = true,
    val accentPrimary: Color = SignalCrimson,
    val accentBright: Color = SignalCrimsonBright,
    val glossMultiplier: Float = 1.0f,
    val cardTranslucency: Float = 0.55f,
    val cardCornerRadius: Dp = 22.dp,
    val isCompact: Boolean = false,
    val auroraEnabled: Boolean = true,
    val fluidMotionEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val defaultSnoozeMinutes: Int = 10,
    val capsuleRightStyle: CapsuleRightStyle = CapsuleRightStyle.METRIC,
    val backdropStyle: AppBackdropStyle = AppBackdropStyle.AURORA,
    val customBackdropPath: String = "",
    val customBackdropVersion: Long = 0L
)

val LocalLivePinStyle = staticCompositionLocalOf { LivePinStyle() }

val LivePinShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LivePinTheme(
    settings: LivePinSettings = LivePinSettings(),
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (settings.themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
    }

    val accentPrimary = Color(settings.accentPreset.primaryHex)
    val accentBright = Color(settings.accentPreset.brightHex)

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = accentBright,
            onPrimary = Color.White,
            primaryContainer = accentPrimary.copy(alpha = 0.24f),
            onPrimaryContainer = Color.White,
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
    } else {
        lightColorScheme(
            primary = accentPrimary,
            onPrimary = Color.White,
            primaryContainer = accentPrimary.copy(alpha = 0.14f),
            onPrimaryContainer = accentPrimary,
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
    }

    val style = LivePinStyle(
        isDark = darkTheme,
        accentPrimary = accentPrimary,
        accentBright = accentBright,
        glossMultiplier = settings.glossIntensity.sheenMultiplier,
        cardTranslucency = settings.cardTranslucency,
        cardCornerRadius = settings.cardRoundness.radiusDp.dp,
        isCompact = settings.cardDensity == CardDensity.COMPACT,
        auroraEnabled = settings.auroraEnabled,
        fluidMotionEnabled = settings.fluidMotionEnabled,
        hapticsEnabled = settings.hapticsEnabled,
        defaultSnoozeMinutes = settings.defaultSnoozeMinutes,
        capsuleRightStyle = settings.capsuleRightStyle,
        backdropStyle = settings.backdropStyle,
        customBackdropPath = settings.customBackdropPath,
        customBackdropVersion = settings.customBackdropVersion
    )

    CompositionLocalProvider(LocalLivePinStyle provides style) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LivePinTypography,
            shapes = LivePinShapes,
            content = content
        )
    }
}
