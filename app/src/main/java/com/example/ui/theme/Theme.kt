package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CloakDarkColorScheme = darkColorScheme(
    primary = SignalEmerald,
    onPrimary = SignalEmeraldDeep,
    primaryContainer = SignalEmeraldContainer,
    onPrimaryContainer = SignalEmeraldSoft,
    secondary = ElectricCyan,
    onSecondary = ElectricCyanDeep,
    secondaryContainer = ElectricCyanContainer,
    onSecondaryContainer = ElectricCyanSoft,
    tertiary = WarmAmber,
    onTertiary = WarmAmberDeep,
    tertiaryContainer = WarmAmberContainer,
    onTertiaryContainer = AlabasterText,
    background = ObsidianBg,
    onBackground = AlabasterText,
    surface = ObsidianSurface,
    onSurface = AlabasterText,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = SlateText,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianCard,
    surfaceContainerHigh = ObsidianCardHigh,
    surfaceContainerHighest = ObsidianCardHighest,
    outline = CrispOutline,
    outlineVariant = SubtleOutline,
    error = ErrorCoral,
    onError = ObsidianBg,
    errorContainer = ErrorCoralContainer,
    onErrorContainer = AlabasterText
)

private val CloakShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CloakWebTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CloakDarkColorScheme,
        typography = AppTypography,
        shapes = CloakShapes,
        content = content
    )
}
