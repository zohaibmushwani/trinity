package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import androidx.annotation.StringRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.EnterPreset
import com.trinity.sample.data.model.LoopPreset
import com.trinity.sample.data.model.Motion
import com.trinity.sample.data.repository.FilmstripCache
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.MotionMath
import com.trinity.sample.domain.engine.MotionPart
import com.trinity.sample.domain.engine.MotionPose
import com.trinity.sample.domain.engine.Motions
import com.trinity.sample.domain.engine.TimelineEditor
import com.trinity.sample.engine.OverlayPainter
import com.trinity.sample.engine.Picture
import com.trinity.sample.engine.Scene
import com.trinity.sample.ui.components.PictureChoice
import com.trinity.sample.ui.components.Tabs
import com.trinity.sample.ui.components.choiceWidth
import com.trinity.sample.ui.components.drawFilling
import com.trinity.sample.ui.viewmodel.StudioViewModel
import com.trinity.sample.ui.viewmodel.chooseMotion
import com.trinity.sample.ui.viewmodel.playMotion
import com.trinity.sample.ui.viewmodel.setMotionLength
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val VioletLight = Color(0xFFB98CFF)

/**
 * What moves in the choices. [steps] is the item, or a title with more and more letters, the last
 * one whole. Without [behind] the item fills the screen, as a clip does.
 */
internal class MovingItem(val steps: List<ImageBitmap>, val behind: ImageBitmap?)

/** Ready movements for a clip, a title, a sticker or a picture on the video. */
@Composable
internal fun MotionTool(project: EditorSnapshot, item: ItemRef, viewModel: StudioViewModel, frame: Bitmap?) {
    val motion = Motions.of(project, item) ?: return
    val span = TimelineEditor.span(project, item) ?: return
    var part by rememberSaveable(item.id) { mutableStateOf(MotionPart.IN) }
    CompositionLocalProvider(LocalEndGesture provides {
        viewModel.endGesture()
        viewModel.playMotion(item, part)
    }) {
        MotionPanel(
            motion, part, { part = it }, rememberMovingItem(project, item, frame), item.kind == ItemKind.TEXT, Motions.longestMs(span.endMs - span.startMs),
            { change -> viewModel.chooseMotion(item, part, change) }, { viewModel.setMotionLength(item, part, it) }
        )
    }
}

@Composable
internal fun MotionPanel(
    motion: Motion, part: MotionPart, onPart: (MotionPart) -> Unit, item: MovingItem?, isTitle: Boolean, longestMs: Long,
    onChange: ((Motion) -> Motion) -> Unit, onLength: (Long) -> Unit,
    /** Runs from 0 to 1 again and again. */
    clock: State<Float> = rememberInfiniteTransition(label = "motion").animateFloat(
        0f, 1f, infiniteRepeatable(tween(MotionMath.LOOP_MS.toInt(), easing = LinearEasing)), label = "time"
    )
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Tabs(
            listOf(stringResource(R.string.motion_in), stringResource(R.string.motion_out), stringResource(R.string.motion_loop)), part.ordinal,
            { onPart(MotionPart.entries[it]) }, Modifier.padding(horizontal = 16.dp)
        )
        // Each part has a row of its own, that starts at what is chosen.
        key(part) {
            if (part == MotionPart.LOOP) {
                Choices(LoopPreset.entries, motion.loop, { it.title }, { it.name }, item, { preset -> MotionMath.loop(preset, clock.value) }) { choice ->
                    onChange { it.copy(loop = choice) }
                }
                PanelLabel(stringResource(R.string.motion_loop_hint), Modifier.padding(vertical = 12.dp))
            } else {
                val isIn = part == MotionPart.IN
                val chosen = if (isIn) motion.enter else motion.leave
                Choices(
                    EnterPreset.entries.filter { isTitle || !it.isTextOnly }, chosen, { it.title }, { it.name }, item,
                    // It moves in the middle of the time and rests before and after. At the end it is there again.
                    { preset ->
                        val p = ((clock.value - 0.15f) / 0.45f).coerceIn(0f, 1f)
                        if (isIn) MotionMath.pose(preset, p) else MotionMath.leaving(preset, if (clock.value > 0.85f) 1f else 1f - p)
                    }
                ) { choice -> onChange { if (isIn) it.copy(enter = choice) else it.copy(leave = choice) } }
                if (chosen == EnterPreset.NONE) {
                    PanelLabel(stringResource(if (isIn) R.string.motion_in_hint else R.string.motion_out_hint), Modifier.padding(vertical = 12.dp))
                } else {
                    val seconds = (if (isIn) motion.enterMs else motion.leaveMs).coerceAtMost(longestMs) / 1000f
                    if (longestMs > Motions.SHORTEST_MS) StudioLabeledSlider(
                        stringResource(R.string.motion_length), seconds, Motions.SHORTEST_MS / 1000f..longestMs / 1000f,
                        stringResource(R.string.seconds, "%.1f".format(seconds)), VioletLight, neutral = Motions.SHORTEST_MS / 1000f
                    ) { onLength((it * 1000).toLong()) }
                }
            }
        }
    }
}

@Composable
private fun <T> Choices(
    all: List<T>, chosen: T, title: (T) -> Int, name: (T) -> String, item: MovingItem?, pose: (T) -> MotionPose, onChoose: (T) -> Unit
) {
    val list = rememberLazyListState((all.indexOf(chosen) - 1).coerceAtLeast(0))
    LazyRow(state = list, horizontalArrangement = Arrangement.spacedBy(2.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
        items(all, key = { name(it) }) { choice ->
            PictureChoice(
                stringResource(title(choice)), choice == chosen, { onChoose(choice) }, Modifier.testTag("motion_${name(choice).lowercase()}"), choiceWidth(), 100.dp
            ) {
                // The pose is read while drawing, so that a moving choice is only drawn again.
                if (item != null) Canvas(Modifier.fillMaxSize()) { drawMoved(item, pose(choice)) }
            }
        }
    }
}

private fun DrawScope.drawMoved(item: MovingItem, pose: MotionPose) {
    val back = item.behind
    if (back != null) drawFilling(back) else drawRect(Color.Black)
    if (back != null) drawRect(Color.Black, alpha = 0.45f)
    val picture = item.steps[(pose.reveal * (item.steps.size - 1)).roundToInt()]
    // A clip fills the choice; a title or a sticker keeps some room around it to move in.
    val fit = if (back == null) maxOf(size.width / picture.width, size.height / picture.height)
    else minOf(size.width * 0.8f / picture.width, size.height * 0.4f / picture.height)
    val w = (picture.width * fit * pose.scale).roundToInt()
    val h = (picture.height * fit * pose.scale).roundToInt()
    // The name of the choice covers the lower part.
    val x = size.width * (0.5f + pose.offsetX)
    val y = size.height * ((if (back == null) 0.5f else 0.38f) + pose.offsetY)
    clipRect {
        rotate(pose.rotationDeg, Offset(x, y)) {
            drawImage(
                picture, dstOffset = IntOffset((x - w / 2f).roundToInt(), (y - h / 2f).roundToInt()), dstSize = IntSize(w.coerceAtLeast(1), h.coerceAtLeast(1)),
                alpha = pose.opacity.coerceIn(0f, 1f)
            )
        }
    }
}

/** The item itself, painted as it is on the video. */
@Composable
private fun rememberMovingItem(project: EditorSnapshot, item: ItemRef, frame: Bitmap?): MovingItem? {
    val clip = project.clips.find { it.id == item.id }
    if (item.kind == ItemKind.CLIP) {
        val poster = rememberPoster(clip) ?: return null
        return remember(poster) { MovingItem(listOf(poster.asImageBitmap()), null) }
    }
    val words = project.textOverlays.find { it.id == item.id }?.let { Scene.text(it).picture }
        ?: project.stickers.find { it.id == item.id }?.let { Scene.sticker(it).picture }
    val overlay = project.pipOverlays.find { it.id == item.id }
    val behind = remember(frame) { (frame ?: Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)).asImageBitmap() }
    val steps by produceState<List<ImageBitmap>?>(null, words, overlay?.path) {
        value = withContext(Dispatchers.Default) {
            if (words is Picture.Text) paintSteps(words)
            else overlay?.let { FilmstripCache.poster(it.path, !it.isVideo) }?.let { listOf(it.asImageBitmap()) }
        }
    }
    return steps?.let { ready -> remember(ready, behind) { MovingItem(ready, behind) } }
}

/** The words with no letters, with some, and with all of them. */
internal fun paintSteps(words: Picture.Text): List<ImageBitmap> = List(TYPE_STEPS + 1) { step ->
    val letters = if (step == TYPE_STEPS) Int.MAX_VALUE else words.text.length * step / TYPE_STEPS
    OverlayPainter.paint(words.copy(letters = letters), PAINT_WIDTH, PAINT_HEIGHT).asImageBitmap()
}

private const val TYPE_STEPS = 6
private const val PAINT_WIDTH = 540
private const val PAINT_HEIGHT = 960

@get:StringRes
private val EnterPreset.title: Int
    get() = when (this) {
        EnterPreset.NONE -> R.string.motion_none
        EnterPreset.FADE -> R.string.motion_fade
        EnterPreset.SLIDE_LEFT -> R.string.motion_slide_left
        EnterPreset.SLIDE_RIGHT -> R.string.motion_slide_right
        EnterPreset.SLIDE_UP -> R.string.motion_slide_up
        EnterPreset.SLIDE_DOWN -> R.string.motion_slide_down
        EnterPreset.GROW -> R.string.motion_grow
        EnterPreset.SHRINK -> R.string.motion_shrink
        EnterPreset.POP -> R.string.motion_pop
        EnterPreset.SPIN -> R.string.motion_spin
        EnterPreset.DROP -> R.string.motion_drop
        EnterPreset.TYPE -> R.string.motion_type
    }

@get:StringRes
private val LoopPreset.title: Int
    get() = when (this) {
        LoopPreset.NONE -> R.string.motion_none
        LoopPreset.PULSE -> R.string.motion_pulse
        LoopPreset.SWING -> R.string.motion_swing
        LoopPreset.FLOAT -> R.string.motion_float
        LoopPreset.SHAKE -> R.string.motion_shake
        LoopPreset.BLINK -> R.string.motion_blink
        LoopPreset.TURN -> R.string.motion_turn
    }
