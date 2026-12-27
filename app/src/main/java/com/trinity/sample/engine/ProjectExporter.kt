package com.trinity.sample.engine

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaMuxer
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.ExportProfile
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.data.repository.ExportResult
import com.trinity.sample.data.repository.Gallery
import com.trinity.sample.data.repository.freeFile
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Saves a project as an MP4 with everything the preview shows and plays. */
class ProjectExporter(private val context: Context, private val pcmCache: PcmCache) {
    /** Measured once; it does not change on a phone. */
    private var soundDelay: Int? = null

    /** [onProgress] gets 0..1. Cancelling the coroutine stops at once and removes the file. */
    suspend fun export(
        project: EditorSnapshot, title: String, filters: List<FilterPreset>, profile: ExportProfile, onProgress: (Float) -> Unit
    ): Result<ExportResult> {
        val dir = File(context.filesDir, "exports").apply { mkdirs() }
        // Not named .mp4 until finished, so that a half-made file never shows up in the list.
        val part = File(dir, "saving.part")
        val executor = Executors.newSingleThreadExecutor { Thread(it, "TrinitySave") }
        return try {
            missingFile(project)?.let { throw IOException("This file is missing: $it") }
            val mix = project.mixClips()
            val pcm = mix.map { it.path }.distinct().mapNotNull { path -> pcmCache.pcm(path)?.let { path to it } }.toMap()
            val plan = withContext(executor.asCoroutineDispatcher()) {
                encode(project, filters, profile, mix, pcm, part, onProgress)
            }
            val file = freeFile(dir, title)
            if (!part.renameTo(file)) throw IOException("Could not store the finished video")
            val inGallery = profile.saveCopyToGallery && Gallery.addVideo(context, file)
            Result.success(ExportResult(file.absolutePath, file.length(), plan.durationMs, inGallery))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            part.delete()
            executor.shutdown()
        }
    }

    private fun missingFile(project: EditorSnapshot): String? =
        (project.clips.map { (if (it.isFreezeFrame) it.freezeImagePath else null) ?: it.path } +
            project.pipOverlays.map { it.path } + project.sounds.map { it.path })
            .firstOrNull { !File(it).exists() }?.let { File(it).name }

    private suspend fun encode(
        project: EditorSnapshot, filters: List<FilterPreset>, profile: ExportProfile,
        mix: List<MixClip>, pcm: Map<String, String>, out: File, onProgress: (Float) -> Unit
    ): ExportPlan {
        var videoEncoder: MediaCodec? = null
        var soundEncoder: MediaCodec? = null
        var egl: EglCore? = null
        var renderer: FrameRenderer? = null
        var writer: Mp4Writer? = null
        val mixer = SoundMixer()
        try {
            val (video, plan) = createVideoEncoder(project, profile)
            videoEncoder = video
            val input = video.createInputSurface()
            video.start()
            val audio = createSoundEncoder(profile)
            soundEncoder = audio
            audio.start()
            egl = EglCore().apply { setWindow(input) }
            check(egl.hasWindow) { "Could not draw to the video encoder" }
            renderer = FrameRenderer(context.assets)
            val delay = soundDelay ?: SoundDelay.measure { createSoundEncoder(profile) }.also { soundDelay = it }
            val mp4 = Mp4Writer(out, soundEarlierUs = delay * 1_000_000L / SoundMixer.SAMPLE_RATE)
            writer = mp4
            mixer.setClips(mix, pcm)

            val scene = Scene(project, filters)
            var soundAt = 0L
            for (frame in 0 until plan.videoFrames) {
                coroutineContext.ensureActive()
                val isComplete = (1..DRAW_TRIES).any { renderer.draw(scene, plan.frameMs(frame), plan.width, plan.height, FRAME_WAIT_MS) }
                if (!isComplete) {
                    throw IOException("A video could not be read at ${plan.frameMs(frame).toLong() / 1000} s")
                }
                if (!egl.swap(plan.frameNs(frame))) throw IOException("The video encoder stopped")
                mp4.drain(video, Mp4Writer.VIDEO, untilEnd = false)
                soundAt = feedSound(audio, mixer, mp4, soundAt, plan.soundUntil(frame))
                onProgress((frame + 1f) / plan.videoFrames)
            }
            soundAt = feedSound(audio, mixer, mp4, soundAt, plan.soundFrames)
            video.signalEndOfInputStream()
            endSound(audio, mp4, soundAt)
            mp4.drain(video, Mp4Writer.VIDEO, untilEnd = true)
            mp4.drain(audio, Mp4Writer.SOUND, untilEnd = true)
            mp4.finish()
            return plan
        } finally {
            mixer.close()
            runCatching { renderer?.close() }
            runCatching { egl?.close() }
            runCatching { videoEncoder?.release() }
            runCatching { soundEncoder?.release() }
            runCatching { writer?.close() }
        }
    }

    private suspend fun feedSound(audio: MediaCodec, mixer: SoundMixer, mp4: Mp4Writer, from: Long, until: Long): Long {
        var at = from
        while (at < until) {
            coroutineContext.ensureActive()
            val index = audio.dequeueInputBuffer(10_000)
            mp4.drain(audio, Mp4Writer.SOUND, untilEnd = false)
            if (index < 0) continue
            val buffer = audio.getInputBuffer(index)!!.order(ByteOrder.nativeOrder())
            val frames = minOf(until - at, SOUND_BLOCK.toLong(), buffer.remaining() / BYTES_PER_FRAME.toLong()).toInt()
            val samples = ShortArray(frames * SoundMixer.CHANNELS)
            mixer.render(at, samples, frames)
            buffer.asShortBuffer().put(samples)
            audio.queueInputBuffer(index, 0, frames * BYTES_PER_FRAME, at * 1_000_000 / SoundMixer.SAMPLE_RATE, 0)
            at += frames
        }
        return at
    }

    private suspend fun endSound(audio: MediaCodec, mp4: Mp4Writer, at: Long) {
        while (true) {
            coroutineContext.ensureActive()
            val index = audio.dequeueInputBuffer(10_000)
            if (index >= 0) {
                audio.queueInputBuffer(index, 0, 0, at * 1_000_000 / SoundMixer.SAMPLE_RATE, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                return
            }
            mp4.drain(audio, Mp4Writer.SOUND, untilEnd = false)
        }
    }

    private fun createSoundEncoder(profile: ExportProfile): MediaCodec {
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, SoundMixer.SAMPLE_RATE, SoundMixer.CHANNELS)
        format.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
        format.setInteger(MediaFormat.KEY_BIT_RATE, profile.audioBitRateKbps.coerceIn(96, 320) * 1000)
        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        try {
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        } catch (e: Exception) {
            encoder.release()
            throw e
        }
        return encoder
    }

    /** Tries each H.264 encoder until one accepts the size, best ones first. */
    private fun createVideoEncoder(project: EditorSnapshot, profile: ExportProfile): Pair<MediaCodec, ExportPlan> {
        val mime = MediaFormat.MIMETYPE_VIDEO_AVC
        val encoders = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            .filter { it.isEncoder && mime in it.supportedTypes.map(String::lowercase) }
        for (info in encoders) {
            val video = info.getCapabilitiesForType(mime).videoCapabilities ?: continue
            val step = maxOf(2, video.widthAlignment, video.heightAlignment)
            val plan = ExportPlan.of(project, profile.resolution.shortSide, profile.frameRate, step)
            // Some encoders list only wide sizes but take the same size upright, so configure has the last word.
            if (!video.isSizeSupported(plan.width, plan.height) && !video.isSizeSupported(plan.height, plan.width)) continue
            val format = MediaFormat.createVideoFormat(mime, plan.width, plan.height)
            format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            format.setInteger(MediaFormat.KEY_BIT_RATE, video.bitrateRange.clamp(profile.videoBitRateKbps * 1000))
            format.setInteger(MediaFormat.KEY_FRAME_RATE, plan.fps)
            format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            var encoder: MediaCodec? = null
            try {
                encoder = MediaCodec.createByCodecName(info.name)
                encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                return encoder to plan
            } catch (_: Exception) {
                encoder?.release()
            }
        }
        throw IOException("This phone cannot save ${profile.resolution.label}. Choose a smaller size.")
    }

    private companion object {
        const val FRAME_WAIT_MS = 5_000L
        const val DRAW_TRIES = 3
        const val SOUND_BLOCK = 1024
        const val BYTES_PER_FRAME = SoundMixer.CHANNELS * 2
    }
}

/**
 * Collects encoded picture and sound, and writes them once both formats are known. Sound is
 * written [soundEarlierUs] earlier, which makes up for the delay that encoding adds.
 */
private class Mp4Writer(file: File, private val soundEarlierUs: Long) : AutoCloseable {
    private class Sample(val track: Int, val data: ByteBuffer, val info: MediaCodec.BufferInfo)

    private val muxer = MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    private val tracks = arrayOf<Int?>(null, null)
    private val waiting = mutableListOf<Sample>()
    private val info = MediaCodec.BufferInfo()
    private var started = false

    fun drain(encoder: MediaCodec, kind: Int, untilEnd: Boolean) {
        var idle = 0
        while (true) {
            val index = encoder.dequeueOutputBuffer(info, if (untilEnd) 10_000 else 0)
            if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                tracks[kind] = muxer.addTrack(encoder.outputFormat)
                startWhenReady()
            } else if (index < 0) {
                if (!untilEnd) return
                if (++idle > 1000) throw IOException("The encoder did not finish")
            } else {
                idle = 0
                val isSetup = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                if (info.size > 0 && !isSetup) write(kind, encoder.getOutputBuffer(index)!!)
                encoder.releaseOutputBuffer(index, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
            }
        }
    }

    private fun write(kind: Int, data: ByteBuffer) {
        if (kind == SOUND && soundEarlierUs > 0) {
            // Packets from before the start hold only the encoder's run-up.
            if (info.presentationTimeUs < soundEarlierUs - PACKET_US / 2) return
            info.presentationTimeUs = (info.presentationTimeUs - soundEarlierUs).coerceAtLeast(0)
        }
        data.position(info.offset).limit(info.offset + info.size)
        if (started) {
            muxer.writeSampleData(tracks[kind]!!, data, info)
            return
        }
        val copy = ByteBuffer.allocateDirect(info.size).put(data)
        copy.flip()
        waiting += Sample(kind, copy, MediaCodec.BufferInfo().apply { set(0, info.size, info.presentationTimeUs, info.flags) })
    }

    private fun startWhenReady() {
        if (tracks.any { it == null }) return
        muxer.start()
        started = true
        waiting.forEach { muxer.writeSampleData(tracks[it.track]!!, it.data, it.info) }
        waiting.clear()
    }

    fun finish() {
        if (!started) throw IOException("The encoder made no video")
        started = false
        muxer.stop()
    }

    override fun close() = muxer.release()

    companion object {
        const val VIDEO = 0
        const val SOUND = 1
        const val PACKET_US = 1024 * 1_000_000L / SoundMixer.SAMPLE_RATE
    }
}
