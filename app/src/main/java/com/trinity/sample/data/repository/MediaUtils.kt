package com.trinity.sample.data.repository

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.MusicTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

object MediaUtils {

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
        return "%.2f MB".format(mb)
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

    suspend fun copyPickedVideoToCache(context: Context, uri: Uri): MediaClip? = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "clips").apply { mkdirs() }
        val displayName = queryDisplayName(context, uri) ?: "Imported Clip"
        val outFile = File(dir, "clip_${UUID.randomUUID()}.mp4")
        val copied = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                outFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null
            true
        }.getOrDefault(false)
        if (!copied || outFile.length() == 0L) return@withContext null
        inspectVideoFile(outFile.absolutePath, displayName.substringBeforeLast('.'), isFromCamera = false)
    }

    suspend fun copyPickedAudioToCache(context: Context, uri: Uri): MusicTrack? = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "music").apply { mkdirs() }
        val displayName = queryDisplayName(context, uri) ?: "Imported Audio"
        val ext = displayName.substringAfterLast('.', "mp3").take(4)
        val outFile = File(dir, "audio_${UUID.randomUUID()}.$ext")
        val copied = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                outFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null
            true
        }.getOrDefault(false)
        if (!copied || outFile.length() == 0L) return@withContext null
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
