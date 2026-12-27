package com.trinity.sample.engine

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLUtils
import android.os.Handler
import android.os.HandlerThread

/**
 * Draws one moment of a [Scene] into the current OpenGL surface. The preview and the saved
 * video both use this class. Use it from the thread that owns the OpenGL context.
 */
internal class FrameRenderer(private val assets: AssetManager) : AutoCloseable {
    private class Texture(val id: Int, val width: Int, val height: Int)

    private val handle = NativeEngine.compositorCreate()
    private val callbacks = HandlerThread("TrinityFrames").apply { start() }
    private val callbackHandler = Handler(callbacks.looper)
    private val videos = HashMap<String, VideoSource>()
    private val broken = HashSet<String>()
    /** Pictures, titles and colour tables by what they were made from. */
    private val textures = HashMap<Any, Texture>()
    private var numbers = FloatArray(Layer.STRIDE * 8)

    init {
        NativeEngine.compositorInit(handle, true)?.let { error(it) }
    }

    /**
     * [waitMs] limits how long to wait for each video. Give a long time when saving, so that
     * no picture is missed, and a short one while playing. Returns false if a video did not
     * have the right picture yet, so the caller can try again.
     */
    fun draw(scene: Scene, timeMs: Double, width: Int, height: Int, waitMs: Long, aheadMs: Long = AHEAD_MS): Boolean {
        val items = scene.at(timeMs)
        val current = items.map { it.picture }.filterIsInstance<Picture.Video>()
        val soon = scene.upcoming(timeMs, aheadMs).filter { next -> current.none { it.decoder == next.decoder } }
        closeUnused(current + soon)

        var complete = true
        var count = 0
        val used = HashSet<Any>()
        if (numbers.size < items.size * Layer.STRIDE) numbers = FloatArray(items.size * Layer.STRIDE)
        for (item in items) {
            val lut = item.layer.look.lutAsset?.let { asset ->
                used += asset
                texture(asset) { loadLut(asset) }?.id
            } ?: 0
            when (val picture = item.picture) {
                is Picture.Video -> {
                    val source = video(picture)
                    val shown = source != null && runCatching { source.show(picture.timeUs, waitMs) }
                        .onFailure { forget(picture) }.getOrDefault(false)
                    if (source == null || !shown) {
                        complete = complete && picture.decoder in broken
                        continue
                    }
                    complete = complete && source.isCurrent
                    val w = item.layer.width.takeIf { it > 0 } ?: 1f
                    val h = item.layer.height.takeIf { it > 0 } ?: 1f
                    item.layer.pack(numbers, count++, source.textureId, source.matrix, lut, w, h)
                }
                else -> {
                    val key: Any = if (picture is Picture.Text) Triple(picture, width, height) else picture
                    used += key
                    val texture = texture(key) {
                        if (picture is Picture.Text) OverlayPainter.paint(picture, width, height)
                        else loadImage((picture as Picture.Image).path)
                    } ?: continue
                    val layer = if (picture is Picture.Text) item.layer.copy(scale = texture.width.toFloat() / width) else item.layer
                    layer.pack(numbers, count++, texture.id, null, lut, texture.width.toFloat(), texture.height.toFloat())
                }
            }
        }
        NativeEngine.compositorDraw(handle, numbers, count, width, height)
        if (textures.size > MAX_TEXTURES) dropTextures(except = used)
        // After drawing, so that getting ready never delays the picture on screen.
        soon.forEach { next -> video(next)?.let { source -> runCatching { source.show(next.timeUs, PREPARE_MS) } } }
        return complete
    }

    private fun video(picture: Picture.Video): VideoSource? {
        videos[picture.decoder]?.let { return it }
        if (picture.decoder in broken) return null
        return runCatching { VideoSource(picture.path, callbackHandler) }
            .onSuccess { videos[picture.decoder] = it }
            .onFailure { broken += picture.decoder }
            .getOrNull()
    }

    private fun forget(picture: Picture.Video) {
        videos.remove(picture.decoder)?.let { runCatching { it.close() } }
    }

    private fun closeUnused(wanted: List<Picture.Video>) {
        // Phones allow only a few video decoders at once.
        (videos.keys - wanted.map { it.decoder }.toSet()).forEach { key ->
            videos.remove(key)?.let { runCatching { it.close() } }
        }
    }

    private fun texture(key: Any, load: () -> Bitmap?): Texture? {
        textures[key]?.let { return it.takeIf { texture -> texture.id != 0 } }
        val bitmap = runCatching { load() }.getOrNull()
        if (bitmap == null) {
            textures[key] = Texture(0, 0, 0)
            return null
        }
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        return Texture(ids[0], bitmap.width, bitmap.height).also {
            textures[key] = it
            bitmap.recycle()
        }
    }

    private fun dropTextures(except: Set<Any>) {
        (textures.keys - except).forEach { key ->
            val id = textures.remove(key)?.id ?: 0
            if (id != 0) GLES20.glDeleteTextures(1, intArrayOf(id), 0)
        }
    }

    private fun loadLut(asset: String): Bitmap? = assets.open(asset).use {
        // Scaling would mix up the colours in the table.
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inScaled = false })
    }

    private fun loadImage(path: String): Bitmap? = MediaImages.load(path, MAX_IMAGE_SIDE)

    override fun close() {
        videos.values.forEach { runCatching { it.close() } }
        videos.clear()
        dropTextures(emptySet())
        NativeEngine.compositorDestroy(handle)
        callbacks.quitSafely()
    }

    private companion object {
        const val AHEAD_MS = 1_000L
        const val PREPARE_MS = 5L
        const val MAX_TEXTURES = 24
        const val MAX_IMAGE_SIDE = 2048
    }
}
