package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.data.AppAccentColor
import com.example.data.AppThemeMode
import com.example.data.UiScaleMode

private data class AccentTokens(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color
)

private fun accentTokensFor(accent: AppAccentColor, isDark: Boolean): AccentTokens {
    return if (isDark) {
        when (accent) {
            AppAccentColor.EMERALD -> AccentTokens(
                primary = SignalEmerald,
                onPrimary = SignalEmeraldDeep,
                primaryContainer = SignalEmeraldContainer,
                onPrimaryContainer = SignalEmeraldSoft,
                secondary = ElectricBlue,
                onSecondary = ElectricBlueDeep,
                secondaryContainer = ElectricBlueContainer,
                onSecondaryContainer = ElectricBlueSoft
            )
            AppAccentColor.BLUE -> AccentTokens(
                primary = ElectricBlue,
                onPrimary = ElectricBlueDeep,
                primaryContainer = ElectricBlueContainer,
                onPrimaryContainer = ElectricBlueSoft,
                secondary = SignalEmerald,
                onSecondary = SignalEmeraldDeep,
                secondaryContainer = SignalEmeraldContainer,
                onSecondaryContainer = SignalEmeraldSoft
            )
            AppAccentColor.PURPLE -> AccentTokens(
                primary = VividPurple,
                onPrimary = VividPurpleDeep,
                primaryContainer = VividPurpleContainer,
                onPrimaryContainer = VividPurpleSoft,
                secondary = ElectricBlue,
                onSecondary = ElectricBlueDeep,
                secondaryContainer = ElectricBlueContainer,
                onSecondaryContainer = ElectricBlueSoft
            )
            AppAccentColor.AMBER -> AccentTokens(
                primary = WarmAmber,
                onPrimary = WarmAmberDeep,
                primaryContainer = WarmAmberContainer,
                onPrimaryContainer = WarmAmberSoft,
                secondary = ElectricBlue,
                onSecondary = ElectricBlueDeep,
                secondaryContainer = ElectricBlueContainer,
                onSecondaryContainer = ElectricBlueSoft
            )
        }
    } else {
        when (accent) {
            AppAccentColor.EMERALD -> AccentTokens(
                primary = EmeraldLightPrimary,
                onPrimary = Color.White,
                primaryContainer = EmeraldLightContainer,
                onPrimaryContainer = EmeraldLightOnContainer,
                secondary = BlueLightPrimary,
                onSecondary = Color.White,
                secondaryContainer = BlueLightContainer,
                onSecondaryContainer = BlueLightOnContainer
            )
            AppAccentColor.BLUE -> AccentTokens(
                primary = BlueLightPrimary,
                onPrimary = Color.White,
                primaryContainer = BlueLightContainer,
                onPrimaryContainer = BlueLightOnContainer,
                secondary = EmeraldLightPrimary,
                onSecondary = Color.White,
                secondaryContainer = EmeraldLightContainer,
                onSecondaryContainer = EmeraldLightOnContainer
            )
            AppAccentColor.PURPLE -> AccentTokens(
                primary = PurpleLightPrimary,
                onPrimary = Color.White,
                primaryContainer = PurpleLightContainer,
                onPrimaryContainer = PurpleLightOnContainer,
                secondary = BlueLightPrimary,
                onSecondary = Color.White,
                secondaryContainer = BlueLightContainer,
                onSecondaryContainer = BlueLightOnContainer
            )
            AppAccentColor.AMBER -> AccentTokens(
                primary = AmberLightPrimary,
                onPrimary = Color.White,
                primaryContainer = AmberLightContainer,
                onPrimaryContainer = AmberLightOnContainer,
                secondary = BlueLightPrimary,
                onSecondary = Color.White,
                secondaryContainer = BlueLightContainer,
                onSecondaryContainer = BlueLightOnContainer
            )
        }
    }
}

fun accentSwatchColor(accent: AppAccentColor, isDark: Boolean): Color =
    accentTokensFor(accent, isDark).primary

private fun buildColorScheme(
    themeMode: AppThemeMode,
    accentColor: AppAccentColor,
    systemDark: Boolean
): ColorScheme {
    val isDark = when (themeMode) {
        AppThemeMode.DARK_EMERALD -> true
        AppThemeMode.AMOLED -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> systemDark
    }
    val tokens = accentTokensFor(accentColor, isDark)

    if (!isDark) {
        return lightColorScheme(
            primary = tokens.primary,
            onPrimary = tokens.onPrimary,
            primaryContainer = tokens.primaryContainer,
            onPrimaryContainer = tokens.onPrimaryContainer,
            secondary = tokens.secondary,
            onSecondary = tokens.onSecondary,
            secondaryContainer = tokens.secondaryContainer,
            onSecondaryContainer = tokens.onSecondaryContainer,
            tertiary = AmberLightPrimary,
            onTertiary = Color.White,
            tertiaryContainer = AmberLightContainer,
            onTertiaryContainer = AmberLightOnContainer,
            background = LightBg,
            onBackground = LightInk,
            surface = LightSurface,
            onSurface = LightInk,
            surfaceVariant = LightCardHigh,
            onSurfaceVariant = LightMutedInk,
            surfaceContainerLowest = LightSurface,
            surfaceContainerLow = LightBg,
            surfaceContainer = LightCard,
            surfaceContainerHigh = LightCardHigh,
            surfaceContainerHighest = LightCardHighest,
            outline = LightOutline,
            outlineVariant = LightSubtleOutline,
            error = ErrorLight,
            onError = Color.White,
            errorContainer = ErrorLightContainer,
            onErrorContainer = LightInk
        )
    }

    val isAmoled = themeMode == AppThemeMode.AMOLED
    return darkColorScheme(
        primary = tokens.primary,
        onPrimary = tokens.onPrimary,
        primaryContainer = tokens.primaryContainer,
        onPrimaryContainer = tokens.onPrimaryContainer,
        secondary = tokens.secondary,
        onSecondary = tokens.onSecondary,
        secondaryContainer = tokens.secondaryContainer,
        onSecondaryContainer = tokens.onSecondaryContainer,
        tertiary = WarmAmber,
        onTertiary = WarmAmberDeep,
        tertiaryContainer = WarmAmberContainer,
        onTertiaryContainer = AlabasterText,
        background = if (isAmoled) AmoledBg else ObsidianBg,
        onBackground = AlabasterText,
        surface = if (isAmoled) AmoledSurface else ObsidianSurface,
        onSurface = AlabasterText,
        surfaceVariant = if (isAmoled) AmoledCard else ObsidianCard,
        onSurfaceVariant = SlateText,
        surfaceContainerLowest = if (isAmoled) AmoledBg else ObsidianBg,
        surfaceContainerLow = if (isAmoled) AmoledSurface else ObsidianSurface,
        surfaceContainer = if (isAmoled) AmoledCard else ObsidianCard,
        surfaceContainerHigh = if (isAmoled) AmoledCardHigh else ObsidianCardHigh,
        surfaceContainerHighest = if (isAmoled) AmoledCardHighest else ObsidianCardHighest,
        outline = if (isAmoled) AmoledOutline else CrispOutline,
        outlineVariant = if (isAmoled) AmoledSubtleOutline else SubtleOutline,
        error = ErrorCoral,
        onError = if (isAmoled) AmoledBg else ObsidianBg,
        errorContainer = ErrorCoralContainer,
        onErrorContainer = AlabasterText
    )
}

private val CloakShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun isCloakDarkTheme(themeMode: AppThemeMode): Boolean {
    return when (themeMode) {
        AppThemeMode.DARK_EMERALD -> true
        AppThemeMode.AMOLED -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
}

@Composable
fun CloakWebTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK_EMERALD,
    accentColor: AppAccentColor = AppAccentColor.EMERALD,
    uiScale: UiScaleMode = UiScaleMode.STANDARD,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val colorScheme = buildColorScheme(themeMode, accentColor, systemDark)
    val baseDensity = LocalDensity.current
    val scaledDensity = Density(
        density = baseDensity.density * uiScale.scaleFactor,
        fontScale = baseDensity.fontScale
    )

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = CloakShapes,
            content = content
        )
    }
}
