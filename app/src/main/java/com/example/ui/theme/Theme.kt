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

private val DearGormintLightColors = lightColorScheme(
    primary = HazardAmber,
    onPrimary = Color.White,
    primaryContainer = HazardAmberContainer,
    onPrimaryContainer = OnHazardAmberContainer,
    secondary = StampIndigo,
    onSecondary = Color.White,
    secondaryContainer = StampIndigoContainer,
    onSecondaryContainer = OnStampIndigoContainer,
    tertiary = GpsEmerald,
    onTertiary = Color.White,
    tertiaryContainer = GpsEmeraldLight,
    onTertiaryContainer = Color(0xFF063B1B),
    background = ParchmentBackground,
    onBackground = AsphaltInk,
    surface = InvoiceWhite,
    onSurface = AsphaltInk,
    surfaceVariant = LedgerSurfaceLow,
    onSurfaceVariant = AsphaltMuted,
    surfaceContainerLowest = InvoiceWhite,
    surfaceContainerLow = LedgerSurfaceLow,
    surfaceContainer = Color(0xFFEBE6DB),
    surfaceContainerHigh = LedgerSurfaceHigh,
    outline = LedgerBorder,
    outlineVariant = Color(0xFFE3DDD0),
    error = SevereCrimson,
    onError = Color.White,
    errorContainer = SevereCrimsonLight,
    onErrorContainer = Color(0xFF5A0608),
)

private val DearGormintDarkColors = darkColorScheme(
    primary = HazardAmberBright,
    onPrimary = AsphaltInk,
    primaryContainer = NightAmberContainer,
    onPrimaryContainer = Color(0xFFFFDCB0),
    secondary = NightIndigo,
    onSecondary = AsphaltInk,
    secondaryContainer = NightIndigoContainer,
    onSecondaryContainer = Color(0xFFD4E6FF),
    tertiary = GpsEmeraldDark,
    onTertiary = Color(0xFF052E16),
    tertiaryContainer = Color(0xFF0B3B21),
    onTertiaryContainer = Color(0xFFBBF7D0),
    background = NightAsphalt,
    onBackground = NightParchment,
    surface = NightCarbon,
    onSurface = NightParchment,
    surfaceVariant = NightCard,
    onSurfaceVariant = NightMuted,
    surfaceContainerLowest = NightAsphalt,
    surfaceContainerLow = NightCarbon,
    surfaceContainer = NightCard,
    surfaceContainerHigh = Color(0xFF282F3B),
    outline = NightBorder,
    outlineVariant = Color(0xFF242B36),
    error = SevereCrimsonDark,
    onError = Color(0xFF3E0002),
    errorContainer = Color(0xFF5C0B0E),
    onErrorContainer = Color(0xFFFFD6D7),
)

val DearGormintShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun DearGormintTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    // Use intentional brand palette rather than dynamic wallpaper colors
    val colorScheme = if (darkTheme) DearGormintDarkColors else DearGormintLightColors

    MaterialTheme(
        colorScheme = colorScheme,
        typography = DearGormintTypography,
        shapes = DearGormintShapes,
        content = content,
    )
}
