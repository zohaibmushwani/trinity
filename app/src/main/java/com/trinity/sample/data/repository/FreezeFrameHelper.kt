package com.trinity.sample.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.engine.StillRenderer
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Extracts a crisp PNG freeze-frame from the active clip at [localTimeMs]
 * and returns a standalone still [MediaClip] ready to insert on the timeline.
 */
object FreezeFrameHelper {

    suspend fun createFreezeFrameClip(
        context: Context,
        sourceClip: MediaClip,
        localTimeMs: Long,
        freezeDurationMs: Long = 2000L
    ): MediaClip? = withContext(Dispatchers.IO) {
        if (sourceClip.isFreezeFrame && !sourceClip.freezeImagePath.isNullOrBlank()) {
            return@withContext sourceClip.copy(
                id = UUID.randomUUID().toString(),
                displayName = "${sourceClip.displayName} Freeze",
                durationMs = freezeDurationMs,
                trimStartMs = 0L,
                trimEndMs = freezeDurationMs
            )
        }
        val file = File(sourceClip.path)
        if (!file.exists() || file.length() == 0L) return@withContext null

        val retriever = MediaMetadataRetriever()
        try {
            val safeMs = localTimeMs.coerceIn(sourceClip.safeTrimStartMs, sourceClip.safeTrimEndMs)
            val bitmap = drawn(context, sourceClip, safeMs) ?: retriever.run {
                setDataSource(sourceClip.path)
                getFrameAtTime(safeMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
            } ?: retriever.getFrameAtTime(safeMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return@withContext null

            val dir = MediaUtils.mediaDir(context)
            val outFile = File(dir, "freeze_${UUID.randomUUID()}.png")
            outFile.outputStream().use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, stream)
            }
            val w = bitmap.width
            val h = bitmap.height
            bitmap.recycle()

            MediaClip(
                id = UUID.randomUUID().toString(),
                path = outFile.absolutePath,
                displayName = "Freeze",
                durationMs = freezeDurationMs,
                trimStartMs = 0L,
                trimEndMs = freezeDurationMs,
                width = w,
                height = h,
                rotationDeg = 0,
                speed = 1.0f,
                isFreezeFrame = true,
                freezeImagePath = outFile.absolutePath,
                isMuted = true
            )
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    /** The picture as the preview draws it, so that its colours do not jump where the video stops. */
    private suspend fun drawn(context: Context, clip: MediaClip, atMs: Long): Bitmap? = try {
        val whole = MediaClip(path = clip.path, durationMs = clip.durationMs, width = clip.width, height = clip.height, rotationDeg = clip.rotationDeg)
        StillRenderer.render(context, EditorSnapshot(clips = listOf(whole)), emptyList(), atMs, whole.displayWidth, whole.displayHeight)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}
