package com.habital.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.habital.app.domain.model.ThemeMode

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    error = LightBoss,
    onError = LightOnBoss,
    errorContainer = LightBossContainer,
    onErrorContainer = LightOnBossContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceVariant,
    outline = LightBorder,
    outlineVariant = LightBorder,
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    error = DarkBoss,
    onError = DarkOnBoss,
    errorContainer = DarkBossContainer,
    onErrorContainer = DarkOnBossContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceVariant,
    outline = DarkBorder,
    outlineVariant = DarkBorder,
)

@Immutable
data class HabitalExtendedColors(
    val border: Color,
    val boss: Color,
    val bossContainer: Color,
    val onBossContainer: Color,
    val neutralCell: Color,
    val heatmapRamp: List<Color>,
    val isDark: Boolean,
)

private val LightExtendedColors = HabitalExtendedColors(
    border = LightBorder,
    boss = LightBoss,
    bossContainer = LightBossContainer,
    onBossContainer = LightOnBossContainer,
    neutralCell = LightSurfaceVariant,
    heatmapRamp = LightHeatmapRamp,
    isDark = false,
)

private val DarkExtendedColors = HabitalExtendedColors(
    border = DarkBorder,
    boss = DarkBoss,
    bossContainer = DarkBossContainer,
    onBossContainer = DarkOnBossContainer,
    neutralCell = DarkSurfaceVariant,
    heatmapRamp = DarkHeatmapRamp,
    isDark = true,
)

val LocalHabitalColors = staticCompositionLocalOf { LightExtendedColors }

val HabitalShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun HabitalTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    darkTheme: Boolean = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    },
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalHabitalColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = HabitalTypography,
            shapes = HabitalShapes,
            content = content,
        )
    }
}

object HabitalThemeTokens {
    val colors: HabitalExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalHabitalColors.current
}
