package com.trinity.sample.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.Platform
import com.trinity.sample.engine.ExportPlan
import com.trinity.sample.ui.theme.Smoke
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.VideoBlue

/**
 * A small button on the preview and the guide it switches on. The button is there while [isChoosing], such
 * as in the Shape panel, and as long as a guide is on. Only for tall videos, which fill a phone's screen.
 */
@Composable
fun SafeAreaGuides(project: EditorSnapshot, isChoosing: Boolean) {
    var place by rememberSaveable { mutableStateOf<Platform?>(null) }
    var isOpen by remember { mutableStateOf(false) }
    if (ExportPlan.aspect(project) > 0.6f) return
    Box(Modifier.fillMaxSize()) {
        place?.let { SafeAreaGuide(it) }
        if (isChoosing || place != null) Box(Modifier.align(AbsoluteAlignment.TopLeft).padding(6.dp)) {
            GlassButton(Icons.Rounded.PhoneAndroid, stringResource(R.string.guide_show), { isOpen = true }, Modifier.testTag("guide_button"), active = place != null, fill = Smoke)
            DropdownMenu(isOpen, { isOpen = false }) {
                (listOf(null) + Platform.entries.filter { it.covered != null }).forEach { choice ->
                    DropdownMenuItem(
                        text = { Text(stringResource(choice?.labelRes ?: R.string.guide_none), style = MaterialTheme.typography.bodyLarge, color = if (choice == place) VideoBlue else TextPrimary) },
                        leadingIcon = { Icon(choice?.icon ?: Icons.Rounded.Block, null, tint = if (choice == place) VideoBlue else TextPrimary) },
                        onClick = {
                            place = choice
                            isOpen = false
                        }
                    )
                }
            }
        }
    }
}

/** Shades what [platform] covers with its own buttons and words. It is drawn over the preview and never saved. */
@Composable
fun SafeAreaGuide(platform: Platform, modifier: Modifier = Modifier) {
    val covered = platform.covered ?: return
    val words = stringResource(R.string.guide_covered, stringResource(platform.labelRes))
    Canvas(modifier.fillMaxSize().semantics { contentDescription = words }) {
        val free = Rect(size.width * covered.left, size.height * covered.top, size.width * (1 - covered.right), size.height * (1 - covered.bottom))
        val inside = Path().apply { addRect(free) }
        clipPath(inside, ClipOp.Difference) { drawRect(Color.Black.copy(alpha = 0.42f)) }
        drawRect(
            Color.White.copy(alpha = 0.9f), free.topLeft, free.size,
            style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
        )
        // The buttons and words themselves, so that it is clear what the shade stands for.
        val ink = Color.White.copy(alpha = 0.75f)
        val dot = size.width * 0.042f
        val x = size.width * (1 - covered.right / 2)
        val step = size.height * 0.075f
        repeat(4) { i -> drawCircle(ink, dot, Offset(x, free.bottom - step * (3 - i) - dot)) }
        fun line(left: Float, y: Float, wide: Float) =
            drawRoundRect(ink, Offset(size.width * left, y), Size(size.width * wide, size.height * 0.011f), CornerRadius(size.height * 0.006f))
        val room = size.height * covered.bottom
        listOf(0.3f, 0.62f, 0.48f).forEachIndexed { i, wide -> line(0.06f, free.bottom + room * (0.16f + 0.17f * i), wide) }
        repeat(5) { i -> drawCircle(ink, dot * 0.7f, Offset(size.width * (0.1f + 0.2f * i), size.height - room * 0.18f)) }
        line(0.32f, size.height * covered.top * 0.55f, 0.36f)
    }
}
