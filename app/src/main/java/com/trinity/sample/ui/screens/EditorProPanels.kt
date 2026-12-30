package com.trinity.sample.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.RoundedCorner
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.data.model.PipOverlayItem
import com.trinity.sample.ui.components.Dial
import com.trinity.sample.ui.components.DialPanel
import com.trinity.sample.ui.theme.VideoBlue
import kotlin.math.abs
import kotlin.math.sin

/** Size and look of a picture or video that lies over the main video. */
@Composable
fun OverlayLookPanel(item: PipOverlayItem, onUpdate: ((PipOverlayItem) -> PipOverlayItem) -> Unit) {
    val dials = listOf(
        Dial(stringResource(R.string.look_size), Icons.Rounded.OpenInFull, item.scale, 0.1f..1f, percent(item.scale), 0.1f) { v -> onUpdate { it.copy(scale = v) } },
        Dial(stringResource(R.string.look_opacity), Icons.Rounded.Opacity, item.opacity, 0.1f..1f, percent(item.opacity), 0.1f) { v -> onUpdate { it.copy(opacity = v) } },
        Dial(stringResource(R.string.look_corners), Icons.Rounded.RoundedCorner, item.cornerRadiusDp / 48f, 0f..1f, percent(item.cornerRadiusDp / 48f)) { v -> onUpdate { it.copy(cornerRadiusDp = v * 48f) } }
    )
    val sound = Dial(stringResource(R.string.volume), Icons.AutoMirrored.Rounded.VolumeUp, item.volume, 0f..1f, percent(item.volume)) { v -> onUpdate { it.copy(volume = v) } }
    DialPanel(if (item.isVideo) dials + sound else dials, VideoBlue, LocalEndGesture.current, Modifier.padding(bottom = 16.dp))
}

/** Sound bars as a quiet pattern on cards and covers. */
@Composable
internal fun SoundPattern(color: Color, modifier: Modifier = Modifier, seed: Int = 1) {
    Canvas(modifier) {
        val step = 9.dp.toPx()
        val wide = 5.dp.toPx()
        for (i in 0..(size.width / step).toInt()) {
            val tall = size.height * (0.15f + 0.6f * abs(sin(i * 0.55f + seed) * sin(i * 0.21f + seed * 2)))
            drawRoundRect(color, Offset(i * step, size.height - tall), Size(wide, tall + wide), CornerRadius(wide / 2))
        }
    }
}

