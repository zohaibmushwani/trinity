package com.trinity.sample.data.repository

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import com.trinity.sample.data.model.VoiceoverTrack
import java.io.File
import java.util.UUID

/**
 * Safe MediaRecorder wrapper for recording timeline voiceovers into AAC .m4a files.
 * Caller must ensure RECORD_AUDIO permission is granted before calling [start].
 */
class VoiceoverRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var activeFile: File? = null
    private var startWallMs: Long = 0L
    private var startTimelineOffsetMs: Long = 0L

    val isRecording: Boolean
        get() = recorder != null

    fun start(timelineOffsetMs: Long): Result<Unit> {
        if (recorder != null) return Result.failure(IllegalStateException("Voiceover recording already active."))
        return runCatching {
            val dir = File(context.cacheDir, "voiceover").apply { mkdirs() }
            val target = File(dir, "vo_${UUID.randomUUID()}.m4a")
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(128_000)
            mr.setAudioSamplingRate(44_100)
            mr.setOutputFile(target.absolutePath)
            mr.prepare()
            mr.start()

            recorder = mr
            activeFile = target
            startWallMs = System.currentTimeMillis()
            startTimelineOffsetMs = timelineOffsetMs.coerceAtLeast(0L)
        }.onFailure {
            releaseInternal(deleteFile = true)
        }
    }

    suspend fun stopAndBuildTrack(indexLabel: Int): Result<VoiceoverTrack> {
        val mr = recorder ?: return Result.failure(IllegalStateException("Not recording."))
        val file = activeFile ?: return Result.failure(IllegalStateException("Missing audio file."))
        val elapsed = (System.currentTimeMillis() - startWallMs).coerceAtLeast(400L)
        val offset = startTimelineOffsetMs
        return runCatching {
            mr.stop()
            mr.release()
            recorder = null
            activeFile = null
            if (!file.exists() || file.length() == 0L) {
                throw IllegalStateException("Recorded voiceover file was empty.")
            }
            val measured = MediaUtils.getAudioDurationMs(file.absolutePath).coerceAtLeast(elapsed)
            val peaks = AudioWaveformExtractor.extractPeaks(file.absolutePath, bucketCount = 48)
            VoiceoverTrack(
                path = file.absolutePath,
                label = "Voiceover $indexLabel",
                startOffsetMs = offset,
                durationMs = measured,
                volume = 1.0f,
                peaks = peaks
            )
        }.onFailure {
            releaseInternal(deleteFile = true)
        }
    }

    fun cancel() {
        releaseInternal(deleteFile = true)
    }

    private fun releaseInternal(deleteFile: Boolean) {
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        if (deleteFile) {
            runCatching { activeFile?.delete() }
        }
        activeFile = null
    }
}
