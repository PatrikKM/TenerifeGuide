package cz.tenerife.guide.core.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Laurisilva forest green, volcanic basalt & trail amber palette
val ForestGreenPrimary = Color(0xFF1B5E3A)
val ForestGreenContainer = Color(0xFFA8F2C0)
val ForestGreenOnContainer = Color(0xFF00210E)

val VolcanicSlateSecondary = Color(0xFF455A50)
val VolcanicSlateContainer = Color(0xFFC8E0D2)
val VolcanicSlateOnContainer = Color(0xFF071F16)

val TrailAmberTertiary = Color(0xFF8C5200)
val TrailAmberContainer = Color(0xFFFFDDB8)
val TrailAmberOnContainer = Color(0xFF2D1600)

val LightBackground = Color(0xFFF6FAF6)
val LightSurface = Color(0xFFF6FAF6)
val LightSurfaceVariant = Color(0xFFDEE5DE)
val LightOnSurface = Color(0xFF161D18)
val LightOnSurfaceVariant = Color(0xFF404942)
val LightOutline = Color(0xFF707972)

val DarkPrimary = Color(0xFF8DD6A5)
val DarkOnPrimary = Color(0xFF00391B)
val DarkPrimaryContainer = Color(0xFF00522A)
val DarkOnPrimaryContainer = Color(0xFFA8F2C0)

val DarkSecondary = Color(0xFFACC4B6)
val DarkOnSecondary = Color(0xFF172D23)
val DarkSecondaryContainer = Color(0xFF2E4439)
val DarkOnSecondaryContainer = Color(0xFFC8E0D2)

val DarkTertiary = Color(0xFFFFB960)
val DarkOnTertiary = Color(0xFF4B2900)
val DarkTertiaryContainer = Color(0xFF6B3D00)
val DarkOnTertiaryContainer = Color(0xFFFFDDB8)

val DarkBackground = Color(0xFF0E1412)
val DarkSurface = Color(0xFF0E1412)
val DarkSurfaceVariant = Color(0xFF3E4841)
val DarkOnSurface = Color(0xFFE0E5DF)
val DarkOnSurfaceVariant = Color(0xFFBEC9C0)
val DarkOutline = Color(0xFF88938B)

// High contrast schemes tuned for bright outdoor sunlight on mountain ridges
val HighContrastLightPrimary = Color(0xFF004D25)
val HighContrastLightPrimaryContainer = Color(0xFF9DF0B8)
val HighContrastLightSecondary = Color(0xFF1A3327)
val HighContrastLightSecondaryContainer = Color(0xFFBBD8C7)
val HighContrastLightTertiary = Color(0xFF6B3900)
val HighContrastLightTertiaryContainer = Color(0xFFFFD099)

val HighContrastDarkPrimary = Color(0xFF7CFF9B)
val HighContrastDarkPrimaryContainer = Color(0xFF005C2E)
val HighContrastDarkSecondary = Color(0xFFC8EBD7)
val HighContrastDarkSecondaryContainer = Color(0xFF223C30)
val HighContrastDarkTertiary = Color(0xFFFFCC7A)
val HighContrastDarkTertiaryContainer = Color(0xFF6B3E00)

val LightColorScheme = lightColorScheme(
    primary = ForestGreenPrimary,
    onPrimary = Color.White,
    primaryContainer = ForestGreenContainer,
    onPrimaryContainer = ForestGreenOnContainer,
    secondary = VolcanicSlateSecondary,
    onSecondary = Color.White,
    secondaryContainer = VolcanicSlateContainer,
    onSecondaryContainer = VolcanicSlateOnContainer,
    tertiary = TrailAmberTertiary,
    onTertiary = Color.White,
    tertiaryContainer = TrailAmberContainer,
    onTertiaryContainer = TrailAmberOnContainer,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

val HighContrastLightColorScheme = lightColorScheme(
    primary = HighContrastLightPrimary,
    onPrimary = Color.White,
    primaryContainer = HighContrastLightPrimaryContainer,
    onPrimaryContainer = Color.Black,
    secondary = HighContrastLightSecondary,
    onSecondary = Color.White,
    secondaryContainer = HighContrastLightSecondaryContainer,
    onSecondaryContainer = Color.Black,
    tertiary = HighContrastLightTertiary,
    onTertiary = Color.White,
    tertiaryContainer = HighContrastLightTertiaryContainer,
    onTertiaryContainer = Color.Black,
    background = Color.White,
    onBackground = Color.Black,
    surface = Color.White,
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFE7ECE7),
    onSurfaceVariant = Color(0xFF111712),
    outline = Color(0xFF232C25),
    error = Color(0xFF8C0009),
    onError = Color.White,
    errorContainer = Color(0xFFFFCEC9),
    onErrorContainer = Color.Black
)

val HighContrastDarkColorScheme = darkColorScheme(
    primary = HighContrastDarkPrimary,
    onPrimary = Color.Black,
    primaryContainer = HighContrastDarkPrimaryContainer,
    onPrimaryContainer = Color.White,
    secondary = HighContrastDarkSecondary,
    onSecondary = Color.Black,
    secondaryContainer = HighContrastDarkSecondaryContainer,
    onSecondaryContainer = Color.White,
    tertiary = HighContrastDarkTertiary,
    onTertiary = Color.Black,
    tertiaryContainer = HighContrastDarkTertiaryContainer,
    onTertiaryContainer = Color.White,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color.Black,
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1A221D),
    onSurfaceVariant = Color(0xFFEBF2EC),
    outline = Color(0xFFC5D2C8),
    error = Color(0xFFFFB4AB),
    onError = Color.Black,
    errorContainer = Color(0xFF8C0009),
    onErrorContainer = Color.White
)

/**
 * Adaptive semantic colors used across departure boards, transit diagrams, route timelines,
 * and unified settings cards in Light, Dark, and High-Contrast modes.
 */
@Immutable
data class AppExtendedColors(
    val boardBackground: Color,
    val boardSurface: Color,
    val boardSurfaceElevated: Color,
    val boardBorder: Color,
    val boardDivider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accentAmber: Color,
    val accentAmberContainer: Color,
    val titsaGreen: Color,
    val titsaGreenDark: Color,
    val statusOnTime: Color,
    val statusOnTimeContainer: Color,
    val statusSlightDelay: Color,
    val statusSlightDelayContainer: Color,
    val statusMajorDelay: Color,
    val statusMajorDelayContainer: Color,
    val modeSimulation: Color,
    val modeSimulationContainer: Color,
    val modeLive: Color,
    val modeLiveContainer: Color,
    val modeOffline: Color,
    val modeOfflineContainer: Color
)

val LightExtendedColors = AppExtendedColors(
    boardBackground = Color(0xFFF6FAF6),
    boardSurface = Color(0xFFFFFFFF),
    boardSurfaceElevated = Color(0xFFEBF2EC),
    boardBorder = Color(0xFFC4D1C7),
    boardDivider = Color(0xFFDCE5DD),
    textPrimary = Color(0xFF161D18),
    textSecondary = Color(0xFF445147),
    textMuted = Color(0xFF647267),
    accentAmber = Color(0xFF9A5700),
    accentAmberContainer = Color(0xFFFFF1D6),
    titsaGreen = Color(0xFF15803D),
    titsaGreenDark = Color(0xFF166534),
    statusOnTime = Color(0xFF15803D),
    statusOnTimeContainer = Color(0xFFDCFCE7),
    statusSlightDelay = Color(0xFFB45309),
    statusSlightDelayContainer = Color(0xFFFEF3C7),
    statusMajorDelay = Color(0xFFB91C1C),
    statusMajorDelayContainer = Color(0xFFFEE2E2),
    modeSimulation = Color(0xFF0369A1),
    modeSimulationContainer = Color(0xFFE0F2FE),
    modeLive = Color(0xFF15803D),
    modeLiveContainer = Color(0xFFDCFCE7),
    modeOffline = Color(0xFF7E22CE),
    modeOfflineContainer = Color(0xFFF3E8FF)
)

val DarkExtendedColors = AppExtendedColors(
    boardBackground = Color(0xFF0E1412),
    boardSurface = Color(0xFF151E1B),
    boardSurfaceElevated = Color(0xFF1D2824),
    boardBorder = Color(0xFF2A3833),
    boardDivider = Color(0xFF222E2A),
    textPrimary = Color(0xFFEFF5F1),
    textSecondary = Color(0xFFA7B6AD),
    textMuted = Color(0xFF73847A),
    accentAmber = Color(0xFFFBBF24),
    accentAmberContainer = Color(0xFF2E2208),
    titsaGreen = Color(0xFF22C55E),
    titsaGreenDark = Color(0xFF15803D),
    statusOnTime = Color(0xFF22C55E),
    statusOnTimeContainer = Color(0xFF0D2B1B),
    statusSlightDelay = Color(0xFFF59E0B),
    statusSlightDelayContainer = Color(0xFF2E2009),
    statusMajorDelay = Color(0xFFEF4444),
    statusMajorDelayContainer = Color(0xFF311114),
    modeSimulation = Color(0xFF38BDF8),
    modeSimulationContainer = Color(0xFF0C2536),
    modeLive = Color(0xFF22C55E),
    modeLiveContainer = Color(0xFF0D2B1B),
    modeOffline = Color(0xFFA855F7),
    modeOfflineContainer = Color(0xFF231336)
)

val HighContrastLightExtendedColors = AppExtendedColors(
    boardBackground = Color(0xFFFFFFFF),
    boardSurface = Color(0xFFFFFFFF),
    boardSurfaceElevated = Color(0xFFEDF2ED),
    boardBorder = Color(0xFF1B241E),
    boardDivider = Color(0xFF404A43),
    textPrimary = Color(0xFF000000),
    textSecondary = Color(0xFF111712),
    textMuted = Color(0xFF2A342C),
    accentAmber = Color(0xFF6B3900),
    accentAmberContainer = Color(0xFFFFD89E),
    titsaGreen = Color(0xFF004D25),
    titsaGreenDark = Color(0xFF00381B),
    statusOnTime = Color(0xFF004D25),
    statusOnTimeContainer = Color(0xFF9DF0B8),
    statusSlightDelay = Color(0xFF6B3900),
    statusSlightDelayContainer = Color(0xFFFFD89E),
    statusMajorDelay = Color(0xFF8C0009),
    statusMajorDelayContainer = Color(0xFFFFCEC9),
    modeSimulation = Color(0xFF003E6B),
    modeSimulationContainer = Color(0xFFBEE3FF),
    modeLive = Color(0xFF004D25),
    modeLiveContainer = Color(0xFF9DF0B8),
    modeOffline = Color(0xFF4A007A),
    modeOfflineContainer = Color(0xFFEAD4FF)
)

val HighContrastDarkExtendedColors = AppExtendedColors(
    boardBackground = Color(0xFF000000),
    boardSurface = Color(0xFF0D120F),
    boardSurfaceElevated = Color(0xFF18221D),
    boardBorder = Color(0xFFC5D2C8),
    boardDivider = Color(0xFF6D7A71),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFEBF2EC),
    textMuted = Color(0xFFB8C6BC),
    accentAmber = Color(0xFFFFCC7A),
    accentAmberContainer = Color(0xFF5C3400),
    titsaGreen = Color(0xFF7CFF9B),
    titsaGreenDark = Color(0xFF00522A),
    statusOnTime = Color(0xFF7CFF9B),
    statusOnTimeContainer = Color(0xFF00522A),
    statusSlightDelay = Color(0xFFFFCC7A),
    statusSlightDelayContainer = Color(0xFF5C3400),
    statusMajorDelay = Color(0xFFFF7B73),
    statusMajorDelayContainer = Color(0xFF7A0007),
    modeSimulation = Color(0xFF7DD3FC),
    modeSimulationContainer = Color(0xFF003554),
    modeLive = Color(0xFF7CFF9B),
    modeLiveContainer = Color(0xFF00522A),
    modeOffline = Color(0xFFD8B4FE),
    modeOfflineContainer = Color(0xFF3E0F66)
)
