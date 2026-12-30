package com.trinity.sample.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.repository.FilmstripCache
import com.trinity.sample.domain.engine.ClipTimeMap
import com.trinity.sample.engine.SavePart
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.Ink
import kotlin.math.abs
import kotlin.math.roundToInt

/** Which part of a [MovieStrip] the finger has. */
enum class StripGrip { START, END, LINE }

/** What a finger at [x] takes hold of. All values are pixels from the start; [reach] is how far a finger may miss. */
internal fun gripAt(x: Float, start: Float?, end: Float?, reach: Float): StripGrip {
    if (start == null || end == null) return StripGrip.LINE
    val toStart = abs(x - start)
    val toEnd = abs(x - end)
    return when {
        minOf(toStart, toEnd) > reach -> StripGrip.LINE
        // When both handles lie together, the side of the finger decides, so neither gets stuck.
        toStart == toEnd -> if (x < start) StripGrip.START else StripGrip.END
        toStart < toEnd -> StripGrip.START
        else -> StripGrip.END
    }
}

/** [part] after its [grip] was moved to [ms]. The other end stays, and the part never gets too short. */
internal fun SavePart.moved(grip: StripGrip, ms: Long, totalMs: Long): SavePart = when (grip) {
    StripGrip.START -> copy(startMs = ms.coerceIn(0L, (endMs - SavePart.SHORTEST_MS).coerceAtLeast(0L)))
    StripGrip.END -> copy(endMs = ms.coerceIn(minOf(startMs + SavePart.SHORTEST_MS, totalMs), totalMs))
    StripGrip.LINE -> this
}

/**
 * The whole video as one strip of its own pictures, with a line at [positionMs]. With a [part] it also has
 * two handles, and what is left out is dark. A diamond stands at each of the [marks], and a finger near one goes right to it.
 */
@Composable
fun MovieStrip(
    project: EditorSnapshot, positionMs: () -> Long, onSeek: (Long) -> Unit, label: String, modifier: Modifier = Modifier,
    part: SavePart? = null, onPart: (StripGrip, SavePart) -> Unit = { _, _ -> }, picture: Bitmap? = null, marks: List<Long> = emptyList()
) {
    val total = project.totalDurationMs.coerceAtLeast(1L)
    val strips = remember(project.clips) { mutableStateMapOf<String, FilmstripCache.Strip>() }
    val stills = remember(project.clips) { mutableStateMapOf<String, Bitmap>() }
    LaunchedEffect(project.clips) {
        project.clips.forEach { clip ->
            if (clip.isFreezeFrame) FilmstripCache.getRepresentativeThumbnail(clip.freezeImagePath, isImage = true)?.let { stills[clip.id] = it }
            else FilmstripCache.load(clip.path, clip.durationMs) { strips[clip.id] = it }
        }
    }
    val places = remember(project.clips) {
        var at = 0L
        project.clips.map { clip -> Triple(clip, at, ClipTimeMap.of(clip)).also { at += clip.effectiveDurationMs } }
    }
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptics = LocalHapticFeedback.current
    val seek by rememberUpdatedState(onSeek)
    val change by rememberUpdatedState(onPart)
    val shown by rememberUpdatedState(part)
    val stops by rememberUpdatedState(marks)
    Canvas(
        modifier.fillMaxWidth().height(72.dp).semantics {
            contentDescription = label
            progressBarRangeInfo = ProgressBarRangeInfo(positionMs().toFloat(), 0f..total.toFloat())
            setProgress { seek(it.toLong().coerceIn(0L, total)); true }
        }.pointerInput(total, isRtl) {
            val edge = HandleWidth.toPx()
            fun msAt(x: Float): Long {
                val along = ((if (isRtl) size.width - x else x) - edge) / (size.width - edge * 2)
                val ms = (along * total).roundToInt().toLong().coerceIn(0L, total)
                val reach = 8.dp.toPx() / (size.width - edge * 2) * total
                return stops.minByOrNull { abs(it - ms) }?.takeIf { abs(it - ms) <= reach } ?: ms
            }
            fun xAt(ms: Long) = edge + (size.width - edge * 2) * ms / total
            awaitEachGesture {
                val down = awaitFirstDown()
                val x = if (isRtl) size.width - down.position.x else down.position.x
                val now = shown
                // The handles lie outside the part, so their middle is half a handle further.
                val grip = gripAt(x, now?.let { xAt(it.startMs) - edge / 2 }, now?.let { xAt(it.endMs) + edge / 2 }, 26.dp.toPx())
                val from = when (grip) {
                    StripGrip.START -> now?.startMs
                    StripGrip.END -> now?.endMs
                    StripGrip.LINE -> null
                }
                if (from != null) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) else seek(msAt(down.position.x))
                val downMs = msAt(down.position.x)
                horizontalDrag(down.id) { finger ->
                    finger.consume()
                    val ms = msAt(finger.position.x)
                    if (from == null) seek(ms) else shown?.moved(grip, from + ms - downMs, total)?.let {
                        change(grip, it)
                        seek(if (grip == StripGrip.START) it.startMs else it.endMs)
                    }
                }
            }
        }
    ) {
        val edge = HandleWidth.toPx()
        val lift = 5.dp.toPx()
        val wide = size.width - edge * 2
        fun x(ms: Long) = (edge + wide * ms / total).let { if (isRtl) size.width - it else it }
        val film = Rect(edge, lift, size.width - edge, size.height - lift)
        val round = CornerRadius(12.dp.toPx())
        clipPath(Path().apply { addRoundRect(RoundRect(film, round)) }) {
            drawRect(Fill.Violet, film.topLeft, film.size)
            val first = project.clips.firstOrNull()
            val ratio = first?.let { it.displayWidth.toFloat() / it.displayHeight.coerceAtLeast(1) } ?: 1f
            val tiles = (wide / (film.height * ratio.coerceIn(0.5f, 1.8f))).roundToInt().coerceAtLeast(1)
            val tile = wide / tiles
            for (i in 0 until tiles) {
                val ms = (total * (i + 0.5f) / tiles).toLong()
                val (clip, start, times) = places.lastOrNull { it.second <= ms } ?: break
                val shot = stills[clip.id] ?: strips[clip.id]?.at(clip.safeTrimStartMs + times.toSourceMs((ms - start).toDouble()).toLong()) ?: picture ?: continue
                val left = if (isRtl) film.right - (i + 1) * tile else film.left + i * tile
                clipRect(left, film.top, left + tile, film.bottom) { cover(shot, left, film.top, tile, film.height) }
            }
        }
        if (part != null) {
            val a = minOf(x(part.startMs), x(part.endMs))
            val b = maxOf(x(part.startMs), x(part.endMs))
            val shade = Color.Black.copy(alpha = 0.62f)
            drawRect(shade, film.topLeft, Size(a - film.left, film.height))
            drawRect(shade, Offset(b, film.top), Size(film.right - b, film.height))
            val frame = 3.dp.toPx()
            drawRect(Color.White, Offset(a, film.top), Size(b - a, frame))
            drawRect(Color.White, Offset(a, film.bottom - frame), Size(b - a, frame))
            for ((left, isFirst) in listOf(a - edge to true, b to false)) {
                val outer = CornerRadius(8.dp.toPx())
                val none = CornerRadius.Zero
                drawPath(Path().apply {
                    addRoundRect(
                        RoundRect(
                            Rect(left, film.top, left + edge, film.bottom), if (isFirst) outer else none, if (isFirst) none else outer,
                            if (isFirst) none else outer, if (isFirst) outer else none
                        )
                    )
                }, Color.White)
                val grip = Offset(left + edge / 2, film.center.y)
                drawLine(Ink.copy(alpha = 0.5f), grip - Offset(0f, 9.dp.toPx()), grip + Offset(0f, 9.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
            }
        }
        val line = x(positionMs().coerceIn(0L, total))
        drawLine(Color.Black.copy(alpha = 0.45f), Offset(line, 0f), Offset(line, size.height), 6.dp.toPx(), StrokeCap.Round)
        drawLine(Color.White, Offset(line, 0f), Offset(line, size.height), 3.dp.toPx(), StrokeCap.Round)
        for (mark in marks) {
            val middle = Offset(x(mark.coerceIn(0L, total)), size.height / 2)
            // The one under the line is the one that the panel changes.
            val isHere = abs(middle.x - line) < 4.dp.toPx()
            drawPath(diamond(middle, 11.dp.toPx()), Ink)
            drawPath(diamond(middle, 8.dp.toPx()), if (isHere) Color.White else MarkColour)
        }
    }
}

private fun diamond(middle: Offset, reach: Float) = Path().apply {
    moveTo(middle.x, middle.y - reach)
    lineTo(middle.x + reach, middle.y)
    lineTo(middle.x, middle.y + reach)
    lineTo(middle.x - reach, middle.y)
    close()
}

private val MarkColour = Color(0xFFB98CFF)
private val HandleWidth = 18.dp

private fun DrawScope.cover(picture: Bitmap, left: Float, top: Float, width: Float, height: Float) {
    val scale = maxOf(width / picture.width, height / picture.height)
    val w = picture.width * scale
    val h = picture.height * scale
    drawImage(
        picture.asImageBitmap(), dstOffset = IntOffset((left + (width - w) / 2).roundToInt(), (top + (height - h) / 2).roundToInt()),
        dstSize = IntSize(w.roundToInt() + 1, h.roundToInt() + 1)
    )
}
