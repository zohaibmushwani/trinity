package com.trinity.sample.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val TrinityColors = lightColorScheme(
    primary = VideoBlue,
    onPrimary = Color.White,
    primaryContainer = VideoBlueContainer,
    onPrimaryContainer = TextPrimary,
    secondary = TextPlum,
    onSecondary = Color.White,
    secondaryContainer = TextPlumContainer,
    onSecondaryContainer = TextPrimary,
    tertiary = SoundAmberText,
    onTertiary = Color.White,
    tertiaryContainer = SoundAmberContainer,
    onTertiaryContainer = TextPrimary,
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
    onError = Color.White,
    errorContainer = DangerRedContainer,
    onErrorContainer = TextPrimary
)

private val TrinityShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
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
