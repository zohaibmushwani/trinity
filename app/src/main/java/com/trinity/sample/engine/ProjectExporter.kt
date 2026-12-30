package com.trinity.sample.engine

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Bundle
import android.os.SystemClock
import android.view.Surface
import com.trinity.sample.R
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
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Saves a project as an MP4 with everything the preview shows and plays. */
class ProjectExporter(private val context: Context, private val pcmCache: PcmCache) {
    /** Measured once; it does not change on a phone. */
    private var soundShift: SoundShift? = null
    private val dir get() = File(context.filesDir, "exports").apply { mkdirs() }

    /** Lets a test on a phone leave out or break some of the ways to save. */
    internal var changeWays: (List<EncoderTry>) -> List<EncoderTry> = { it }

    /** Not named .mp4 until finished, so that a half-made file never shows up in the list. */
    private val unfinished get() = File(dir, "saving.part")

    /** Removes what a save left behind when the app was closed in the middle. Not while a save is running. */
    fun cleanUp() {
        unfinished.delete()
        Gallery.deleteUnfinished(context)
    }

    /** Null if [sizes] fit on the phone, or else what to tell the user. */
    suspend fun spaceProblem(project: EditorSnapshot, sizes: List<Long>, inGallery: Boolean): String? = withContext(Dispatchers.IO) {
        if (sizes.any { it > SizeEstimate.LARGEST_FILE }) return@withContext context.getString(R.string.save_too_large)
        val heard = (project.clips.filter { !it.isFreezeFrame }.map { it.path to it.durationMs } +
            project.pipOverlays.filter { it.isVideo }.map { it.path to it.sourceDurationMs } +
            project.sounds.map { it.path to it.sourceDurationMs }).toMap()
        val missing = SizeEstimate.spaceNeeded(sizes, inGallery, heard.values.sum()) - dir.usableSpace
        if (missing <= 0) null else context.getString(R.string.save_no_space, missing / 1_000_000 + 1)
    }

    /** [onProgress] gets 0..1. Cancelling the coroutine stops at once and removes the file. */
    suspend fun export(
        project: EditorSnapshot, title: String, filters: List<FilterPreset>, profile: ExportProfile, part: SavePart? = null,
        onProgress: (Float) -> Unit
    ): Result<ExportResult> {
        val executor = Executors.newSingleThreadExecutor { Thread(it, "TrinitySave") }
        val files = ProjectFiles(project, filters, context.getString(R.string.engine_background_picture))
        val heard = project.mixClips()
        val hold = pcmCache.hold(heard.map { it.path })
        var finished: File? = null
        isSaving = true
        return try {
            files.missing()?.let { fail(R.string.save_file_missing, it) }
            val pcm = decodedSound(heard, files)
            val mix = heard.filter { it.path in pcm }
            // Without room the sound cannot be made ready, and the video would be silent.
            if (dir.usableSpace < LEAST_SPACE) fail(R.string.save_space_ran_out)
            val way = withContext(executor.asCoroutineDispatcher()) {
                encode(project, filters, files, profile, part, mix, pcm) { onProgress(it * (1f - COPY_SHARE)) }
            }
            val file = freeFile(dir, title)
            if (!unfinished.renameTo(file)) throw IOException(context.getString(R.string.message_export_failed))
            finished = file
            val inGallery = profile.saveCopyToGallery && withContext(Dispatchers.IO) {
                Gallery.addVideo(context, file) { share ->
                    ensureActive()
                    onProgress(1f - COPY_SHARE + COPY_SHARE * share)
                }
            }
            Result.success(ExportResult(file.absolutePath, file.length(), way.plan.durationMs, inGallery, changes(profile, way)))
        } catch (e: CancellationException) {
            finished?.delete()
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            isSaving = false
            hold.close()
            unfinished.delete()
            executor.shutdown()
        }
    }

    private fun fail(text: Int, vararg values: Any): Nothing = throw IOException(context.getString(text, *values))

    /** What the user asked for but did not get, in their words. */
    private fun changes(profile: ExportProfile, way: EncoderTry): List<String> = buildList {
        if (way.shortSide < profile.resolution.shortSide) {
            add(context.getString(R.string.save_changed_size, profile.resolution.label, "${way.shortSide}p"))
        }
        if (way.plan.fps < profile.frameRate) add(context.getString(R.string.save_changed_frames, profile.frameRate, way.plan.fps))
        if (way.codec != profile.videoCodec) add(context.getString(R.string.save_changed_codec))
    }

    /** By media path, without files that have no sound. Fails if one cannot be read, so that no video is silent by surprise. */
    internal suspend fun decodedSound(mix: List<MixClip>, files: ProjectFiles): Map<String, String> = buildMap {
        for (path in mix.map { it.path }.distinct()) {
            when (val sound = pcmCache.sound(path)) {
                is DecodedSound.Ready -> put(path, sound.path)
                DecodedSound.None -> Unit
                is DecodedSound.Failed ->
                    if (sound.isPhoneFull) fail(R.string.save_space_ran_out) else fail(R.string.engine_sound_unreadable, files.name(path))
            }
        }
    }

    /** Tries one way after the other. An encoder can also give up in the middle; then the next one starts again. */
    private suspend fun encode(
        project: EditorSnapshot, filters: List<FilterPreset>, files: ProjectFiles, profile: ExportProfile, part: SavePart?,
        mix: List<MixClip>, pcm: Map<String, String>, onProgress: (Float) -> Unit
    ): EncoderTry {
        val ways = changeWays(EncoderChoice.tries(profile, EncoderChoice.onThisPhone()) { shortSide, fps, step ->
            ExportPlan.of(project, shortSide, fps, step, part)
        })
        var stops = 0
        for (way in ways) {
            coroutineContext.ensureActive()
            val encoder = OpenEncoder.open(way) ?: continue
            try {
                encode(encoder, Scene(project, filters), files, profile, mix, pcm, onProgress)
                return way
            } catch (_: EncoderStopped) {
                if (++stops >= MOST_STOPS) break
            } finally {
                encoder.close()
            }
        }
        fail(R.string.save_no_encoder)
    }

    private suspend fun encode(
        video: OpenEncoder, scene: Scene, files: ProjectFiles, profile: ExportProfile, mix: List<MixClip>, pcm: Map<String, String>,
        onProgress: (Float) -> Unit
    ) {
        val plan = video.way.plan
        var sound: SoundFeed? = null
        var egl: EglCore? = null
        var renderer: FrameRenderer? = null
        var turned: TurnedCanvas? = null
        var mp4: Mp4Writer? = null
        val mixer = SoundMixer()
        try {
            val shift = soundShift ?: SoundDelay.measure { createSoundEncoder(profile) }?.also { soundShift = it }
                // Every AAC encoder is at least one packet late.
                ?: SoundShift.of(SoundShift.PACKET)
            egl = setUp { EglCore() }
            setUp { egl.setWindow(video.input) }
            if (!egl.hasWindow) throw EncoderStopped()
            renderer = setUp { FrameRenderer(context.assets) }
            if (video.way.isTurned) turned = setUp { TurnedCanvas(plan.width, plan.height) }
            unfinished.delete()
            mp4 = Mp4Writer(unfinished, shift, plan, video.way.isTurned) {
                fail(if (dir.usableSpace < 2 * LEAST_SPACE) R.string.save_space_ran_out else R.string.message_export_failed)
            }
            if (mixer.setClips(mix, pcm) > 0) {
                // Android can empty the cache at any time. Otherwise there was no room to open them all.
                val lost = mix.find { !File(pcm.getValue(it.path)).exists() } ?: mix.first()
                fail(R.string.engine_sound_unreadable, files.name(lost.path))
            }
            sound = SoundFeed(createSoundEncoder(profile), mixer, mp4, plan, shift.silence)
            val keeper = RateKeeper(video.way.bitRate)

            for (frame in 0 until plan.videoFrames) {
                coroutineContext.ensureActive()
                if (frame % SPACE_CHECK_FRAMES == 0L && dir.usableSpace < LEAST_SPACE) fail(R.string.save_space_ran_out)
                draw(renderer, turned, scene, files, plan, frame)
                if (!egl.swap(plan.frameNs(frame))) throw EncoderStopped()
                video.run { mp4.drain(it, Mp4Writer.VIDEO, untilEnd = false) }
                keeper.next(mp4.videoBytes, mp4.videoUntilUs)?.let(video::askBitRate)
                sound.feed(plan.soundUntil(frame))
                onProgress((frame + 1f) / plan.videoFrames)
            }
            video.run { it.signalEndOfInputStream() }
            sound.end()
            video.run { mp4.drain(it, Mp4Writer.VIDEO, untilEnd = true) }
            mp4.finish()
        } finally {
            mixer.close()
            runCatching { turned?.close() }
            runCatching { renderer?.close() }
            runCatching { egl?.close() }
            runCatching { sound?.close() }
            runCatching { mp4?.close() }
        }
    }

    /** With another encoder, size or way of drawing the same step may work. */
    private inline fun <T> setUp(make: () -> T): T = try {
        make()
    } catch (_: RuntimeException) {
        throw EncoderStopped()
    }

    /** Draws one picture. While the editor is open too, a phone can run out of video decoders for a moment. */
    private suspend fun draw(renderer: FrameRenderer, turned: TurnedCanvas?, scene: Scene, files: ProjectFiles, plan: ExportPlan, frame: Long) {
        val until = SystemClock.elapsedRealtime() + DRAW_PATIENCE_MS
        var tries = 0
        while (true) {
            coroutineContext.ensureActive()
            fun paint() = renderer.draw(scene, plan.frameMs(frame), plan.width, plan.height, FRAME_WAIT_MS)
            val isComplete = if (turned == null) paint() else turned.draw { paint() }
            val isBroken = renderer.retryBroken()
            val unread = renderer.retryUnread()
            if (isComplete && !isBroken && unread == null) return
            tries++
            if (unread != null && tries >= DRAW_TRIES) fail(R.string.engine_picture_unreadable, files.name(unread))
            if (if (isBroken) SystemClock.elapsedRealtime() > until else tries >= DRAW_TRIES) {
                fail(R.string.save_video_unreadable, plan.frameMs(frame).toLong() / 1000)
            }
            if (isBroken || unread != null) delay(300)
        }
    }

    private fun createSoundEncoder(profile: ExportProfile): MediaCodec {
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, SoundMixer.SAMPLE_RATE, SoundMixer.CHANNELS)
        format.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
        format.setInteger(MediaFormat.KEY_BIT_RATE, SizeEstimate.soundBitRate(profile))
        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        try {
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        } catch (e: Exception) {
            encoder.release()
            throw e
        }
        return encoder
    }

    companion object {
        /** While this is true the preview leaves video decoders to the save. */
        @Volatile
        internal var isSaving = false
            private set

        private const val FRAME_WAIT_MS = 5_000L
        private const val DRAW_TRIES = 3
        private const val DRAW_PATIENCE_MS = 20_000L
        private const val MOST_STOPS = 4
        private const val SPACE_CHECK_FRAMES = 60L
        /** With less free space than this, saving stops before the phone is full. */
        private const val LEAST_SPACE = 20_000_000L
        /** Part of the progress that copying to the gallery gets. */
        private const val COPY_SHARE = 0.03f
    }
}

/** The video encoder gave up or did not make what was asked. Another one may do better. */
private class EncoderStopped : IOException()

/** A video encoder that has started and waits for pictures. */
private class OpenEncoder private constructor(val way: EncoderTry, private val codec: MediaCodec, val input: Surface) : AutoCloseable {
    /** Errors of the encoder end this way to save, but not the whole save. */
    fun run(use: (MediaCodec) -> Unit) = try {
        use(codec)
    } catch (_: IllegalStateException) {
        throw EncoderStopped()
    }

    fun askBitRate(bitRate: Int) {
        val allowed = bitRate.coerceIn(way.encoder.bitRates)
        runCatching { codec.setParameters(Bundle().apply { putInt(MediaCodec.PARAMETER_KEY_VIDEO_BITRATE, allowed) }) }
    }

    override fun close() {
        runCatching { codec.release() }
        runCatching { input.release() }
    }

    companion object {
        fun open(way: EncoderTry): OpenEncoder? {
            var codec: MediaCodec? = null
            var input: Surface? = null
            return try {
                codec = MediaCodec.createByCodecName(way.encoder.name)
                codec.configure(EncoderChoice.format(way), null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                input = codec.createInputSurface()
                codec.start()
                OpenEncoder(way, codec, input)
            } catch (_: Exception) {
                input?.release()
                codec?.release()
                null
            }
        }
    }
}

/** Sends the mix to the sound encoder, after [silence] samples that the writer cuts off again. */
private class SoundFeed(
    private val encoder: MediaCodec, private val mixer: SoundMixer, private val mp4: Mp4Writer, private val plan: ExportPlan, private val silence: Int
) : AutoCloseable {
    /** Samples sent, with the silence. */
    private var sent = 0L

    init {
        encoder.start()
    }

    /** Sends all sound up to [until], counted from the start of the file. */
    suspend fun feed(until: Long) {
        while (sent < silence + until) {
            val buffer = nextBuffer() ?: continue
            val (index, room) = buffer
            // Never across the start of the mix, so that a block is all silence or all mix.
            val end = if (sent < silence) silence.toLong() else silence + until
            val frames = minOf(end - sent, BLOCK.toLong(), room.remaining() / BYTES_PER_FRAME.toLong()).toInt()
            val samples = ShortArray(frames * SoundMixer.CHANNELS)
            val at = sent - silence
            if (at in 0 until plan.soundFrames) mixer.render(plan.soundStart + at, samples, frames)
            room.asShortBuffer().put(samples)
            encoder.queueInputBuffer(index, 0, frames * BYTES_PER_FRAME, sent * 1_000_000 / SoundMixer.SAMPLE_RATE, 0)
            sent += frames
        }
    }

    /** Some encoders keep the last packets for themselves, so silence pushes the end of the sound out. */
    suspend fun end() {
        feed(plan.soundFrames)
        feed(plan.soundFrames + PUSH)
        while (true) {
            val (index, _) = nextBuffer() ?: continue
            encoder.queueInputBuffer(index, 0, 0, sent * 1_000_000 / SoundMixer.SAMPLE_RATE, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            break
        }
        mp4.drain(encoder, Mp4Writer.SOUND, untilEnd = true)
    }

    private suspend fun nextBuffer(): Pair<Int, ByteBuffer>? {
        coroutineContext.ensureActive()
        val index = encoder.dequeueInputBuffer(10_000)
        mp4.drain(encoder, Mp4Writer.SOUND, untilEnd = false)
        return if (index < 0) null else index to encoder.getInputBuffer(index)!!.order(ByteOrder.nativeOrder())
    }

    override fun close() = encoder.release()

    private companion object {
        const val BLOCK = 1024
        const val PUSH = 4096L
        const val BYTES_PER_FRAME = SoundMixer.CHANNELS * 2
    }
}

/**
 * Collects encoded picture and sound, and writes them once both formats are known. Sound is written
 * earlier by [shift], which makes up for the delay that encoding adds. [onFull] is called when the file
 * cannot grow any more.
 */
private class Mp4Writer(
    file: File, shift: SoundShift, private val plan: ExportPlan, private val isTurned: Boolean, private val onFull: () -> Nothing
) : AutoCloseable {
    private class Sample(val track: Int, val data: ByteBuffer, val info: MediaCodec.BufferInfo)

    private val muxer = MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    private val tracks = arrayOf<Int?>(null, null)
    private val waiting = mutableListOf<Sample>()
    private val info = MediaCodec.BufferInfo()
    private val earlierUs = shift.earlier * 1_000_000L / SoundMixer.SAMPLE_RATE
    private val soundEndUs = plan.durationMs * 1000
    private var started = false

    /** Bytes of picture so far, and the time they last for. */
    var videoBytes = 0L
        private set
    var videoUntilUs = 0L
        private set

    init {
        if (isTurned) muxer.setOrientationHint(90)
    }

    fun drain(encoder: MediaCodec, kind: Int, untilEnd: Boolean) {
        var idle = 0
        while (true) {
            val index = encoder.dequeueOutputBuffer(info, if (untilEnd) 10_000 else 0)
            if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                val format = encoder.outputFormat
                if (kind == VIDEO && !hasRightSize(format)) throw EncoderStopped()
                tracks[kind] = muxer.addTrack(format)
                startWhenReady()
            } else if (index < 0) {
                if (!untilEnd) return
                if (++idle > 1000) throw EncoderStopped()
            } else {
                idle = 0
                val isSetup = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                if (info.size > 0 && !isSetup) write(kind, encoder.getOutputBuffer(index)!!)
                encoder.releaseOutputBuffer(index, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
            }
        }
    }

    /** An encoder that was asked for a size it does not list may quietly make another one. */
    private fun hasRightSize(format: MediaFormat): Boolean {
        val width = if (isTurned) plan.height else plan.width
        val height = if (isTurned) plan.width else plan.height
        fun size(key: String) = if (format.containsKey(key)) format.getInteger(key) else null
        // Some give the size rounded up to whole blocks of 16.
        return abs((size(MediaFormat.KEY_WIDTH) ?: width) - width) < 16 && abs((size(MediaFormat.KEY_HEIGHT) ?: height) - height) < 16
    }

    private fun write(kind: Int, data: ByteBuffer) {
        if (kind == SOUND) {
            val at = info.presentationTimeUs - earlierUs
            // Packets from before the start hold only the encoder's run-up, those after the end only silence.
            if (at < -PACKET_US / 2 || at >= soundEndUs) return
            info.presentationTimeUs = at.coerceAtLeast(0)
        } else {
            videoBytes += info.size
            videoUntilUs = maxOf(videoUntilUs, info.presentationTimeUs + 1_000_000L / plan.fps)
        }
        data.position(info.offset).limit(info.offset + info.size)
        if (started) {
            writeSample(tracks[kind]!!, data, info)
            return
        }
        val copy = ByteBuffer.allocateDirect(info.size).put(data)
        copy.flip()
        waiting += Sample(kind, copy, MediaCodec.BufferInfo().apply { set(0, info.size, info.presentationTimeUs, info.flags) })
    }

    private fun writeSample(track: Int, data: ByteBuffer, info: MediaCodec.BufferInfo) = try {
        // The end mark belongs to the encoder; the file ends with finish().
        info.flags = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM.inv()
        muxer.writeSampleData(track, data, info)
    } catch (_: IllegalStateException) {
        onFull()
    }

    private fun startWhenReady() {
        if (tracks.any { it == null }) return
        muxer.start()
        started = true
        waiting.forEach { writeSample(tracks[it.track]!!, it.data, it.info) }
        waiting.clear()
    }

    fun finish() {
        if (!started) throw EncoderStopped()
        started = false
        try {
            muxer.stop()
        } catch (_: IllegalStateException) {
            onFull()
        }
    }

    override fun close() = muxer.release()

    companion object {
        const val VIDEO = 0
        const val SOUND = 1
        const val PACKET_US = SoundShift.PACKET * 1_000_000L / SoundMixer.SAMPLE_RATE
    }
}
