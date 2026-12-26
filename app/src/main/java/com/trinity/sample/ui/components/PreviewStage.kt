package com.trinity.sample.ui.components

import android.graphics.SurfaceTexture
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.engine.Layer
import com.trinity.sample.engine.OverlayPainter
import com.trinity.sample.engine.Picture
import com.trinity.sample.engine.ProjectPlayer
import com.trinity.sample.engine.Scene
import com.trinity.sample.engine.SceneItem
import com.trinity.sample.ui.theme.VideoBlue
import kotlin.math.roundToInt

/** The picture that [player] draws. */
@Composable
fun PlayerSurface(player: ProjectPlayer, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            TextureView(context).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    private var surface: Surface? = null

                    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
                        surface = Surface(texture)
                        player.setSurface(surface, width, height)
                    }

                    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) {
                        player.setSurface(surface, width, height)
                    }

                    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
                        player.setSurface(null, 0, 0)
                        surface?.release()
                        surface = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit
                }
            }
        }
    )
}

private class Touchable(val ref: ItemRef, val startMs: Long, val endMs: Long, val name: String, val scene: SceneItem)

private fun touchables(project: EditorSnapshot): List<Touchable> =
    project.pipOverlays.map {
        val aspect = if (it.width > 0 && it.height > 0) it.width.toFloat() / it.height else 1f
        val layer = Layer(
            isMain = false, width = aspect, height = 1f, x = it.positionX, y = it.positionY, scale = it.scale
        )
        Touchable(ItemRef(ItemKind.VIDEO_OVERLAY, it.id), it.startMs, it.endMs, it.displayName, SceneItem(Picture.Image(it.path), layer))
    } + project.stickers.map {
        Touchable(ItemRef(ItemKind.STICKER, it.id), it.startMs, it.endMs, it.label, Scene.sticker(it))
    } + project.textOverlays.map {
        Touchable(ItemRef(ItemKind.TEXT, it.id), it.startMs, it.endMs, it.text, Scene.text(it))
    }

/** Lets the user tap and drag titles, stickers and overlays right on the picture. */
@Composable
fun PictureTouchLayer(
    project: EditorSnapshot,
    selection: ItemRef?,
    positionMs: () -> Long,
    onSelect: (ItemRef?) -> Unit,
    onMove: (ItemRef, Float, Float) -> Unit,
    onMoveEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val items = remember(project) { touchables(project) }
    val visible by remember(items) {
        derivedStateOf { positionMs().let { at -> items.filter { at >= it.startMs && at < it.endMs } } }
    }
    BoxWithConstraints(modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onSelect(null) } }) {
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        if (width == 0 || height == 0) return@BoxWithConstraints
        val density = LocalDensity.current
        val move by rememberUpdatedState(onMove)
        visible.forEach { item ->
            val picture = item.scene.picture
            val layer = item.scene.layer
            val (w, h) = remember(picture, layer, width, height) {
                if (picture is Picture.Text) OverlayPainter.measure(picture, width, height)
                else (width * layer.scale).let { it.roundToInt() to (it * layer.height / layer.width).roundToInt() }
            }
            // Never smaller than a finger.
            val touch = with(density) { 48.dp.roundToPx() }
            val boxW = maxOf(w, touch)
            val boxH = maxOf(h, touch)
            Box(
                Modifier
                    // Places in the picture never mirror, whatever the language.
                    .align(AbsoluteAlignment.TopLeft)
                    .absoluteOffset { IntOffset((layer.x * width - boxW / 2f).roundToInt(), (layer.y * height - boxH / 2f).roundToInt()) }
                    .size(with(density) { boxW.toDp() }, with(density) { boxH.toDp() })
                    .rotate(layer.rotation)
                    .pointerInput(item.ref) { detectTapGestures { onSelect(item.ref) } }
                    .pointerInput(item.ref, width, height) {
                        detectDragGestures(
                            onDragStart = { onSelect(item.ref) }, onDragEnd = onMoveEnd, onDragCancel = onMoveEnd
                        ) { change, amount ->
                            change.consume()
                            move(item.ref, amount.x / width, amount.y / height)
                        }
                    }
                    .semantics { contentDescription = item.name }
                    .testTag("picture_${item.ref.id}"),
                contentAlignment = Alignment.Center
            ) {
                if (selection == item.ref) {
                    Box(
                        Modifier
                            .size(with(density) { w.toDp() } + 6.dp, with(density) { h.toDp() } + 6.dp)
                            .border(2.dp, VideoBlue, RoundedCornerShape(6.dp))
                    )
                }
            }
        }
    }
}
