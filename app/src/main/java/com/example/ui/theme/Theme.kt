package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorMixHighest = androidx.compose.ui.graphics.Color(0xFF2D3142)

private val StudioDarkColorScheme = darkColorScheme(
    primary = SunsetRose,
    onPrimary = OnSunsetRose,
    primaryContainer = SunsetRoseContainer,
    onPrimaryContainer = TextPrimary,
    secondary = TwilightLavender,
    onSecondary = OnTwilightLavender,
    secondaryContainer = TwilightLavenderContainer,
    onSecondaryContainer = TextPrimary,
    tertiary = GuideCyan,
    onTertiary = StudioObsidian,
    background = StudioObsidian,
    onBackground = TextPrimary,
    surface = StudioSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = StudioObsidian,
    surfaceContainerLow = StudioSurface,
    surfaceContainer = StudioSurfaceElevated,
    surfaceContainerHigh = StudioSurfaceHighest,
    surfaceContainerHighest = ColorMixHighest,
    outline = StudioOutline,
    outlineVariant = StudioOutlineSubtle,
    error = StatusDanger,
    onError = StudioObsidian
)

private val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun RectanglismTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StudioDarkColorScheme,
        typography = RectanglismTypography,
        shapes = StudioShapes,
        content = content
    )
}
