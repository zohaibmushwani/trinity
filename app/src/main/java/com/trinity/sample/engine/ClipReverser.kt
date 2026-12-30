package com.trinity.sample.engine

import android.app.ActivityManager
import android.content.Context
import android.media.MediaExtractor
import android.opengl.GLES20
import android.os.Handler
import android.os.HandlerThread
import com.trinity.sample.data.model.Framing
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.domain.engine.ReversePlan
import com.trinity.sample.domain.engine.ReversedSound
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import java.util.concurrent.Executors
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Writes the part of a clip that plays to a new file, picture and sound from the end to the start. */
class ClipReverser(private val context: Context, private val pcmCache: PcmCache) {
    class NoSpaceException(val neededBytes: Long) : IOException("Not enough free space")

    /** [onProgress] gets 0..1. Cancelling the coroutine stops it and leaves no file. The same part is only turned once. */
    suspend fun reverse(clip: MediaClip, onProgress: (Float) -> Unit): Result<File> {
        val source = File(clip.path)
        val fromMs = clip.safeTrimStartMs
        val lengthMs = clip.safeTrimEndMs - fromMs
        val about = "${clip.path}|${source.length()}|${source.lastModified()}|$fromMs|$lengthMs"
        val dir = MediaUtils.mediaDir(context)
        val done = File(dir, "reversed_${UUID.nameUUIDFromBytes(about.toByteArray())}.mp4")
        if (done.length() > 0) {
            // Files that are not used for a day are deleted, counted from now.
            done.setLastModified(System.currentTimeMillis())
            return Result.success(done)
        }
        val part = File(dir, "${done.name}.part")
        val executor = Executors.newSingleThreadExecutor { Thread(it, "TrinityReverse") }
        return try {
            if (!source.exists()) throw IOException("This file is missing: ${source.name}")
            val bitRate = bitRate(clip, source.length())
            val needed = (bitRate + SOUND_BIT_RATE) / 8L * lengthMs / 1000 * 5 / 4 + SPARE_BYTES +
                // All of the sound is decoded, also when only a part is turned.
                pcmCache.spaceNeeded(clip.path, clip.durationMs)
            if (dir.usableSpace < needed) throw NoSpaceException(needed)
            pcmCache.hold(listOf(clip.path)).use {
                val pcm = when (val read = pcmCache.sound(clip.path)) {
                    is DecodedSound.Ready -> read.path
                    DecodedSound.None -> null
                    // The file is used again next time, so it must not be made without its sound.
                    is DecodedSound.Failed -> throw if (read.isPhoneFull) NoSpaceException(needed) else IOException("The sound could not be read")
                }
                withContext(executor.asCoroutineDispatcher()) {
                    val sound = CodedSound.of(lengthMs * SoundMixer.FRAMES_PER_MS, backwards(pcm, fromMs, lengthMs))
                    write(clip, fromMs * 1000, (fromMs + lengthMs) * 1000, bitRate, sound, part, onProgress)
                }
            }
            if (!part.renameTo(done)) throw IOException("Could not store the video")
            Result.success(done)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            part.delete()
            executor.shutdown()
        }
    }

    /** A little better than the source, because it is coded a second time. */
    private fun bitRate(clip: MediaClip, bytes: Long): Int {
        val source = bytes * 8000 / clip.durationMs.coerceAtLeast(1)
        return maxOf(source * 5 / 4, clip.width.toLong() * clip.height * 4).coerceIn(2_000_000, 80_000_000).toInt()
    }

    /** Reads decoded sound from its end. Where there is none it is silent, so the file always has a sound track. */
    private fun backwards(pcm: String?, fromMs: Long, lengthMs: Long): (Long, Int) -> ShortArray {
        if (pcm == null) return { _, count -> ShortArray(count * SoundMixer.CHANNELS) }
        val order = ReversedSound(fromMs * SoundMixer.FRAMES_PER_MS, lengthMs * SoundMixer.FRAMES_PER_MS, SoundMixer.CHANNELS)
        return { at, count ->
            val samples = ShortArray(count * SoundMixer.CHANNELS)
            val bytes = ByteArray(samples.size * 2)
            RandomAccessFile(pcm, "r").use { file ->
                val start = order.sourceOf(at, count) * SoundMixer.CHANNELS * 2
                if (start < file.length()) {
                    file.seek(start)
                    file.readFully(bytes, 0, minOf(bytes.size.toLong(), file.length() - start).toInt())
                }
            }
            ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples)
            order.turn(samples)
            samples
        }
    }

    private suspend fun write(clip: MediaClip, fromUs: Long, untilUs: Long, bitRate: Int, sound: CodedSound, out: File, onProgress: (Float) -> Unit) {
        val (times, keys) = pictures(clip.path, fromUs, untilUs)
        val memory = ActivityManager.MemoryInfo().also { context.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }.totalMem
        val plan = ReversePlan.of(times, keys, fromUs, untilUs, ReversePlan.atOnce(clip.width, clip.height, memory))
        if (plan.count == 0) throw IOException("There are no pictures in this part")
        val fps = (plan.count * 1_000_000L / (untilUs - fromUs)).toInt().coerceIn(1, 60)
        val encoder = PictureEncoder.create(clip.displayWidth, clip.displayHeight, fps, bitRate)
        val callbacks = HandlerThread("TrinityReverseFrames").apply { start() }
        var egl: EglCore? = null
        var canvas: Canvas? = null
        var video: VideoSource? = null
        var mp4: SmallMp4? = null
        try {
            val input = encoder.codec.createInputSurface()
            encoder.codec.start()
            egl = EglCore().apply { setWindow(input) }
            check(egl.hasWindow) { "Could not draw to the video encoder" }
            val drawing = Canvas(encoder.width, encoder.height).also { canvas = it }
            val source = VideoSource(clip.path, Handler(callbacks.looper)).also { video = it }
            val file = SmallMp4(out, sound).also { mp4 = it }
            var steps = 0
            fun step() = onProgress(++steps / (2f * plan.count))
            for (piece in plan.pieces) {
                // Forwards into memory, and then backwards into the file.
                for (i in piece.indices.reversed()) {
                    coroutineContext.ensureActive()
                    val isThere = (1..TRIES).any { source.show(piece[i].sourceUs, FRAME_WAIT_MS) && source.isCurrent }
                    if (!isThere) throw IOException("The video could not be read at ${piece[i].sourceUs / 1_000_000} s")
                    drawing.keep(i, source)
                    step()
                }
                piece.forEachIndexed { i, picture ->
                    coroutineContext.ensureActive()
                    drawing.show(i)
                    if (!egl.swap(picture.atUs * 1000)) throw IOException("The video encoder stopped")
                    file.drain(encoder.codec, untilEnd = false)
                    step()
                }
            }
            encoder.codec.signalEndOfInputStream()
            file.drain(encoder.codec, untilEnd = true)
            file.finish()
        } finally {
            runCatching { video?.close() }
            runCatching { canvas?.close() }
            runCatching { egl?.close() }
            runCatching { encoder.codec.release() }
            runCatching { mp4?.close() }
            callbacks.quitSafely()
        }
    }

    /** Times of the pictures around the part, and which of them are key pictures. */
    private suspend fun pictures(path: String, fromUs: Long, untilUs: Long): Pair<List<Long>, Set<Long>> {
        val times = mutableListOf<Long>()
        val keys = mutableSetOf<Long>()
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(path)
            extractor.selectTrack(extractor.findVideo() ?: throw IOException("No video in $path"))
            extractor.seekTo(fromUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            // Pictures are stored in the order of decoding, which is a little different from the order of showing.
            // The first ones of a file that was cut without coding it again can be before 0.
            while (extractor.sampleTrackIndex >= 0 && extractor.sampleTime <= untilUs + ORDER_ROOM_US) {
                coroutineContext.ensureActive()
                times += extractor.sampleTime
                if (extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) keys += extractor.sampleTime
                if (!extractor.advance()) break
            }
        } finally {
            extractor.release()
        }
        return times to keys
    }

    /** Keeps pictures of a video as textures, upright, and draws them again. Drawn with the compositor, like every picture. */
    private class Canvas(private val width: Int, private val height: Int) : AutoCloseable {
        private val compositor = NativeEngine.compositorCreate()
        private val numbers = FloatArray(Layer.STRIDE)
        private val textures = mutableListOf<Int>()
        private val framebuffer = IntArray(1)
        // What was drawn starts with its lowest row, and pictures are read from the top.
        private val kept = Layer(isMain = true, uv = FramingMath.frame(width.toFloat(), height.toFloat(), Framing(mirrorY = true)).uv)

        init {
            NativeEngine.compositorInit(compositor, true)?.let { error(it) }
            GLES20.glGenFramebuffers(1, framebuffer, 0)
        }

        fun keep(index: Int, source: VideoSource) {
            while (textures.size <= index) textures += newTexture()
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer[0])
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, textures[index], 0)
            draw(Layer(isMain = true), source.textureId, source.matrix, source.transfer)
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        }

        fun show(index: Int) = draw(kept, textures[index], null)

        private fun draw(layer: Layer, texture: Int, matrix: FloatArray?, transfer: Int = 0) {
            layer.pack(numbers, 0, texture, matrix, 0, width.toFloat(), height.toFloat(), transfer = transfer)
            NativeEngine.compositorDraw(compositor, numbers, 1, width, height)
        }

        private fun newTexture(): Int {
            val id = IntArray(1)
            GLES20.glGenTextures(1, id, 0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id[0])
            for (name in intArrayOf(GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_TEXTURE_MAG_FILTER)) {
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, name, GLES20.GL_LINEAR)
            }
            for (name in intArrayOf(GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_TEXTURE_WRAP_T)) {
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, name, GLES20.GL_CLAMP_TO_EDGE)
            }
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
            if (GLES20.glGetError() != GLES20.GL_NO_ERROR) throw IOException("There is not enough memory for this video")
            return id[0]
        }

        /** The textures go with the OpenGL context. */
        override fun close() = NativeEngine.compositorDestroy(compositor)
    }

    private companion object {
        const val SOUND_BIT_RATE = 192_000
        const val SPARE_BYTES = 50L * 1024 * 1024
        const val FRAME_WAIT_MS = 5_000L
        const val TRIES = 3
        const val ORDER_ROOM_US = 1_000_000L
    }
}
