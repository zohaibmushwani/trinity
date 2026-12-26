package com.trinity.sample.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val TrinityDarkScheme = darkColorScheme(
    primary = CoralRecord,
    onPrimary = Color.White,
    primaryContainer = CoralRecordContainer,
    onPrimaryContainer = Color(0xFFFFD9DF),
    secondary = CyanAccent,
    onSecondary = Color(0xFF031E1C),
    secondaryContainer = CyanAccentContainer,
    onSecondaryContainer = Color(0xFFA8F2EC),
    tertiary = VioletFx,
    onTertiary = Color(0xFF1A1038),
    tertiaryContainer = VioletFxContainer,
    onTertiaryContainer = Color(0xFFE5DBFF),
    background = Obsidian,
    onBackground = TextPrimary,
    surface = StudioDock,
    onSurface = TextPrimary,
    surfaceVariant = StudioSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = Obsidian,
    surfaceContainerLow = StudioDock,
    surfaceContainer = StudioSurfaceHigh,
    surfaceContainerHigh = StudioSurfaceBright,
    outline = StudioOutline,
    outlineVariant = StudioHairline,
    error = ErrorRed,
    onError = Color.White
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
        colorScheme = TrinityDarkScheme,
        typography = TrinityTypography,
        shapes = TrinityShapes,
        content = content
    )
}
