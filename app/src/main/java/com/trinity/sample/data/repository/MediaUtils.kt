package com.trinity.sample.data.repository

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.provider.OpenableColumns
import com.trinity.sample.R
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.MusicTrack
import com.trinity.sample.engine.Decoders
import com.trinity.sample.engine.MediaImages
import com.trinity.sample.engine.findSound
import com.trinity.sample.engine.findVideo
import java.io.File
import java.nio.ByteBuffer
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object MediaUtils {
    private const val UNUSED_AFTER_MS = 24 * 60 * 60 * 1000L
    private const val PHOTO_MS = 3000L
    /** About how long the last picture is shown. */
    private const val PICTURE_MS = 33L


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

    fun getAudioDurationMs(path: String): Long = durationOf { it.setDataSource(path) }

    fun durationOf(context: Context, uri: Uri): Long = durationOf { it.setDataSource(context, uri) }

    private fun durationOf(open: (MediaMetadataRetriever) -> Unit): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            open(retriever)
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
            if (retriever.isOnlySound()) return null
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.takeIf { it > 0 } ?: lastPictureMs(path)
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

    private fun MediaMetadataRetriever.isOnlySound() =
        extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes" && extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) != "yes"

    /** For a file that does not say how long it is, as those recorded in a browser. */
    private fun lastPictureMs(path: String): Long {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(path)
            extractor.selectTrack(extractor.findVideo() ?: return 0L)
            var last = 0L
            // The end of the file, as far as it can be reached without reading everything before it.
            extractor.seekTo(Long.MAX_VALUE / 2, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            if (extractor.sampleTrackIndex < 0) extractor.seekTo(0L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            while (extractor.sampleTrackIndex >= 0) {
                last = maxOf(last, extractor.sampleTime)
                if (!extractor.advance()) break
            }
            last / 1000 + PICTURE_MS
        } catch (_: Exception) {
            0L
        } finally {
            extractor.release()
        }
    }

    /** When the first [most] pictures of a video are shown, in microseconds and in order. */
    fun pictureTimes(file: File, most: Int): LongArray {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(file.path)
            extractor.selectTrack(extractor.findVideo() ?: return LongArray(0))
            val times = ArrayList<Long>(most)
            while (times.size < most && extractor.sampleTrackIndex >= 0) {
                times += extractor.sampleTime
                extractor.advance()
            }
            times.sorted().toLongArray()
        } catch (_: Exception) {
            LongArray(0)
        } finally {
            extractor.release()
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

    /** Null if it cannot be used. [tell] gets what to say about it then, and also when only its sound is missing. */
    suspend fun copyPickedVideo(context: Context, uri: Uri, tell: (Int) -> Unit = {}): MediaClip? = withContext(Dispatchers.IO) {
        val displayName = queryDisplayName(context, uri) ?: context.getString(R.string.imported_video)
        val outFile = File(mediaDir(context), "clip_${UUID.randomUUID()}.mp4")
        copy(context, uri, outFile) ?: return@withContext null
        val clip = inspectVideoFile(outFile.absolutePath, displayName.substringBeforeLast('.'), isFromCamera = false)
        val problem = when {
            clip == null -> if (soundMime(outFile.path) == null) null else R.string.message_video_only_sound
            !Decoders.showsPicture(outFile.path) -> R.string.message_video_unknown_kind
            else -> return@withContext clip.withKnownSound(tell)
        }
        outFile.delete()
        problem?.let(tell)
        null
    }

    /** Sound that this phone cannot play is turned off. Otherwise the whole video could not be saved because of it. */
    private fun MediaClip.withKnownSound(tell: (Int) -> Unit): MediaClip {
        if (soundMime(path)?.let(Decoders::isKnown) != false) return this
        tell(R.string.message_video_unknown_sound)
        return copy(isMuted = true)
    }

    private fun soundMime(path: String): String? {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(path)
            extractor.findSound()?.let { extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME) }
        } catch (_: Exception) {
            null
        } finally {
            extractor.release()
        }
    }

    /** A picked video, or a photo as a still clip. Null if it is neither or cannot be read. */
    suspend fun copyPickedMedia(context: Context, uri: Uri, tell: (Int) -> Unit = {}): MediaClip? {
        val type = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
        return if (type.startsWith("image/")) copyPickedPhoto(context, uri) else copyPickedVideo(context, uri, tell)
    }

    suspend fun copyPickedPhoto(context: Context, uri: Uri): MediaClip? {
        val name = withContext(Dispatchers.IO) { queryDisplayName(context, uri) }.orEmpty().substringBeforeLast('.')
        val file = copyPickedImage(context, uri) ?: return null
        return withContext(Dispatchers.IO) { photoClip(file.absolutePath, name) ?: null.also { file.delete() } }
    }

    /** A photo is a still that can be made any length. */
    fun photoClip(path: String, displayName: String): MediaClip? {
        val (width, height) = MediaImages.size(path) ?: return null
        return MediaClip(
            path = path, displayName = displayName, durationMs = PHOTO_MS, width = width, height = height,
            isFreezeFrame = true, freezeImagePath = path, isMuted = true
        )
    }

    suspend fun copyPickedAudio(context: Context, uri: Uri): MusicTrack? = withContext(Dispatchers.IO) {
        val displayName = queryDisplayName(context, uri) ?: context.getString(R.string.imported_sound)
        val ext = displayName.substringAfterLast('.', "mp3").take(4)
        val outFile = File(mediaDir(context), "audio_${UUID.randomUUID()}.$ext")
        copy(context, uri, outFile) ?: return@withContext null
        if (soundMime(outFile.path)?.let(Decoders::isKnown) == false) {
            outFile.delete()
            return@withContext null
        }
        val duration = getAudioDurationMs(outFile.absolutePath).coerceAtLeast(1000L)
        MusicTrack(
            title = displayName.substringBeforeLast('.'),
            artist = "",
            path = outFile.absolutePath,
            durationMs = duration,
            isBundled = false,
            startMs = 0L,
            endMs = duration
        )
    }

    /** Takes only the sound of a picked video, or null when it has none. */
    suspend fun copySoundOfVideo(context: Context, uri: Uri, title: String): MusicTrack? = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        val target = File(mediaDir(context), "sound_${UUID.randomUUID()}.m4a")
        val name = queryDisplayName(context, uri)?.substringBeforeLast('.')?.takeIf { it.any(Char::isLetter) } ?: title
        try {
            extractor.setDataSource(context, uri, null)
            val track = extractor.findSound() ?: return@withContext null
            // Sound that this kind of file cannot hold is taken with its video.
            val isWritten = runCatching { extractor.writeSound(track, target) }.isSuccess
            if (!isWritten && copy(context, uri, target) == null) return@withContext null
            val duration = getAudioDurationMs(target.path)
            if (duration > 0) return@withContext MusicTrack(title = name, artist = "", path = target.path, durationMs = duration)
        } catch (_: Exception) {
            // Reported by the caller, as for a video without sound.
        } finally {
            extractor.release()
        }
        target.delete()
        null
    }

    private fun MediaExtractor.writeSound(track: Int, target: File) {
        selectTrack(track)
        val format = getTrackFormat(track)
        val muxer = MediaMuxer(target.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        try {
            val out = muxer.addTrack(format)
            muxer.start()
            val room = if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) else 0
            val buffer = ByteBuffer.allocateDirect(maxOf(room, 1 shl 17))
            val info = MediaCodec.BufferInfo()
            while (true) {
                val size = readSampleData(buffer, 0)
                if (size < 0) break
                info.set(0, size, sampleTime, MediaCodec.BUFFER_FLAG_KEY_FRAME)
                muxer.writeSampleData(out, buffer, info)
                advance()
            }
            muxer.stop()
        } finally {
            muxer.release()
        }
    }

    internal fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }
}
