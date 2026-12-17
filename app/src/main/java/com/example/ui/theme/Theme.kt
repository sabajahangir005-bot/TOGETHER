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

enum class ThemeMode { DARK, LIGHT, SYSTEM }

val TogetherShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun TogetherTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentPreset: AccentPreset = AccentPreset.AURORA_VIOLET,
    fontOption: AppFontOption = AppFontOption.MODERN_SANS,
    fontScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = accentPreset.primary,
            onPrimary = Color.White,
            primaryContainer = VioletDeep.copy(alpha = 0.38f),
            onPrimaryContainer = TextPrimaryDark,
            secondary = accentPreset.secondary,
            onSecondary = Color(0xFF042F2E),
            secondaryContainer = TealDeep.copy(alpha = 0.38f),
            onSecondaryContainer = TextPrimaryDark,
            tertiary = VioletGlow,
            background = DeepNavyBg,
            onBackground = TextPrimaryDark,
            surface = DeepNavySurface,
            onSurface = TextPrimaryDark,
            surfaceVariant = DeepNavyCard,
            onSurfaceVariant = TextSecondaryDark,
            surfaceContainerHigh = DeepNavyElevated,
            outline = Color(0xFF28335C),
            error = ErrorRose,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = accentPreset.primary,
            onPrimary = Color.White,
            primaryContainer = accentPreset.primary.copy(alpha = 0.14f),
            onPrimaryContainer = TextPrimaryLight,
            secondary = accentPreset.secondary,
            onSecondary = Color.White,
            secondaryContainer = accentPreset.secondary.copy(alpha = 0.14f),
            onSecondaryContainer = TextPrimaryLight,
            tertiary = VioletDeep,
            background = LightBg,
            onBackground = TextPrimaryLight,
            surface = LightSurface,
            onSurface = TextPrimaryLight,
            surfaceVariant = LightCard,
            onSurfaceVariant = TextSecondaryLight,
            outline = Color(0xFFCBD5E1),
            error = ErrorRose,
            onError = Color.White
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = buildTogetherTypography(fontOption = fontOption, scale = fontScale),
        shapes = TogetherShapes,
        content = content
    )
}
