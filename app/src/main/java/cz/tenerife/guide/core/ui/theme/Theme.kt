package cz.tenerife.guide.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

val LocalAppColors = staticCompositionLocalOf { DarkExtendedColors }

object TenerifeGuideTheme {
    val colors: AppExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalAppColors.current
}

/**
 * Unified Material 3 theme supporting Light, Dark, and High-Contrast outdoor sunlight modes
 * across both transit boards and offline trekking screens.
 */
@Composable
fun TenerifeGuideTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    highContrast: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        highContrast && darkTheme -> HighContrastDarkColorScheme
        highContrast && !darkTheme -> HighContrastLightColorScheme
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val extendedColors = when {
        highContrast && darkTheme -> HighContrastDarkExtendedColors
        highContrast && !darkTheme -> HighContrastLightExtendedColors
        darkTheme -> DarkExtendedColors
        else -> LightExtendedColors
    }

    CompositionLocalProvider(LocalAppColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            content = content
        )
    }
}
