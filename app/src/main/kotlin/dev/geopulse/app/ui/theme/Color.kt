package dev.geopulse.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Brand Core Tokens (Deep Midnight Navy + Electric Cyan / Precision Teal)
val MidnightNavy950 = Color(0xFF050E1C)
val MidnightNavy900 = Color(0xFF081426)
val MidnightNavy800 = Color(0xFF0E233E)
val MidnightNavy700 = Color(0xFF163254)

val CyanPulse500 = Color(0xFF00B4D8)
val CyanPulse400 = Color(0xFF22D3EE)
val CyanPulse300 = Color(0xFF67E8F9)
val CyanPulse700 = Color(0xFF007791)
val CyanPulse800 = Color(0xFF005B70)

// Light Surface & Neutral Scale
val LightBackground = Color(0xFFF4F7FA)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFE6EDF4)
val LightSurfaceContainerLow = Color(0xFFF8FAFC)
val LightSurfaceContainer = Color(0xFFEEF3F8)
val LightSurfaceContainerHigh = Color(0xFFE3EBF2)
val LightOutline = Color(0xFF6E7D8C)
val LightOutlineVariant = Color(0xFFCBD5E1)
val LightOnSurface = Color(0xFF0B1524)
val LightOnSurfaceVariant = Color(0xFF475569)

// Dark Surface & Neutral Scale
val DarkBackground = Color(0xFF07111E)
val DarkSurface = Color(0xFF0D1829)
val DarkSurfaceVariant = Color(0xFF19283D)
val DarkSurfaceContainerLow = Color(0xFF0B1524)
val DarkSurfaceContainer = Color(0xFF122033)
val DarkSurfaceContainerHigh = Color(0xFF192A42)
val DarkOutline = Color(0xFF7D90A6)
val DarkOutlineVariant = Color(0xFF253750)
val DarkOnSurface = Color(0xFFF1F5F9)
val DarkOnSurfaceVariant = Color(0xFF9FB0C4)

val GeoPulseLightColorScheme = lightColorScheme(
    primary = CyanPulse700,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCF2FA),
    onPrimaryContainer = Color(0xFF002630),
    secondary = MidnightNavy800,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD9E6F5),
    onSecondaryContainer = MidnightNavy900,
    tertiary = Color(0xFF0D7A67),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD1F7ED),
    onTertiaryContainer = Color(0xFF002920),
    error = Color(0xFFC62828),
    onError = Color.White,
    errorContainer = Color(0xFFFCE8E8),
    onErrorContainer = Color(0xFF5C0A0A),
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = Color(0xFFD9E3ED),
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
)

val GeoPulseDarkColorScheme = darkColorScheme(
    primary = CyanPulse400,
    onPrimary = Color(0xFF002B36),
    primaryContainer = Color(0xFF004C5E),
    onPrimaryContainer = Color(0xFFB5F3FF),
    secondary = Color(0xFF9CC3EE),
    onSecondary = Color(0xFF0A2440),
    secondaryContainer = MidnightNavy700,
    onSecondaryContainer = Color(0xFFD8E9FA),
    tertiary = Color(0xFF34D399),
    onTertiary = Color(0xFF003322),
    tertiaryContainer = Color(0xFF0B4635),
    onTertiaryContainer = Color(0xFFBBF7D0),
    error = Color(0xFFF87171),
    onError = Color(0xFF4C0505),
    errorContainer = Color(0xFF591418),
    onErrorContainer = Color(0xFFFEE2E2),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = MidnightNavy950,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = Color(0xFF213550),
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
)

@Immutable
data class GeoPulseSemanticColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val onDangerContainer: Color,
    val pulseAccent: Color,
)

val LightSemanticColors = GeoPulseSemanticColors(
    success = Color(0xFF0B7A5C),
    onSuccess = Color.White,
    successContainer = Color(0xFFDCF5EC),
    onSuccessContainer = Color(0xFF043D2D),
    warning = Color(0xFFB45309),
    warningContainer = Color(0xFFFEF3C7),
    onWarningContainer = Color(0xFF542804),
    info = CyanPulse700,
    infoContainer = Color(0xFFD9F3F9),
    onInfoContainer = Color(0xFF00323E),
    danger = Color(0xFFC62828),
    dangerContainer = Color(0xFFFDE8E8),
    onDangerContainer = Color(0xFF5C0A0A),
    pulseAccent = CyanPulse500,
)

val DarkSemanticColors = GeoPulseSemanticColors(
    success = Color(0xFF34D399),
    onSuccess = Color(0xFF003322),
    successContainer = Color(0xFF0B3D2F),
    onSuccessContainer = Color(0xFFCCFBF1),
    warning = Color(0xFFFBBF24),
    warningContainer = Color(0xFF3E2B07),
    onWarningContainer = Color(0xFFFEF08A),
    info = CyanPulse400,
    infoContainer = Color(0xFF0A3949),
    onInfoContainer = Color(0xFFCCF5FF),
    danger = Color(0xFFF87171),
    dangerContainer = Color(0xFF4B161B),
    onDangerContainer = Color(0xFFFECACA),
    pulseAccent = CyanPulse400,
)

val LocalGeoPulseSemanticColors = staticCompositionLocalOf { LightSemanticColors }
