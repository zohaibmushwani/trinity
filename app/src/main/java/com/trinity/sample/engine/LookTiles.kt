package com.trinity.sample.engine

import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLUtils
import com.trinity.sample.data.model.GlEffectType
import com.trinity.sample.data.model.TransitionPreset
import java.nio.ByteBuffer
import java.util.concurrent.Executors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/** Makes the small moving pictures for choosing an effect or a transition. */
internal interface TileMaker {
    /** [EFFECT_FRAMES] moments, or one for an effect that stands still. Null if it cannot be drawn. */
    suspend fun effect(type: GlEffectType, picture: Bitmap): List<Bitmap>?

    /** From all of [from] to all of [to], in [TRANSITION_FRAMES] steps. */
    suspend fun transition(kind: TransitionPreset, from: Bitmap, to: Bitmap): List<Bitmap>?

    companion object {
        const val EFFECT_FRAMES = 16
        const val EFFECT_MS = 1_600
        const val TRANSITION_FRAMES = 14
    }
}

/**
 * Draws them with the same C++ compositor as the video, on its own thread and out of sight, so a
 * choice always looks like what it does. The last few are kept.
 */
internal class LookTiles : TileMaker, AutoCloseable {
    private val thread = Executors.newSingleThreadExecutor { Thread(it, "TrinityTiles") }.asCoroutineDispatcher()
    private var studio: Studio? = null
    private var isBroken = false
    private val made = object : LinkedHashMap<Any, List<Bitmap>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<Any, List<Bitmap>>) = size > KEPT
    }

    override suspend fun effect(type: GlEffectType, picture: Bitmap): List<Bitmap>? = make(type to picture) { studio ->
        val count = if (type.standsStill) 1 else TileMaker.EFFECT_FRAMES
        val texture = studio.texture(picture)
        List(count) { i ->
            coroutineContext.ensureActive()
            val seconds = i * TileMaker.EFFECT_MS / 1000f / TileMaker.EFFECT_FRAMES
            studio.draw(listOf(texture to Layer(isMain = true, look = Layer.Look(effect = type.ordinal, effectSeconds = seconds))))
        }
    }

    override suspend fun transition(kind: TransitionPreset, from: Bitmap, to: Bitmap): List<Bitmap>? = make(Triple(kind, from, to)) { studio ->
        val first = studio.texture(from)
        val second = studio.texture(to)
        List(TileMaker.TRANSITION_FRAMES) { i ->
            coroutineContext.ensureActive()
            val progress = i / (TileMaker.TRANSITION_FRAMES - 1f)
            studio.draw(listOf(first to Layer(isMain = true), second to Layer(isMain = true, transition = kind.ordinal, progress = progress)))
        }
    }

    private suspend fun make(key: Any, draw: suspend (Studio) -> List<Bitmap>): List<Bitmap>? = withContext(thread) {
        made[key]?.let { return@withContext it }
        if (isBroken) return@withContext null
        try {
            val ready = studio ?: Studio().also { studio = it }
            draw(ready).also { made[key] = it }
        } catch (stopped: CancellationException) {
            throw stopped
        } catch (_: Throwable) {
            // Without the engine or a second OpenGL context the choices show the plain picture.
            isBroken = true
            null
        }
    }

    override fun close() {
        thread.executor.execute {
            studio?.close()
            studio = null
            made.clear()
        }
        thread.close()
    }

    /** An OpenGL context with a small canvas. */
    private class Studio : AutoCloseable {
        private val egl = EglCore()
        private val compositor = NativeEngine.compositorCreate()
        private val numbers = FloatArray(Layer.STRIDE * 2)
        private val pixels = ByteBuffer.allocateDirect(WIDTH * HEIGHT * 4)
        private val upright = ByteBuffer.allocate(WIDTH * HEIGHT * 4)
        private val canvas = IntArray(1)
        private val framebuffer = IntArray(1)
        private val textures = LinkedHashMap<Bitmap, Int>()

        init {
            NativeEngine.compositorInit(compositor, false)?.let { error(it) }
            GLES20.glGenTextures(1, canvas, 0)
            bind(canvas[0])
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, WIDTH, HEIGHT, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
            GLES20.glGenFramebuffers(1, framebuffer, 0)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer[0])
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, canvas[0], 0)
            check(GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE)
        }

        fun texture(picture: Bitmap): Pair<Int, Bitmap> {
            // Two at a time are enough. A new one comes whenever the playhead moves.
            while (textures.size > 2 && picture !in textures) textures.remove(textures.keys.first())?.let { GLES20.glDeleteTextures(1, intArrayOf(it), 0) }
            return textures.getOrPut(picture) {
                val id = IntArray(1)
                GLES20.glGenTextures(1, id, 0)
                bind(id[0])
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, picture, 0)
                id[0]
            } to picture
        }

        private fun bind(texture: Int) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        }

        fun draw(layers: List<Pair<Pair<Int, Bitmap>, Layer>>): Bitmap {
            layers.forEachIndexed { i, (picture, layer) ->
                val (texture, bitmap) = picture
                layer.pack(numbers, i, texture, null, 0, bitmap.width.toFloat(), bitmap.height.toFloat())
            }
            NativeEngine.compositorDraw(compositor, numbers, layers.size, WIDTH, HEIGHT)
            pixels.rewind()
            GLES20.glReadPixels(0, 0, WIDTH, HEIGHT, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels)
            // OpenGL starts with the lowest row.
            for (row in 0 until HEIGHT) {
                pixels.position(row * WIDTH * 4)
                pixels.get(upright.array(), (HEIGHT - 1 - row) * WIDTH * 4, WIDTH * 4)
            }
            upright.rewind()
            return Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888).apply { copyPixelsFromBuffer(upright) }
        }

        override fun close() {
            NativeEngine.compositorDestroy(compositor)
            egl.close()
        }
    }

    private companion object {
        /** The shape of a choice, see PictureChoice. */
        const val WIDTH = 144
        const val HEIGHT = 184
        const val KEPT = 14
    }
}

/** Looks the same at every moment, so one picture is enough. */
private val GlEffectType.standsStill: Boolean
    get() = when (this) {
        GlEffectType.NONE, GlEffectType.MONO_SPLIT, GlEffectType.BLUR_SPLIT, GlEffectType.PIXELS, GlEffectType.FISH_EYE, GlEffectType.COMIC -> true
        else -> !hasStrength && this != GlEffectType.KALEIDOSCOPE
    }
