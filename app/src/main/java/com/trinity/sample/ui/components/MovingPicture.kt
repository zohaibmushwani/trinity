package com.trinity.sample.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.trinity.sample.engine.LookTiles
import com.trinity.sample.engine.TileMaker
import kotlin.math.roundToInt

/** Takes the place of the OpenGL one where there is no OpenGL. */
internal val LocalTileMaker = staticCompositionLocalOf<TileMaker?> { null }

/** One for all choices of a panel. It is given back when the panel closes. */
@Composable
internal fun rememberTileMaker(): TileMaker {
    LocalTileMaker.current?.let { return it }
    val maker = remember { LookTiles() }
    DisposableEffect(maker) { onDispose { maker.close() } }
    return maker
}

/**
 * The pictures that [make] gives, one after the other. [progress] runs from 0 to 1 again and again.
 * Until they are there, and if they never come, it shows [instead].
 */
@Composable
internal fun MovingPicture(instead: Bitmap?, key: Any, modifier: Modifier, progress: () -> Float, make: suspend () -> List<Bitmap>?) {
    // The pictures before stay until the new ones are ready.
    val frames by produceState<List<ImageBitmap>?>(null, key) { value = make()?.map { it.asImageBitmap() } }
    val still = remember(instead) { instead?.asImageBitmap() }
    Canvas(modifier) {
        val all = frames
        if (all.isNullOrEmpty()) still?.let { drawFilling(it) }
        // Read while drawing, so that a moving choice is only drawn again, not built again.
        else drawFilling(all[(progress() * all.size).toInt().coerceIn(all.indices)])
    }
}

/** The middle of [picture], filling the space. */
internal fun DrawScope.drawFilling(picture: ImageBitmap) {
    val scale = maxOf(size.width / picture.width, size.height / picture.height)
    val w = picture.width * scale
    val h = picture.height * scale
    clipRect {
        drawImage(
            picture, dstOffset = IntOffset(((size.width - w) / 2).roundToInt(), ((size.height - h) / 2).roundToInt()),
            dstSize = IntSize(w.roundToInt(), h.roundToInt())
        )
    }
}
