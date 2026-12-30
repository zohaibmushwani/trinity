package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.domain.engine.EvaluatedKeyframe
import com.trinity.sample.domain.engine.InterpolationEngine
import com.trinity.sample.domain.engine.OwnMoves
import com.trinity.sample.ui.components.Dial
import com.trinity.sample.ui.components.DialPanel
import com.trinity.sample.ui.components.MovieStrip
import com.trinity.sample.ui.components.press
import com.trinity.sample.ui.theme.Glass
import com.trinity.sample.ui.theme.Ink
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import kotlin.math.roundToInt

private val VioletLight = Color(0xFFB98CFF)

/** The user sets the clip at some moments, and it moves in between. [atMs] is the moment on screen, from the start of the clip. */
@Composable
internal fun OwnMovesPanel(
    clip: MediaClip, atMs: Long, frame: Bitmap?, onSet: (EvaluatedKeyframe) -> Unit, onSeek: (Long) -> Unit, onRemove: (String) -> Unit
) {
    val now = InterpolationEngine.poseOf(clip, atMs)
    val here = OwnMoves.near(clip, atMs)
    val endGesture = LocalEndGesture.current
    val keep = {
        onSet(now)
        endGesture()
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        // The clip, to go to another moment without leaving. The timeline is behind this panel.
        MovieStrip(
            remember(clip) { EditorSnapshot(clips = listOf(clip)) }, { atMs }, onSeek, stringResource(R.string.moves_strip),
            Modifier.padding(horizontal = 16.dp).height(52.dp).testTag("moment_strip"), picture = frame, marks = clip.keyframes.map { it.timeOffsetMs }
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            if (clip.keyframes.isEmpty()) {
                Text(
                    stringResource(R.string.moves_hint), style = MaterialTheme.typography.labelLarge, color = TextSecondary, modifier = Modifier.weight(1f)
                )
                MomentPill(stringResource(R.string.moves_keep), false, keep)
            } else {
                val before = OwnMoves.before(clip, atMs)
                val after = OwnMoves.after(clip, atMs)
                Step(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.moves_before), before, onSeek, "moment_before")
                if (here == null) MomentPill(stringResource(R.string.moves_keep), false, keep)
                else MomentPill(stringResource(R.string.moves_count, clip.keyframes.indexOf(here) + 1, clip.keyframes.size), true) { onRemove(here.id) }
                Step(Icons.AutoMirrored.Rounded.ArrowForward, stringResource(R.string.moves_after), after, onSeek, "moment_after")
            }
        }
        val dials = listOf(
            Dial(stringResource(R.string.look_size), Icons.Rounded.OpenInFull, now.scale, 0.2f..3f, percent(now.scale), 1f) { onSet(now.copy(scale = it)) },
            Dial(stringResource(R.string.animate_sideways), Icons.Rounded.SwapHoriz, now.offsetX, -0.8f..0.8f, signed(now.offsetX * 100, "%")) { onSet(now.copy(offsetX = it)) },
            Dial(stringResource(R.string.animate_up_down), Icons.Rounded.SwapVert, now.offsetY, -0.8f..0.8f, signed(now.offsetY * 100, "%")) { onSet(now.copy(offsetY = it)) },
            Dial(stringResource(R.string.animate_turn), Icons.AutoMirrored.Rounded.RotateRight, now.rotationDeg, -180f..180f, "${now.rotationDeg.roundToInt()}°") { onSet(now.copy(rotationDeg = it)) },
            Dial(stringResource(R.string.look_opacity), Icons.Rounded.Opacity, now.opacity, 0f..1f, percent(now.opacity), 1f) { onSet(now.copy(opacity = it)) }
        )
        val volume = Dial(stringResource(R.string.tool_volume), Icons.AutoMirrored.Rounded.VolumeUp, now.volume, 0f..1f, percent(now.volume), 1f) { onSet(now.copy(volume = it)) }
        DialPanel(if (clip.isFreezeFrame) dials else dials + volume, VioletLight, endGesture)
    }
}

/** Keeps the moment on screen, or, when it is a kept one, says which and takes it away. */
@Composable
private fun MomentPill(label: String, isHere: Boolean, onClick: () -> Unit) {
    val ink = if (isHere) Ink else TextPrimary
    Row(
        Modifier.press(onClick = onClick).background(if (isHere) Color.White else Glass, CircleShape).heightIn(min = 48.dp).padding(horizontal = 16.dp).testTag("moment"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Rounded.Diamond, null, tint = if (isHere) Color(0xFF7446F5) else VioletLight, modifier = Modifier.size(18.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = ink, maxLines = 1)
        if (isHere) Icon(Icons.Rounded.Close, stringResource(R.string.tool_delete), tint = ink, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun Step(icon: ImageVector, label: String, toMs: Long?, onSeek: (Long) -> Unit, tag: String) {
    IconButton({ toMs?.let(onSeek) }, Modifier.size(48.dp).testTag(tag), enabled = toMs != null) {
        Icon(icon, label, tint = if (toMs != null) TextPrimary else Color.White.copy(alpha = 0.3f), modifier = Modifier.size(26.dp))
    }
}
