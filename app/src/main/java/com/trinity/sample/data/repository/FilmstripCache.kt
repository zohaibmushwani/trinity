package com.trinity.sample.data.repository

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.LruCache
import com.trinity.sample.engine.MediaImages
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Small pictures from videos, for the timeline and the project cards. */
object FilmstripCache {
    /** Pictures at even steps through a whole file. Trimming a clip never needs new ones. */
    class Strip(val stepMs: Long, val frames: Map<Int, Bitmap>) {
        fun at(sourceMs: Long): Bitmap? {
            val wanted = (sourceMs / stepMs).toInt()
            return frames[wanted] ?: frames.minByOrNull { kotlin.math.abs(it.key - wanted) }?.value
        }
    }

    private const val MAX_FRAMES = 40
    private const val FRAME_SIDE = 128
    private val strips = LruCache<String, Strip>(12)
    private const val POSTER_SIDE = 960
    private val thumbs = LruCache<String, Bitmap>(64)
    private val posters = LruCache<String, Bitmap>(6)
    private val lock = Mutex()

    fun cached(path: String): Strip? = strips.get(path)

    /** Calls [onStrip] each time a few more pictures are ready. */
    suspend fun load(path: String, durationMs: Long, onStrip: (Strip) -> Unit) {
        strips.get(path)?.let { return onStrip(it) }
        val step = maxOf(1000L, durationMs / MAX_FRAMES + 1)
        val count = (durationMs / step + 1).toInt()
        // One file at a time, so that opening a long project does not slow everything down.
        val strip = lock.withLock {
            strips.get(path) ?: withContext(Dispatchers.IO) {
                val frames = LinkedHashMap<Int, Bitmap>()
                useRetriever(path) { retriever ->
                    for (i in 0 until count) {
                        coroutineContext.ensureActive()
                        frame(retriever, i * step)?.let { frames[i] = it }
                        if (i % 4 == 0) Strip(step, frames.toMap()).let { withContext(Dispatchers.Main) { onStrip(it) } }
                    }
                }
                Strip(step, frames).also { if (frames.isNotEmpty()) strips.put(path, it) }
            }
        }
        onStrip(strip)
    }

    suspend fun getRepresentativeThumbnail(path: String?, isImage: Boolean = false): Bitmap? = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext null
        thumbs.get(path)?.let { return@withContext it }
        val bitmap = if (isImage) {
            runCatching { MediaImages.load(path, 256) }.getOrNull()
        } else {
            var found: Bitmap? = null
            useRetriever(path) { found = frame(it, 300) }
            found
        }
        bitmap?.also { thumbs.put(path, it) }
    }

    /** Sharp enough to fill most of the screen. Only a few are kept, because they are large. */
    suspend fun poster(path: String?, isImage: Boolean = false): Bitmap? = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext null
        posters.get(path)?.let { return@withContext it }
        var bitmap: Bitmap? = null
        if (isImage) bitmap = runCatching { MediaImages.load(path, POSTER_SIDE) }.getOrNull()
        else useRetriever(path) { bitmap = frame(it, 300, POSTER_SIDE) }
        bitmap?.also { posters.put(path, it) }
    }

    /** The exact picture of a video at one moment. */
    suspend fun pictureAt(path: String, atMs: Long): Bitmap? = withContext(Dispatchers.IO) {
        var found: Bitmap? = null
        useRetriever(path) { found = frame(it, atMs, POSTER_SIDE, MediaMetadataRetriever.OPTION_CLOSEST) }
        found
    }

    private fun frame(
        retriever: MediaMetadataRetriever, atMs: Long, side: Int = FRAME_SIDE * 2, option: Int = MediaMetadataRetriever.OPTION_CLOSEST_SYNC
    ): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            retriever.getScaledFrameAtTime(atMs * 1000, option, side, side)?.let { return it }
        }
        val full = retriever.getFrameAtTime(atMs * 1000, option) ?: return null
        val ratio = side.toFloat() / maxOf(full.width, full.height)
        if (ratio >= 1f) return full
        val small = Bitmap.createScaledBitmap(
            full, (full.width * ratio).toInt().coerceAtLeast(1), (full.height * ratio).toInt().coerceAtLeast(1), true
        )
        full.recycle()
        return small
    }

    private inline fun useRetriever(path: String, use: (MediaMetadataRetriever) -> Unit) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(path)
            use(retriever)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            // The timeline shows a plain block instead of pictures.
        } finally {
            runCatching { retriever.release() }
        }
    }
}
