package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.Framing
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.CropArea
import com.trinity.sample.data.repository.FilmstripCache
import com.trinity.sample.domain.engine.ClipTimeMap
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.TimelineEditor
import com.trinity.sample.engine.CropBox
import com.trinity.sample.engine.CropHandle
import com.trinity.sample.engine.CropStage
import com.trinity.sample.engine.FramingMath
import com.trinity.sample.engine.UvMap
import com.trinity.sample.ui.components.GlassButton
import com.trinity.sample.ui.components.GlowBackdrop
import com.trinity.sample.ui.components.StudioSlider
import com.trinity.sample.ui.components.press
import com.trinity.sample.ui.theme.Glass
import com.trinity.sample.ui.theme.GlassEdge
import com.trinity.sample.ui.theme.Ink
import com.trinity.sample.ui.theme.StudioDock
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.theme.VideoBlue
import kotlin.math.abs
import kotlin.math.roundToInt

/** The shapes a crop can be held to. ORIGINAL is the shape of the picture itself. */
internal enum class CropShape(val numbers: String?, val ratio: Float?) {
    FREE(null, null), ORIGINAL(null, null), TALL("9:16", 9f / 16), SQUARE("1:1", 1f), FEED("4:5", 4f / 5), WIDE("16:9", 16f / 9),
    PORTRAIT("3:4", 3f / 4), LANDSCAPE("4:3", 4f / 3);

    fun ratioFor(stage: CropStage): Float? = if (this == ORIGINAL) stage.width / stage.height else ratio

    /** The shape after a quarter turn. */
    val turned: CropShape
        get() = when (this) {
            TALL -> WIDE
            WIDE -> TALL
            PORTRAIT -> LANDSCAPE
            LANDSCAPE -> PORTRAIT
            FEED -> FREE
            else -> this
        }
}

/** Crops the clip or overlay [item] over the whole screen. Nothing in the project changes before [onDone]. */
@Composable
internal fun CropScreen(
    project: EditorSnapshot, item: ItemRef, atMs: Long, onCancel: () -> Unit, onDone: (Framing, Int, Int) -> Unit
) {
    val clip = project.clips.find { it.id == item.id }
    val overlay = project.pipOverlays.find { it.id == item.id }
    val picture by produceState<Bitmap?>(null, item) {
        if (clip != null) {
            val still = clip.freezeImagePath?.takeIf { clip.isFreezeFrame }
            // The picture of the timeline is there at once, the exact one takes a moment.
            value = FilmstripCache.poster(still ?: clip.path, still != null)
            if (still == null) FilmstripCache.pictureAt(clip.path, sourceMs(project, item, clip, atMs))?.let { value = it }
        } else if (overlay != null) {
            value = FilmstripCache.poster(overlay.path, !overlay.isVideo)
            if (overlay.isVideo) FilmstripCache.pictureAt(overlay.path, overlay.trimStartMs + (atMs - overlay.startMs).coerceAtLeast(0L))?.let { value = it }
        }
    }
    BackHandler(onBack = onCancel)
    val width = clip?.displayWidth ?: overlay?.width?.takeIf { it > 0 } ?: picture?.width ?: 0
    val height = clip?.displayHeight ?: overlay?.height?.takeIf { it > 0 } ?: picture?.height ?: 0
    if (width > 0 && height > 0) {
        CropLayout(picture, width, height, clip?.framing ?: overlay?.framing ?: Framing(), onCancel) { onDone(it, width, height) }
    } else Box(Modifier.fillMaxSize().background(StudioDock).pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } }.safeDrawingPadding()) {
        CircularProgressIndicator(color = VideoBlue, modifier = Modifier.align(Alignment.Center))
        GlassButton(Icons.Rounded.Close, stringResource(R.string.cancel), onCancel, Modifier.padding(12.dp))
    }
}

private fun sourceMs(project: EditorSnapshot, item: ItemRef, clip: MediaClip, atMs: Long): Long {
    val start = TimelineEditor.span(project, item)?.startMs ?: 0L
    return clip.safeTrimStartMs + ClipTimeMap.of(clip).toSourceMs((atMs - start).coerceIn(0L, clip.effectiveDurationMs).toDouble()).toLong()
}

private val FramingSaver = listSaver<Framing, Any>(
    save = { listOf(it.crop.left, it.crop.top, it.crop.right, it.crop.bottom, it.quarterTurns, it.straightenDeg, it.mirrorX, it.mirrorY) },
    restore = {
        Framing(CropArea(it[0] as Float, it[1] as Float, it[2] as Float, it[3] as Float), it[4] as Int, it[5] as Float, it[6] as Boolean, it[7] as Boolean)
    }
)

/** The crop screen with its picture already loaded, so that it can be drawn in tests. */
@Composable
internal fun CropLayout(picture: Bitmap?, width: Int, height: Int, framing: Framing, onCancel: () -> Unit, onDone: (Framing) -> Unit) {
    var saved by rememberSaveable(stateSaver = FramingSaver) { mutableStateOf(framing) }
    var shape by rememberSaveable { mutableStateOf(CropShape.FREE) }
    var stage by remember { mutableStateOf(CropStage.of(width.toFloat(), height.toFloat(), saved)) }
    var isTilting by remember { mutableStateOf(false) }
    fun show(next: CropStage) {
        stage = next
        saved = next.framing
    }
    val image = remember(picture) { picture?.asImageBitmap() }

    // Nothing below may be touched through this screen.
    Box(Modifier.fillMaxSize().background(StudioDock).pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } }.testTag("crop_screen")) {
        GlowBackdrop(picture, fadeFrom = 0.5f)
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                GlassButton(Icons.Rounded.Close, stringResource(R.string.cancel), onCancel, Modifier.testTag("crop_cancel"))
                Text(
                    stringResource(R.string.tool_crop), style = MaterialTheme.typography.titleLarge, color = TextPrimary,
                    textAlign = TextAlign.Center, modifier = Modifier.weight(1f)
                )
                Box(Modifier.size(48.dp).press { onDone(stage.framing) }.testTag("crop_done"), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(44.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Check, stringResource(R.string.action_done), tint = Ink, modifier = Modifier.size(26.dp))
                    }
                }
            }
            CropPicture(image, stage, shape.ratioFor(stage), isTilting, ::show, Modifier.fillMaxWidth().weight(1f))
            val sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp).background(StudioDock.copy(alpha = 0.94f), sheet).border(1.dp, GlassEdge, sheet)
                    .padding(top = 12.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
                    items(CropShape.entries) { option ->
                        ShapeTile(option, option == shape, image, stage) {
                            shape = option
                            option.ratioFor(stage)?.let { show(stage.shaped(it)) }
                        }
                    }
                }
                TiltDial(stage.seenTilt, { isTilting = it }) { show(stage.tilted(it)) }
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                    val part = Modifier.weight(1f)
                    RoundAction(Icons.AutoMirrored.Rounded.RotateRight, stringResource(R.string.crop_turn), true, part.testTag("crop_turn")) {
                        shape = shape.turned
                        show(stage.turned())
                    }
                    RoundAction(Icons.Rounded.Flip, stringResource(R.string.crop_mirror), true, part.testTag("crop_mirror")) { show(stage.mirroredSideways()) }
                    RoundAction(Icons.Rounded.Flip, stringResource(R.string.crop_flip), true, part.testTag("crop_flip"), turned = 90f) { show(stage.mirroredUpsideDown()) }
                    RoundAction(Icons.Rounded.Refresh, stringResource(R.string.reset), !saved.isDefault, part.testTag("crop_reset")) {
                        shape = CropShape.FREE
                        show(CropStage(width.toFloat(), height.toFloat()))
                    }
                }
            }
        }
    }
}

/** The whole picture, and the frame over it. The picture lies still while the frame is dragged. */
@Composable
private fun CropPicture(
    image: ImageBitmap?, stage: CropStage, ratio: Float?, isTilting: Boolean, onChange: (CropStage) -> Unit, modifier: Modifier
) {
    val label = stringResource(R.string.crop_stage)
    BoxWithConstraints(modifier.clipToBounds()) {
        val room = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val edge = with(LocalDensity.current) { 22.dp.toPx() }
        val box = stage.box
        // A frame at the end of a tilted picture can stand out beyond where the picture was.
        val wide = maxOf(stage.width, 2 * abs(box.left), 2 * abs(box.right))
        val high = maxOf(stage.height, 2 * abs(box.top), 2 * abs(box.bottom))
        val fitting = minOf((room.width - 2 * edge) / wide, (room.height - 2 * edge) / high).coerceAtLeast(1e-4f)
        // Under a finger the picture keeps its size, or the frame would run away from it.
        var heldSize by remember { mutableStateOf<Float?>(null) }
        val scale by animateFloatAsState(heldSize ?: fitting, spring(stiffness = 500f), label = "size")
        val now by rememberUpdatedState(stage)
        val nowRatio by rememberUpdatedState(ratio)
        val nowScale by rememberUpdatedState(scale)
        val change by rememberUpdatedState(onChange)
        Canvas(
            Modifier.fillMaxSize().semantics { contentDescription = label }.testTag("crop_stage").pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val start = now
                    val size = nowScale
                    val frame = start.box.on(Offset(this.size.width / 2f, this.size.height / 2f), size)
                    val handle = handleAt(frame, down.position, 30.dp.toPx()) ?: return@awaitEachGesture
                    down.consume()
                    heldSize = size
                    drag(down.id) {
                        it.consume()
                        val by = (it.position - down.position) / size
                        change(start.dragged(handle, by.x, by.y, nowRatio, 56.dp.toPx() / size))
                    }
                    heldSize = null
                }
            }
        ) {
            val frame = box.on(center, scale)
            image?.let {
                val uv = FramingMath.frame(stage.sourceWidth, stage.sourceHeight, stage.framing).uv
                // What is cut off stays in sight, but dark.
                drawFramed(it, uv, frame, light = 0.3f)
                clipRect(frame.left, frame.top, frame.right, frame.bottom) { drawFramed(it, uv, frame) }
            }
            drawFrame(frame, if (isTilting) 8 else if (heldSize != null) 2 else 0)
        }
    }
}

private fun CropBox.on(middle: Offset, scale: Float) =
    Rect(middle.x + left * scale, middle.y + top * scale, middle.x + right * scale, middle.y + bottom * scale)

/** Corners first, then edges, then the inside. In a small frame the inside keeps a third of each side. */
internal fun handleAt(frame: Rect, finger: Offset, reach: Float): CropHandle? {
    fun side(at: Float, from: Float, to: Float): Int? {
        val inner = minOf(reach, (to - from) / 3)
        return when {
            at < from - reach || at > to + reach -> null
            at <= from + inner -> -1
            at >= to - inner -> 1
            else -> 0
        }
    }
    val x = side(finger.x, frame.left, frame.right) ?: return null
    val y = side(finger.y, frame.top, frame.bottom) ?: return null
    return CropHandle.entries.first { it.x == x && it.y == y }
}

/** Draws [image] so that the part seen through [uv] fills [frame] exactly, and the rest lies around it. */
private fun DrawScope.drawFramed(image: ImageBitmap, uv: UvMap, frame: Rect, light: Float = 1f) {
    val back = uv.inverse()
    val matrix = Matrix()
    matrix[0, 0] = back.a * frame.width / image.width
    matrix[1, 0] = back.b * frame.width / image.height
    matrix[0, 1] = back.c * frame.height / image.width
    matrix[1, 1] = back.d * frame.height / image.height
    matrix[3, 0] = frame.left + back.tx * frame.width
    matrix[3, 1] = frame.top + back.ty * frame.height
    withTransform({ transform(matrix) }) {
        if (light < 1f) drawRect(Color.Black, size = Size(image.width.toFloat(), image.height.toFloat()))
        drawImage(image, dstSize = IntSize(image.width, image.height), alpha = light, filterQuality = FilterQuality.Medium)
    }
}

/** [lines] thin lines each way: thirds while dragging, a finer grid to see what is level. */
private fun DrawScope.drawFrame(frame: Rect, lines: Int) {
    val thin = Color.White.copy(alpha = if (lines > 2) 0.4f else 0.6f)
    for (i in 1..lines) {
        val x = frame.left + frame.width * i / (lines + 1)
        val y = frame.top + frame.height * i / (lines + 1)
        drawLine(thin, Offset(x, frame.top), Offset(x, frame.bottom), 1.dp.toPx())
        drawLine(thin, Offset(frame.left, y), Offset(frame.right, y), 1.dp.toPx())
    }
    drawRect(Color.White, frame.topLeft, frame.size, style = Stroke(1.5.dp.toPx()))
    val bold = 4.dp.toPx()
    val arm = minOf(22.dp.toPx(), frame.width / 4, frame.height / 4)
    for (x in listOf(-1, 1)) for (y in listOf(-1, 1)) {
        val corner = Offset(if (x < 0) frame.left - bold / 2 else frame.right + bold / 2, if (y < 0) frame.top - bold / 2 else frame.bottom + bold / 2)
        drawLine(Color.White, corner, corner - Offset(x * arm, 0f), bold, StrokeCap.Round)
        drawLine(Color.White, corner, corner - Offset(0f, y * arm), bold, StrokeCap.Round)
    }
    val middle = frame.center
    for (side in listOf(frame.left - bold / 2, frame.right + bold / 2)) {
        drawLine(Color.White, Offset(side, middle.y - arm / 2), Offset(side, middle.y + arm / 2), bold, StrokeCap.Round)
    }
    for (side in listOf(frame.top - bold / 2, frame.bottom + bold / 2)) {
        drawLine(Color.White, Offset(middle.x - arm / 2, side), Offset(middle.x + arm / 2, side), bold, StrokeCap.Round)
    }
}

/** What the crop would be in this shape, drawn with the user's own picture. */
@Composable
private fun ShapeTile(shape: CropShape, selected: Boolean, image: ImageBitmap?, stage: CropStage, onClick: () -> Unit) {
    val name = shape.numbers ?: stringResource(if (shape == CropShape.FREE) R.string.crop_free else R.string.crop_original)
    val ratio = shape.ratioFor(stage)
    Column(
        Modifier.widthIn(min = 64.dp).clip(RoundedCornerShape(16.dp)).background(if (selected) Color.White else Color.Transparent)
            .selectable(selected, role = Role.RadioButton, onClick = onClick).padding(horizontal = 6.dp, vertical = 7.dp)
            .testTag("crop_shape_${shape.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
            if (ratio == null) {
                Box(Modifier.fillMaxSize().background(if (selected) Ink.copy(alpha = 0.1f) else Glass, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.CropFree, null, tint = if (selected) Ink else Color.White, modifier = Modifier.size(26.dp))
                }
            } else {
                val limited = ratio.coerceIn(0.4f, 2.5f)
                val result = remember(stage, ratio) { stage.shaped(ratio) }
                Canvas(Modifier.aspectRatio(limited, matchHeightConstraintsFirst = limited < 1f).clip(RoundedCornerShape(7.dp)).background(VideoBlue)) {
                    image?.let { drawFramed(it, FramingMath.frame(result.sourceWidth, result.sourceHeight, result.framing).uv, Rect(Offset.Zero, size)) }
                }
            }
        }
        Text(name, style = MaterialTheme.typography.labelMedium, color = if (selected) Ink else TextPrimary, maxLines = 1)
    }
}

/** A ruler from -45 to 45 degrees. It turns the same way in every language, because pictures do not mirror. */
@Composable
private fun TiltDial(degrees: Float, onTouch: (Boolean) -> Unit, onChange: (Float) -> Unit) {
    val label = stringResource(R.string.crop_straighten)
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
        ) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = TextSecondary)
            Text(stringResource(R.string.degrees, degrees.roundToInt()), style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            StudioSlider(
                degrees, -45f..45f, VideoBlue, label,
                {
                    onTouch(true)
                    onChange(it)
                },
                { onTouch(false) }, Modifier.padding(horizontal = 24.dp).testTag("crop_tilt")
            )
        }
    }
}

@Composable
private fun RoundAction(icon: ImageVector, label: String, enabled: Boolean, modifier: Modifier, turned: Float = 0f, onClick: () -> Unit) {
    val ink = Color.White.copy(alpha = if (enabled) 1f else 0.35f)
    Column(modifier.press(enabled, onClick), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(48.dp).background(Glass, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = ink, modifier = Modifier.size(24.dp).rotate(turned))
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = ink, textAlign = TextAlign.Center, maxLines = 2)
    }
}
