package com.trinity.sample.data.repository

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.trinity.sample.data.model.ExportProfile
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.domain.engine.DefaultMediaImportValidator
import com.trinity.sample.domain.engine.ExportStrategy
import com.trinity.sample.domain.engine.MediaImportValidator
import com.trinity.sample.domain.engine.MediaValidationResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import kotlin.coroutines.coroutineContext

data class ExportResult(
    val outputPath: String,
    val fileSizeBytes: Long,
    val durationMs: Long,
    val savedToGallery: Boolean,
    val warnings: List<String> = emptyList()
)

/**
 * Default fast remuxing ExportStrategy using Android platform MediaExtractor + MediaMuxer.
 * Handles missing files, audio-less clips, muted clips, mixed track layouts, cancellation,
 * and cleans up partial output files on failure or cancellation.
 */
class VideoExportEngine(
    private val context: Context,
    private val validator: MediaImportValidator = DefaultMediaImportValidator()
) : ExportStrategy {

    override val id: String = "standard_mux_mp4"
    override val displayName: String = "Fast MP4 Remux"
    override val supportsVariableResolution: Boolean = false

    override suspend fun export(
        clips: List<MediaClip>,
        profile: ExportProfile,
        onProgress: (Float, String) -> Unit
    ): Result<ExportResult> = exportClips(clips, profile, onProgress)

    suspend fun exportClips(
        clips: List<MediaClip>,
        profile: ExportProfile,
        onProgress: (Float, String) -> Unit
    ): Result<ExportResult> = withContext(Dispatchers.IO) {
        val validation = validator.validateTimeline(clips)
        if (validation is MediaValidationResult.Invalid) {
            return@withContext Result.failure(IllegalArgumentException(validation.reason))
        }

        val exportDir = File(context.filesDir, "exports").apply { mkdirs() }
        val outputFile = File(exportDir, "trinity_${System.currentTimeMillis()}.mp4")
        val totalDurationUs = clips.sumOf { (it.safeTrimEndMs - it.safeTrimStartMs).coerceAtLeast(100L) * 1000L }
        val warnings = mutableListOf<String>()

        var muxer: MediaMuxer? = null
        try {
            onProgress(0.04f, "Validating clip tracks…")

            val firstExtractor = MediaExtractor()
            var videoFormat: MediaFormat? = null
            var audioFormat: MediaFormat? = null
            var rotationDegrees = 0
            try {
                firstExtractor.setDataSource(clips.first().path)
                for (i in 0 until firstExtractor.trackCount) {
                    val format = firstExtractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                    if (mime.startsWith("video/") && videoFormat == null) {
                        videoFormat = format
                        if (format.containsKey(MediaFormat.KEY_ROTATION)) {
                            rotationDegrees = format.getInteger(MediaFormat.KEY_ROTATION)
                        }
                    } else if (mime.startsWith("audio/") && audioFormat == null && !clips.first().isMuted) {
                        audioFormat = format
                    }
                }
            } finally {
                runCatching { firstExtractor.release() }
            }

            if (videoFormat == null) {
                return@withContext Result.failure(IllegalStateException("First clip has no supported video track."))
            }

            val baseVideoMime = videoFormat.getString(MediaFormat.KEY_MIME)
            val baseWidth = if (videoFormat.containsKey(MediaFormat.KEY_WIDTH)) videoFormat.getInteger(MediaFormat.KEY_WIDTH) else -1
            val baseHeight = if (videoFormat.containsKey(MediaFormat.KEY_HEIGHT)) videoFormat.getInteger(MediaFormat.KEY_HEIGHT) else -1

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            if (rotationDegrees != 0) {
                muxer.setOrientationHint(rotationDegrees)
            }

            val muxerVideoTrack = muxer.addTrack(videoFormat)
            val muxerAudioTrack = audioFormat?.let { muxer.addTrack(it) } ?: -1
            muxer.start()

            val buffer = ByteBuffer.allocate(1024 * 1024)
            val bufferInfo = MediaCodec.BufferInfo()
            var videoOffsetUs = 0L
            var audioOffsetUs = 0L
            var wroteAnyVideoSample = false

            clips.forEachIndexed { clipIdx, clip ->
                coroutineContext.ensureActive()
                onProgress(
                    0.08f + 0.8f * (clipIdx.toFloat() / clips.size),
                    "Muxing clip ${clipIdx + 1} of ${clips.size}…"
                )

                val trimStartUs = clip.safeTrimStartMs * 1000L
                val trimEndUs = clip.safeTrimEndMs * 1000L

                val videoCheck = checkTrackCompatibility(clip.path, "video/", baseVideoMime, baseWidth, baseHeight)
                if (!videoCheck.compatible) {
                    warnings.add("${clip.displayName} skipped (${videoCheck.reason}).")
                    return@forEachIndexed
                }

                val videoMaxPts = copyTrackSamples(
                    clipPath = clip.path,
                    mimePrefix = "video/",
                    trimStartUs = trimStartUs,
                    trimEndUs = trimEndUs,
                    ptsOffsetUs = videoOffsetUs,
                    muxer = muxer,
                    muxerTrackIndex = muxerVideoTrack,
                    buffer = buffer,
                    bufferInfo = bufferInfo
                ) { samplePtsInClip ->
                    val overall = (videoOffsetUs + samplePtsInClip).toFloat() / totalDurationUs.coerceAtLeast(1L)
                    onProgress(
                        (0.08f + overall * 0.82f).coerceIn(0.08f, 0.92f),
                        "Muxing clip ${clipIdx + 1} of ${clips.size}…"
                    )
                }

                if (videoMaxPts >= 0L) {
                    wroteAnyVideoSample = true
                    videoOffsetUs += videoMaxPts.coerceAtLeast(33_333L) + 33_333L
                }

                if (muxerAudioTrack >= 0 && !clip.isMuted) {
                    val audioMaxPts = copyTrackSamples(
                        clipPath = clip.path,
                        mimePrefix = "audio/",
                        trimStartUs = trimStartUs,
                        trimEndUs = trimEndUs,
                        ptsOffsetUs = audioOffsetUs,
                        muxer = muxer,
                        muxerTrackIndex = muxerAudioTrack,
                        buffer = buffer,
                        bufferInfo = bufferInfo,
                        onSampleProgress = null
                    )
                    audioOffsetUs += if (audioMaxPts > 0L) audioMaxPts + 23_220L else (trimEndUs - trimStartUs)
                } else if (muxerAudioTrack >= 0 && clip.isMuted) {
                    audioOffsetUs += (trimEndUs - trimStartUs)
                }
            }

            if (!wroteAnyVideoSample) {
                throw IllegalStateException("No compatible video frames were found in the selected clips.")
            }

            muxer.stop()
            muxer.release()
            muxer = null

            if (!outputFile.exists() || outputFile.length() == 0L) {
                throw IllegalStateException("Exported MP4 file was empty.")
            }

            var savedToGallery = false
            if (profile.saveCopyToGallery) {
                onProgress(0.95f, "Saving copy to Gallery…")
                savedToGallery = saveToMediaStore(outputFile)
                if (!savedToGallery) {
                    warnings.add("Saved inside app storage; Gallery copy could not be created.")
                }
            }

            onProgress(1.0f, "Export complete")
            Result.success(
                ExportResult(
                    outputPath = outputFile.absolutePath,
                    fileSizeBytes = outputFile.length(),
                    durationMs = (videoOffsetUs / 1000L).coerceAtLeast(clips.sumOf { it.effectiveDurationMs }),
                    savedToGallery = savedToGallery,
                    warnings = warnings
                )
            )
        } catch (cancel: CancellationException) {
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            if (outputFile.exists()) outputFile.delete()
            throw cancel
        } catch (e: Exception) {
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            if (outputFile.exists()) outputFile.delete()
            Result.failure(e)
        }
    }

    private data class CompatibilityCheck(val compatible: Boolean, val reason: String = "")

    private fun checkTrackCompatibility(
        path: String,
        mimePrefix: String,
        baseMime: String?,
        baseWidth: Int,
        baseHeight: Int
    ): CompatibilityCheck {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(path)
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith(mimePrefix)) {
                    if (baseMime != null && mime != baseMime) {
                        return CompatibilityCheck(false, "codec mismatch: $mime")
                    }
                    val w = if (fmt.containsKey(MediaFormat.KEY_WIDTH)) fmt.getInteger(MediaFormat.KEY_WIDTH) else baseWidth
                    val h = if (fmt.containsKey(MediaFormat.KEY_HEIGHT)) fmt.getInteger(MediaFormat.KEY_HEIGHT) else baseHeight
                    if (baseWidth > 0 && baseHeight > 0 && (w != baseWidth || h != baseHeight)) {
                        return CompatibilityCheck(false, "resolution ${w}x${h} differs from ${baseWidth}x${baseHeight}")
                    }
                    return CompatibilityCheck(true)
                }
            }
            CompatibilityCheck(false, "no video track")
        } catch (e: Exception) {
            CompatibilityCheck(false, e.localizedMessage ?: "unreadable media")
        } finally {
            runCatching { extractor.release() }
        }
    }

    private suspend fun copyTrackSamples(
        clipPath: String,
        mimePrefix: String,
        trimStartUs: Long,
        trimEndUs: Long,
        ptsOffsetUs: Long,
        muxer: MediaMuxer,
        muxerTrackIndex: Int,
        buffer: ByteBuffer,
        bufferInfo: MediaCodec.BufferInfo,
        onSampleProgress: ((Long) -> Unit)?
    ): Long {
        val extractor = MediaExtractor()
        var maxWrittenRelativePts = -1L
        try {
            extractor.setDataSource(clipPath)
            var trackIndex = -1
            for (i in 0 until extractor.trackCount) {
                val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith(mimePrefix)) {
                    trackIndex = i
                    break
                }
            }
            if (trackIndex < 0) return -1L

            extractor.selectTrack(trackIndex)
            extractor.seekTo(trimStartUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            var firstSamplePts = -1L
            var sampleCounter = 0

            while (true) {
                if (sampleCounter++ % 16 == 0) coroutineContext.ensureActive()
                buffer.clear()
                val size = extractor.readSampleData(buffer, 0)
                if (size < 0) break

                val sampleTime = extractor.sampleTime
                if (sampleTime > trimEndUs) break

                if (sampleTime >= trimStartUs - 500_000L) {
                    if (firstSamplePts < 0L) firstSamplePts = sampleTime
                    val relativePts = (sampleTime - firstSamplePts).coerceAtLeast(0L)
                    bufferInfo.offset = 0
                    bufferInfo.size = size
                    bufferInfo.presentationTimeUs = ptsOffsetUs + relativePts
                    bufferInfo.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                        MediaCodec.BUFFER_FLAG_KEY_FRAME
                    } else {
                        0
                    }
                    muxer.writeSampleData(muxerTrackIndex, buffer, bufferInfo)
                    if (relativePts > maxWrittenRelativePts) maxWrittenRelativePts = relativePts
                    onSampleProgress?.invoke(relativePts)
                }

                extractor.advance()
            }
        } finally {
            runCatching { extractor.release() }
        }
        return maxWrittenRelativePts
    }

    private fun saveToMediaStore(file: File): Boolean {
        return runCatching {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Trinity")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            resolver.openOutputStream(uri)?.use { output ->
                file.inputStream().use { input -> input.copyTo(output) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
            }
            true
        }.getOrDefault(false)
    }
}
