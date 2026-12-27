package com.trinity.sample.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.ui.theme.Ink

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
fun StudioToastBanner(
    message: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White, shape = RoundedCornerShape(24.dp), shadowElevation = 6.dp,
        modifier = modifier.padding(horizontal = 24.dp).semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Text(
            message, style = MaterialTheme.typography.labelLarge, color = Ink, textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
        )
    }
}
