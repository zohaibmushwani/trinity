package com.trinity.sample.data.repository

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.LruCache
import com.trinity.sample.data.model.MediaClip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Memory-cached background video frame extractor powering timeline filmstrips,
 * saved draft card thumbnails, and PIP previews.
 */
object FilmstripCache {
    private val cache = object : LruCache<String, List<Bitmap>>(32) {}
    private val singleThumbCache = object : LruCache<String, Bitmap>(64) {}

    suspend fun getClipFilmstrip(clip: MediaClip, frameCount: Int = 8): List<Bitmap> = withContext(Dispatchers.IO) {
        val count = frameCount.coerceIn(2, 16)
        val key = "${clip.id}_${clip.safeTrimStartMs}_${clip.safeTrimEndMs}_$count"
        cache.get(key)?.let { return@withContext it }

        if (clip.isFreezeFrame && !clip.freezeImagePath.isNullOrBlank()) {
            val bmp = decodeScaledBitmap(clip.freezeImagePath, 96, 128) ?: return@withContext emptyList()
            val repeated = List(count) { bmp }
            cache.put(key, repeated)
            return@withContext repeated
        }

        val file = File(clip.path)
        if (!file.exists() || file.length() == 0L) return@withContext emptyList()

        val retriever = MediaMetadataRetriever()
        val frames = mutableListOf<Bitmap>()
        try {
            retriever.setDataSource(clip.path)
            val startUs = clip.safeTrimStartMs * 1000L
            val spanUs = ((clip.safeTrimEndMs - clip.safeTrimStartMs).coerceAtLeast(100L)) * 1000L
            for (i in 0 until count) {
                val frac = if (count == 1) 0f else i.toFloat() / (count - 1).coerceAtLeast(1)
                val timeUs = startUs + (spanUs * frac).toLong()
                val raw = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (raw != null) {
                    val scaled = scaleCenter(raw, 88, 112)
                    if (scaled !== raw) raw.recycle()
                    frames += scaled
                }
            }
        } catch (_: Exception) {
            // Return whatever frames were extracted safely
        } finally {
            runCatching { retriever.release() }
        }
        if (frames.isNotEmpty()) {
            cache.put(key, frames)
        }
        frames
    }

    suspend fun getRepresentativeThumbnail(path: String?, isImage: Boolean = false): Bitmap? = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext null
        singleThumbCache.get(path)?.let { return@withContext it }
        val file = File(path)
        if (!file.exists() || file.length() == 0L) return@withContext null

        val bmp = if (isImage) {
            decodeScaledBitmap(path, 220, 220)
        } else {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(path)
                val raw = retriever.getFrameAtTime(300_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.getFrameAtTime(0L)
                raw?.let {
                    val scaled = scaleCenter(it, 220, 220)
                    if (scaled !== it) it.recycle()
                    scaled
                }
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }

        if (bmp != null) {
            singleThumbCache.put(path, bmp)
        }
        bmp
    }

    private fun decodeScaledBitmap(path: String, targetW: Int, targetH: Int): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= targetW && bounds.outHeight / (sample * 2) >= targetH) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val raw = BitmapFactory.decodeFile(path, opts) ?: return null
            val scaled = scaleCenter(raw, targetW, targetH)
            if (scaled !== raw) raw.recycle()
            scaled
        }.getOrNull()
    }

    private fun scaleCenter(src: Bitmap, maxW: Int, maxH: Int): Bitmap {
        val ratio = minOf(maxW.toFloat() / src.width.coerceAtLeast(1), maxH.toFloat() / src.height.coerceAtLeast(1))
        if (ratio >= 1f) return src
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }
}
