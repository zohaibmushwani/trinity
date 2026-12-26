package com.trinity.sample.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.trinity.sample.R
import com.trinity.sample.data.model.ColorAdjustments
import com.trinity.sample.data.model.EffectSegment
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.TextOverlayItem
import com.trinity.sample.data.model.TextStylePreset
import com.trinity.sample.data.repository.MediaUtils
import kotlin.math.roundToInt

@Composable
fun SegmentedRecordProgressBar(
    clips: List<MediaClip>,
    activeRecordingMs: Long,
    maxDurationMs: Long,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val activeColor = MaterialTheme.colorScheme.secondary
    val trackColor = Color.White.copy(alpha = 0.22f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
    ) {
        drawRoundRect(
            color = trackColor,
            size = size,
            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
        )
        val safeMax = maxDurationMs.coerceAtLeast(1000L).toFloat()
        var cursorX = 0f
        clips.forEach { clip ->
            val segWidth = (clip.effectiveDurationMs / safeMax) * size.width
            if (segWidth > 1f) {
                drawRect(
                    color = primaryColor,
                    topLeft = Offset(cursorX, 0f),
                    size = Size(segWidth.coerceAtMost(size.width - cursorX), size.height)
                )
                cursorX += segWidth
                if (cursorX < size.width) {
                    drawRect(
                        color = Color.White,
                        topLeft = Offset((cursorX - 2f).coerceAtLeast(0f), 0f),
                        size = Size(3f, size.height)
                    )
                }
            }
        }
        if (activeRecordingMs > 0L && cursorX < size.width) {
            val activeWidth = (activeRecordingMs / safeMax) * size.width
            drawRect(
                color = activeColor,
                topLeft = Offset(cursorX, 0f),
                size = Size(activeWidth.coerceAtMost(size.width - cursorX), size.height)
            )
        }
    }
}

@Composable
fun RuleOfThirdsGrid(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val lineColor = Color.White.copy(alpha = 0.34f)
        val thirdW = size.width / 3f
        val thirdH = size.height / 3f
        drawLine(lineColor, Offset(thirdW, 0f), Offset(thirdW, size.height), strokeWidth = 1.5f)
        drawLine(lineColor, Offset(thirdW * 2f, 0f), Offset(thirdW * 2f, size.height), strokeWidth = 1.5f)
        drawLine(lineColor, Offset(0f, thirdH), Offset(size.width, thirdH), strokeWidth = 1.5f)
        drawLine(lineColor, Offset(0f, thirdH * 2f), Offset(size.width, thirdH * 2f), strokeWidth = 1.5f)
    }
}

@Composable
fun FilterPresetStrip(
    filters: List<FilterPreset>,
    selectedFilterId: String,
    intensity: Float,
    onSelectFilter: (String) -> Unit,
    onIntensityChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (selectedFilterId != "original") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.label_filter_intensity),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(12.dp))
                Slider(
                    value = intensity,
                    onValueChange = onIntensityChange,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("filter_intensity_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.secondary,
                        activeTrackColor = MaterialTheme.colorScheme.secondary
                    )
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${(intensity * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filters, key = { it.id }) { filter ->
                val isSelected = filter.id == selectedFilterId
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectFilter(filter.id) }
                        .padding(4.dp)
                        .testTag("filter_item_${filter.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (filter.thumbnailAssetPath != null) {
                            AsyncImage(
                                model = filter.thumbnailAssetPath,
                                contentDescription = filter.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = filter.name,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = filter.name,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun FilterTintOverlay(
    filter: FilterPreset?,
    intensity: Float,
    modifier: Modifier = Modifier
) {
    if (filter == null || filter.id == "original" || intensity <= 0.01f) return
    val tint = Color(
        red = filter.tintRed.coerceIn(0f, 1.2f).coerceAtMost(1f),
        green = filter.tintGreen.coerceIn(0f, 1.2f).coerceAtMost(1f),
        blue = filter.tintBlue.coerceIn(0f, 1.2f).coerceAtMost(1f),
        alpha = (0.18f * intensity).coerceIn(0f, 0.28f)
    )
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(tint.copy(alpha = tint.alpha * 0.6f), tint)
                )
            )
    )
}

@Composable
fun ColorGradeOverlay(
    adjustments: ColorAdjustments,
    modifier: Modifier = Modifier
) {
    if (adjustments.isDefault) return
    Box(modifier = modifier.fillMaxSize()) {
        // Brightness veil
        if (adjustments.brightness > 0.01f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = (adjustments.brightness * 0.42f).coerceAtMost(0.28f)))
            )
        } else if (adjustments.brightness < -0.01f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = (-adjustments.brightness * 0.55f).coerceAtMost(0.35f)))
            )
        }
        // Warmth / Cool cast
        if (adjustments.warmth > 0.01f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0xFFFF9E44).copy(alpha = (adjustments.warmth * 0.30f).coerceAtMost(0.22f)))
            )
        } else if (adjustments.warmth < -0.01f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0xFF3CA8FF).copy(alpha = (-adjustments.warmth * 0.30f).coerceAtMost(0.22f)))
            )
        }
        // Desaturation wash approximation
        if (adjustments.saturation < 0.85f) {
            val amount = ((1f - adjustments.saturation) * 0.32f).coerceIn(0f, 0.32f)
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0xFF888B92).copy(alpha = amount))
            )
        }
        // Contrast subtle depth scrim
        if (adjustments.contrast > 1.05f) {
            val alpha = ((adjustments.contrast - 1f) * 0.14f).coerceIn(0f, 0.12f)
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = alpha))
            )
        }
        // Radial Vignette
        if (adjustments.vignette > 0.02f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = (adjustments.vignette * 0.85f).coerceIn(0f, 0.8f))
                        ),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = size.maxDimension * 0.72f
                    )
                )
            }
        }
    }
}

@Composable
fun TextOverlayCanvasLayer(
    overlays: List<TextOverlayItem>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    onMove: (String, Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    if (overlays.isEmpty()) return
    val density = LocalDensity.current
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
        val heightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }

        overlays.forEach { item ->
            val isSelected = item.id == selectedId
            val color = parseOverlayColor(item.colorHex)
            val xPx = (item.positionX * widthPx).roundToInt()
            val yPx = (item.positionY * heightPx).roundToInt()

            val bgModifier = when (item.style) {
                TextStylePreset.PILL -> Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.68f))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                TextStylePreset.SUBTITLE -> Modifier
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                TextStylePreset.OUTLINE -> Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                TextStylePreset.NEON -> Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            }

            val shadow = when (item.style) {
                TextStylePreset.NEON -> Shadow(color = color, offset = Offset.Zero, blurRadius = 18f)
                TextStylePreset.OUTLINE -> Shadow(color = Color.Black, offset = Offset(2f, 2f), blurRadius = 6f)
                else -> null
            }

            Box(
                modifier = Modifier
                    .offset { IntOffset((xPx - 80).coerceIn(0, (widthPx - 120).toInt().coerceAtLeast(0)), (yPx - 28).coerceIn(0, (heightPx - 56).toInt().coerceAtLeast(0))) }
                    .then(
                        if (isSelected) Modifier.border(1.5.dp, MaterialTheme.colorScheme.secondary, RoundedCornerShape(12.dp))
                        else Modifier
                    )
                    .pointerInput(item.id, widthPx, heightPx) {
                        detectDragGestures(
                            onDragStart = { onSelect(item.id) },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val nextX = (item.positionX + dragAmount.x / widthPx).coerceIn(0.1f, 0.9f)
                                val nextY = (item.positionY + dragAmount.y / heightPx).coerceIn(0.1f, 0.9f)
                                onMove(item.id, nextX, nextY)
                            }
                        )
                    }
                    .clickable { onSelect(item.id) }
                    .then(bgModifier)
            ) {
                Text(
                    text = item.text,
                    color = color,
                    fontSize = (18f * item.scale.coerceIn(0.6f, 2.0f)).sp,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium.copy(shadow = shadow),
                    maxLines = 3
                )
            }
        }
    }
}

private fun parseOverlayColor(hex: String): Color = try {
    Color(android.graphics.Color.parseColor(hex))
} catch (_: Exception) {
    Color.White
}

@Composable
fun ActiveEffectOverlay(
    activeEffects: List<EffectSegment>,
    modifier: Modifier = Modifier
) {
    if (activeEffects.isEmpty()) return
    val latest = activeEffects.last().preset
    val infiniteTransition = rememberInfiniteTransition(label = "effect_fx")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Box(modifier = modifier.fillMaxSize()) {
        when {
            latest.assetFolder.contains("flashWhite") -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = 0.48f * pulse))
                )
            }
            latest.splitCount > 1 -> {
                val rows = when (latest.splitCount) {
                    2 -> 2; 3 -> 3; 4 -> 2; 6 -> 3; 9 -> 3; else -> 1
                }
                val cols = when (latest.splitCount) {
                    4, 6 -> 2; 9 -> 3; else -> 1
                }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    for (r in 1 until rows) {
                        val y = size.height * r / rows
                        drawLine(Color.White.copy(alpha = 0.75f), Offset(0f, y), Offset(size.width, y), strokeWidth = 3f)
                    }
                    for (c in 1 until cols) {
                        val x = size.width * c / cols
                        drawLine(Color.White.copy(alpha = 0.75f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 3f)
                    }
                }
            }
            latest.assetFolder.contains("70s") -> {
                Box(Modifier.fillMaxSize().background(Color(0x33D4A359)))
            }
            latest.assetFolder.contains("blackWhite") -> {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)))
            }
            latest.assetFolder.contains("x-signal") || latest.assetFolder.contains("skinNeedling") -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val bandY = size.height * pulse
                    drawRect(Color(0x55FF3B5C), Offset(0f, bandY - 24f), Size(size.width, 14f))
                    drawRect(Color(0x5523BDB1), Offset(0f, bandY + 12f), Size(size.width, 10f))
                }
            }
            else -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(color = latest.accentColor.copy(alpha = 0.35f + 0.35f * pulse), style = Stroke(width = 8f))
                }
            }
        }

        Surface(
            color = latest.accentColor.copy(alpha = 0.88f),
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
        ) {
            Text(
                text = "FX · ${latest.name}",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun StudioToastBanner(
    message: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 6.dp,
        modifier = modifier
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )
    }
}

@Composable
fun TimecodeBadge(
    currentMs: Long,
    totalMs: Long,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.Black.copy(alpha = 0.56f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Text(
            text = "${MediaUtils.formatTimeMs(currentMs)} / ${MediaUtils.formatTimeMs(totalMs)}",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}
