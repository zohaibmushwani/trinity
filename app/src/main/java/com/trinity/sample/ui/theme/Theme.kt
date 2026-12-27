package com.trinity.sample.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TrinityColors = darkColorScheme(
    primary = SoundAmber,
    onPrimary = InkOnSun,
    primaryContainer = StudioSurfaceBright,
    onPrimaryContainer = TextPrimary,
    secondary = VideoBlue,
    onSecondary = Ink,
    secondaryContainer = StudioSurfaceBright,
    onSecondaryContainer = TextPrimary,
    tertiary = TextPlum,
    onTertiary = Ink,
    background = StudioBackground,
    onBackground = TextPrimary,
    surface = StudioDock,
    onSurface = TextPrimary,
    surfaceVariant = StudioSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = StudioBackground,
    surfaceContainerLow = StudioDock,
    surfaceContainer = StudioSurfaceHigh,
    surfaceContainerHigh = StudioSurfaceHigh,
    surfaceContainerHighest = StudioSurfaceBright,
    outline = StudioOutline,
    outlineVariant = StudioHairline,
    error = DangerRed,
    onError = Ink
)

private val TrinityShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun TrinityTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TrinityColors,
        typography = TrinityTypography,
        shapes = TrinityShapes,
        content = content
    )
}
