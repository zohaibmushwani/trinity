package com.trinity.sample.engine

import android.content.Context
import android.graphics.Bitmap
import android.opengl.GLES20
import com.trinity.sample.data.model.Cover
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.data.model.TextOverlayItem
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Makes single pictures of a project, drawn like the preview and the saved video. */
object StillRenderer {
    private const val WAIT_MS = 3_000L
    private const val TRIES = 4
    /** Height of the letters on a cover, compared with a new title. */
    const val COVER_TEXT_SCALE = 1.6f

    /** The project at the moment of its cover, with the words of the cover on top. */
    suspend fun cover(context: Context, project: EditorSnapshot, filters: List<FilterPreset>, cover: Cover, shortSide: Int): Bitmap? {
        val plan = ExportPlan.of(project, shortSide, 30)
        return render(context, withWords(project, cover), filters, cover.atMs, plan.width, plan.height)
    }

    /** [project] with the cover's words as one more title. */
    fun withWords(project: EditorSnapshot, cover: Cover): EditorSnapshot =
        if (cover.text.isBlank()) project else project.copy(textOverlays = project.textOverlays + words(cover))

    /** In the middle, because profile pages show only the middle of a tall cover. */
    fun words(cover: Cover) = TextOverlayItem(
        id = "cover", text = cover.text, look = cover.look, colorHex = cover.colorHex, positionX = 0.5f, positionY = 0.5f,
        scale = COVER_TEXT_SCALE, startMs = 0L, endMs = Long.MAX_VALUE
    )

    /** Null if a video could not be read. */
    suspend fun render(context: Context, project: EditorSnapshot, filters: List<FilterPreset>, atMs: Long, width: Int, height: Int): Bitmap? {
        if (project.clips.isEmpty()) return null
        val executor = Executors.newSingleThreadExecutor { Thread(it, "TrinityStill") }
        return try {
            withContext(executor.asCoroutineDispatcher()) {
                var egl: EglCore? = null
                var renderer: FrameRenderer? = null
                try {
                    egl = EglCore().apply { setPicture(width, height) }
                    renderer = FrameRenderer(context.assets)
                    val scene = Scene(project, filters)
                    repeat(TRIES) {
                        val isComplete = renderer.draw(scene, atMs.toDouble(), width, height, WAIT_MS, aheadMs = 0)
                        if (!renderer.retryBroken() && isComplete) return@withContext read(width, height)
                        delay(200)
                    }
                    null
                } catch (_: IllegalStateException) {
                    null
                } finally {
                    runCatching { renderer?.close() }
                    runCatching { egl?.close() }
                }
            }
        } finally {
            executor.shutdown()
        }
    }

    private fun read(width: Int, height: Int): Bitmap {
        val pixels = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder())
        GLES20.glPixelStorei(GLES20.GL_PACK_ALIGNMENT, 1)
        GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels)
        // OpenGL starts at the bottom.
        val row = width * 4
        val upright = ByteArray(row * height)
        for (y in 0 until height) {
            pixels.position((height - 1 - y) * row)
            pixels.get(upright, y * row, row)
        }
        for (i in 3 until upright.size step 4) upright[i] = -1
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply { copyPixelsFromBuffer(ByteBuffer.wrap(upright)) }
    }
}
