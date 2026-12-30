package com.trinity.sample.engine

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLUtils
import android.os.Handler
import android.os.HandlerThread

/**
 * Draws one moment of a [Scene] into the current OpenGL surface. The preview and the saved
 * video both use this class. Use it from the thread that owns the OpenGL context.
 */
internal class FrameRenderer(private val assets: AssetManager) : AutoCloseable {
    /** [width] and [height] are those of the picture, also when the graphics chip got a smaller one. */
    private class Texture(val id: Int, val width: Int, val height: Int)

    private val handle = NativeEngine.compositorCreate()
    private val callbacks = HandlerThread("TrinityFrames").apply { start() }
    private val callbackHandler = Handler(callbacks.looper)
    private val videos = HashMap<String, VideoSource>()
    private val broken = HashSet<String>()
    /** Pictures, titles and colour tables by what they were made from. */
    private val textures = ByteBudget<Any, Texture>(TEXTURE_BYTES) { GLES20.glDeleteTextures(1, intArrayOf(it.id), 0) }
    /** What could not be read or did not fit in memory, and what to call it. */
    private val unread = LinkedHashMap<Any, String>()
    private val largestSide: Int
    private var numbers = FloatArray(Layer.STRIDE * 8)

    init {
        NativeEngine.compositorInit(handle, true)?.let {
            close()
            error(it)
        }
        largestSide = IntArray(1).also { GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, it, 0) }[0].takeIf { it > 0 } ?: SMALLEST_LIMIT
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
                texture(asset, asset, used) { CubeLut.load(assets, asset) }?.id
            } ?: 0
            val background = item.layer.look.backgroundImage?.let { path ->
                val key = Picture.Image(path)
                used += key
                texture(key, path, used) { loadImage(path) }?.let { Layer.Background(it.id, it.width, it.height) }
            }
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
                    item.layer.pack(numbers, count++, source.textureId, source.matrix, lut, w, h, background, source.transfer)
                }
                else -> {
                    val key: Any = if (picture is Picture.Text) Triple(picture, width, height) else picture
                    used += key
                    val name = if (picture is Picture.Text) picture.text else (picture as Picture.Image).path
                    val texture = texture(key, name, used) {
                        if (picture is Picture.Text) OverlayPainter.paint(picture, width, height)
                        else loadImage((picture as Picture.Image).path)
                    } ?: continue
                    val framed = FramingMath.frame(texture.width.toFloat(), texture.height.toFloat(), item.framing)
                    // A title is as large as it was painted; its layer says how much a movement changes that.
                    val layer = if (picture is Picture.Text) item.layer.copy(scale = item.layer.scale * texture.width / width) else item.layer.copy(uv = framed.uv)
                    layer.pack(numbers, count++, texture.id, null, lut, framed.width, framed.height, background)
                }
            }
        }
        NativeEngine.compositorDraw(handle, numbers, count, width, height)
        textures.trim(inUse = used)
        // After drawing, so that getting ready never delays the picture on screen.
        soon.forEach { next -> video(next)?.let { source -> runCatching { source.show(next.timeUs, PREPARE_MS) } } }
        return complete
    }

    /** Videos that could not be opened are left out of the picture. Returns true if there were any; the next draw tries them again. */
    fun retryBroken(): Boolean = broken.isNotEmpty().also { broken.clear() }

    /** The same for pictures, titles and colour tables. Returns the path or the words of one that is missing, or null. */
    fun retryUnread(): String? = unread.values.firstOrNull().also { unread.clear() }

    /** True when something is left out of the picture. */
    val isBroken: Boolean get() = broken.isNotEmpty() || unread.isNotEmpty()

    fun retryAll() {
        retryBroken()
        retryUnread()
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

    private fun texture(key: Any, name: String, used: Set<Any>, load: () -> Bitmap?): Texture? {
        textures[key]?.let { return it }
        if (key in unread) return null
        val bitmap = runCatching { load() }.getOrNull()
        val texture = bitmap?.let { full ->
            val fitting = runCatching { fitting(full) }.getOrNull()
            val id = fitting?.let {
                upload(it) ?: run {
                    textures.trim(inUse = used, most = 0)
                    upload(it)
                }
            }
            val bytes = fitting?.byteCount?.toLong() ?: 0L
            if (fitting !== full) fitting?.recycle()
            id?.let { Texture(it, full.width, full.height) }?.also { textures.put(key, it, bytes) }.also { full.recycle() }
        }
        if (texture == null) unread[key] = name
        return texture
    }

    /** A long title on a large canvas can be more than the graphics chip takes. */
    private fun fitting(bitmap: Bitmap): Bitmap {
        val share = MediaImages.share(bitmap.width, bitmap.height, largestSide, Long.MAX_VALUE)
        if (share == 1f) return bitmap
        return Bitmap.createScaledBitmap(bitmap, (bitmap.width * share).toInt().coerceAtLeast(1), (bitmap.height * share).toInt().coerceAtLeast(1), true)
    }

    /** Null if the graphics chip has no room for it. */
    private fun upload(bitmap: Bitmap): Int? {
        // Errors of earlier calls would look like one of this.
        var left = MOST_ERRORS
        while (GLES20.glGetError() != GLES20.GL_NO_ERROR && left > 0) left--
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        val isSent = runCatching { GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0) }.isSuccess
        if (isSent && GLES20.glGetError() == GLES20.GL_NO_ERROR) return ids[0]
        GLES20.glDeleteTextures(1, ids, 0)
        return null
    }

    private fun loadImage(path: String): Bitmap? = MediaImages.load(path, minOf(largestSide, LONGEST_IMAGE), IMAGE_PIXELS)

    override fun close() {
        videos.values.forEach { runCatching { it.close() } }
        videos.clear()
        textures.clear()
        NativeEngine.compositorDestroy(handle)
        callbacks.quitSafely()
    }

    private companion object {
        const val AHEAD_MS = 1_000L
        const val PREPARE_MS = 5L
        /** About seven photos. What is on screen can be more. */
        const val TEXTURE_BYTES = 96L * 1024 * 1024
        /** By area, so that a long screenshot or a wide panorama stays sharp too. */
        const val IMAGE_PIXELS = 2048L * 2048
        const val LONGEST_IMAGE = 8192
        /** Every phone takes pictures of this size. */
        const val SMALLEST_LIMIT = 2048
        const val MOST_ERRORS = 8
    }
}
