package com.trinity.sample.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.engine.SaveState
import com.trinity.sample.ui.theme.DangerRed
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.Glass
import com.trinity.sample.ui.theme.GlassEdge
import com.trinity.sample.ui.theme.SuccessGreen
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary

/** The save that goes on, or has just ended, on screens other than the save screen. */
@Composable
fun SavingChip(state: SaveState, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier.fillMaxWidth().press(onClick = onOpen).background(Glass, shape).border(1.dp, GlassEdge, shape).heightIn(min = 56.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp).testTag("saving_chip"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (state) {
            is SaveState.Working -> Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val line = 4.dp.toPx()
                    val box = Size(size.width - line, size.height - line)
                    drawArc(Glass, 0f, 360f, false, Offset(line / 2, line / 2), box, style = Stroke(line))
                    drawArc(Fill.Sun, -90f, 360f * state.progress, false, Offset(line / 2, line / 2), box, style = Stroke(line, cap = StrokeCap.Round))
                }
            }
            is SaveState.Done -> Icon(Icons.Rounded.CheckCircle, null, tint = SuccessGreen, modifier = Modifier.size(30.dp))
            is SaveState.Failed -> Icon(Icons.Rounded.ErrorOutline, null, tint = DangerRed, modifier = Modifier.size(30.dp))
        }
        Column(Modifier.weight(1f)) {
            val (title, detail) = when (state) {
                is SaveState.Working -> R.string.chip_saving to timeLeftText(LocalContext.current.resources, state.secondsLeft)
                is SaveState.Done -> R.string.chip_saved to stringResource(R.string.save_note_open)
                is SaveState.Failed -> R.string.chip_not_saved to state.message
            }
            Text(stringResource(title, state.title), style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, style = MaterialTheme.typography.labelMedium, color = TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (state is SaveState.Working) {
            Text(stringResource(R.string.percent, (state.progress * 100).toInt()), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
    }
}
