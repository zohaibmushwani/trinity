package com.trinity.sample.data.repository

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.MusicTrack
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object MediaUtils {
    private const val UNUSED_AFTER_MS = 24 * 60 * 60 * 1000L


    fun formatTimeMs(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val totalSeconds = safe / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        val tenths = (safe % 1000L) / 100L
        return "%02d:%02d.%d".format(minutes, seconds, tenths)
    }

    fun formatCompactDuration(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val totalSeconds = safe / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "%d:%02d".format(minutes, seconds)
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return "%.1f KB".format(kb)
        val mb = kb / 1024.0
        return (if (mb < 10) "%.1f MB" else "%.0f MB").format(mb)
    }

    fun getAudioDurationMs(path: String): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun inspectVideoFile(path: String, displayName: String, isFromCamera: Boolean, speed: Float = 1f): MediaClip? {
        val file = File(path)
        if (!file.exists() || file.length() == 0L) return null
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 1000L
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 720
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1280
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            MediaClip(
                path = path,
                displayName = displayName,
                durationMs = duration.coerceAtLeast(300L),
                trimStartMs = 0L,
                trimEndMs = duration.coerceAtLeast(300L),
                width = width,
                height = height,
                rotationDeg = rotation,
                speed = speed,
                isFromCamera = isFromCamera
            )
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    /** Media of the user's projects. Not the cache folder, which Android may empty. */
    fun mediaDir(context: Context): File = File(context.filesDir, "media").apply { mkdirs() }

    /** Deletes imported media that no saved project mentions, such as from a deleted project. */
    suspend fun deleteUnusedMedia(context: Context, now: Long = System.currentTimeMillis()) = withContext(Dispatchers.IO) {
        val old = mediaDir(context).listFiles { f -> now - f.lastModified() > UNUSED_AFTER_MS }.orEmpty()
        if (old.isEmpty()) return@withContext
        // Raw text, so that a project this version cannot read still protects its media.
        val projects = File(context.filesDir, "drafts").listFiles().orEmpty().map { it.readText() }
        old.filter { file -> projects.none { file.name in it } }.forEach { it.delete() }
    }

    suspend fun copyPickedImage(context: Context, uri: Uri): File? = withContext(Dispatchers.IO) {
        copy(context, uri, File(mediaDir(context), "image_${UUID.randomUUID()}.jpg"))
    }

    private fun copy(context: Context, uri: Uri, target: File): File? {
        val copied = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input -> target.outputStream().use { input.copyTo(it) } }
        }.getOrNull()
        if (copied != null && copied > 0) return target
        target.delete()
        return null
    }

    suspend fun copyPickedVideo(context: Context, uri: Uri): MediaClip? = withContext(Dispatchers.IO) {
        val displayName = queryDisplayName(context, uri) ?: "Imported Clip"
        val outFile = File(mediaDir(context), "clip_${UUID.randomUUID()}.mp4")
        copy(context, uri, outFile) ?: return@withContext null
        inspectVideoFile(outFile.absolutePath, displayName.substringBeforeLast('.'), isFromCamera = false)
    }

    suspend fun copyPickedAudio(context: Context, uri: Uri): MusicTrack? = withContext(Dispatchers.IO) {
        val displayName = queryDisplayName(context, uri) ?: "Imported Audio"
        val ext = displayName.substringAfterLast('.', "mp3").take(4)
        val outFile = File(mediaDir(context), "audio_${UUID.randomUUID()}.$ext")
        copy(context, uri, outFile) ?: return@withContext null
        val duration = getAudioDurationMs(outFile.absolutePath).coerceAtLeast(1000L)
        MusicTrack(
            title = displayName.substringBeforeLast('.'),
            artist = "Imported Track",
            path = outFile.absolutePath,
            durationMs = duration,
            isBundled = false,
            startMs = 0L,
            endMs = duration
        )
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }
}
