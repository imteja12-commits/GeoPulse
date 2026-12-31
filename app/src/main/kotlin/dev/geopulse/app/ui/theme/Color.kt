package dev.geopulse.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Brand Core Tokens (Deep Midnight Navy + Restrained Electric Cyan)
val MidnightNavy950 = Color(0xFF060C18)
val MidnightNavy900 = Color(0xFF080F1D)
val MidnightNavy800 = Color(0xFF111C2E)
val MidnightNavy700 = Color(0xFF18263B)

val CyanPulse500 = Color(0xFF08C5E8)
val CyanPulse400 = Color(0xFF22D3EE)
val CyanPulse300 = Color(0xFF67E8F9)
val CyanPulse700 = Color(0xFF007791)
val CyanPulse800 = Color(0xFF005B70)

// Light Surface & Neutral Scale
val LightBackground = Color(0xFFF3F6FA)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFE8EEF5)
val LightSurfaceContainerLow = Color(0xFFFFFFFF)
val LightSurfaceContainer = Color(0xFFF7FAFD)
val LightSurfaceContainerHigh = Color(0xFFEAF0F6)
val LightOutline = Color(0xFF64748B)
val LightOutlineVariant = Color(0xFFD0DCE7)
val LightOnSurface = Color(0xFF0B1524)
val LightOnSurfaceVariant = Color(0xFF475569)

// Dark Surface & Neutral Scale (Section 3 Precision Telemetry Tokens)
val DarkBackground = Color(0xFF080F1D)
val DarkSurface = Color(0xFF111C2E)
val DarkSurfaceVariant = Color(0xFF18263B)
val DarkSurfaceContainerLow = Color(0xFF111C2E)
val DarkSurfaceContainer = Color(0xFF111C2E)
val DarkSurfaceContainerHigh = Color(0xFF18263B)
val DarkOutline = Color(0xFF5D728D)
val DarkOutlineVariant = Color(0xFF29384D)
val DarkOnSurface = Color(0xFFF5F8FC)
val DarkOnSurfaceVariant = Color(0xFFA5B2C3)

val GeoPulseLightColorScheme = lightColorScheme(
    primary = CyanPulse700,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCEF2FA),
    onPrimaryContainer = Color(0xFF002630),
    secondary = Color(0xFF0E233E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDE8F4),
    onSecondaryContainer = Color(0xFF0C1E33),
    tertiary = Color(0xFF0F8C5E),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD3F7E9),
    onTertiaryContainer = Color(0xFF033120),
    error = Color(0xFFC62828),
    onError = Color.White,
    errorContainer = Color(0xFFFDE8E8),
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
    surfaceContainerHighest = Color(0xFFDCE5EE),
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
)

val GeoPulseDarkColorScheme = darkColorScheme(
    primary = CyanPulse500,
    onPrimary = Color(0xFF00242E),
    primaryContainer = Color(0xFF0A394A),
    onPrimaryContainer = Color(0xFFBDF5FF),
    secondary = Color(0xFF93BCE6),
    onSecondary = Color(0xFF0B223C),
    secondaryContainer = Color(0xFF1A2D46),
    onSecondaryContainer = Color(0xFFE0ECFA),
    tertiary = Color(0xFF22C58B),
    onTertiary = Color(0xFF002E1D),
    tertiaryContainer = Color(0xFF0B3A2C),
    onTertiaryContainer = Color(0xFFC6F9E5),
    error = Color(0xFFF06464),
    onError = Color(0xFF470808),
    errorContainer = Color(0xFF4A171C),
    onErrorContainer = Color(0xFFFDE0E0),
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
    surfaceContainerHighest = Color(0xFF20324B),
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
    val borderSubtle: Color,
    val elevatedSurface: Color,
)

val LightSemanticColors = GeoPulseSemanticColors(
    success = Color(0xFF0F8C5E),
    onSuccess = Color.White,
    successContainer = Color(0xFFD8F5E9),
    onSuccessContainer = Color(0xFF043D28),
    warning = Color(0xFFB45309),
    warningContainer = Color(0xFFFEF3C7),
    onWarningContainer = Color(0xFF542804),
    info = CyanPulse700,
    infoContainer = Color(0xFFD8F2F9),
    onInfoContainer = Color(0xFF00323E),
    danger = Color(0xFFC62828),
    dangerContainer = Color(0xFFFDE8E8),
    onDangerContainer = Color(0xFF5C0A0A),
    pulseAccent = CyanPulse700,
    borderSubtle = LightOutlineVariant,
    elevatedSurface = LightSurfaceContainerHigh,
)

val DarkSemanticColors = GeoPulseSemanticColors(
    success = Color(0xFF22C58B),
    onSuccess = Color(0xFF002E1D),
    successContainer = Color(0xFF0B3A2D),
    onSuccessContainer = Color(0xFFC9FAE7),
    warning = Color(0xFFF5B942),
    warningContainer = Color(0xFF3B2A09),
    onWarningContainer = Color(0xFFFDECC8),
    info = CyanPulse500,
    infoContainer = Color(0xFF0A394A),
    onInfoContainer = Color(0xFFCCF5FF),
    danger = Color(0xFFF06464),
    dangerContainer = Color(0xFF47181D),
    onDangerContainer = Color(0xFFFDE0E0),
    pulseAccent = CyanPulse500,
    borderSubtle = DarkOutlineVariant,
    elevatedSurface = DarkSurfaceContainerHigh,
)

val LocalGeoPulseSemanticColors = staticCompositionLocalOf { DarkSemanticColors }
