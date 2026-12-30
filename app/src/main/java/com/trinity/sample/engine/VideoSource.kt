package com.trinity.sample.engine

import android.graphics.SurfaceTexture
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.os.Build
import android.os.Handler
import android.os.SystemClock
import android.view.Surface
import java.io.IOException
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit

/**
 * Decodes one video file to an OpenGL texture and finds the picture for any moment in it.
 * Create and use it on the OpenGL thread. [callbacks] must belong to another thread.
 */
internal class VideoSource(path: String, callbacks: Handler) : AutoCloseable {
    private class Frame(val index: Int, val timeUs: Long)

    private val extractor = MediaExtractor()
    private val texture: SurfaceTexture
    private val surface: Surface
    private val codec: MediaCodec
    private val arrived = Semaphore(0)
    private val info = MediaCodec.BufferInfo()

    val textureId: Int
    val matrix = FloatArray(16)

    /** Newest decoded picture that is not later than the target, and the one after it. */
    private var candidate: Frame? = null
    private var next: Frame? = null
    private var inputDone = false
    private var outputDone = false
    private var targetUs = -1L
    private var hasPicture = false
    private var isStale = false

    /** False while the texture still holds an older picture than the one last asked for. */
    var isCurrent = false
        private set
    private var wasFed = false

    /** How the pictures keep their light: 0 as screens do, [HLG] or [PQ]. The C++ compositor turns these into ordinary ones. */
    var transfer = 0
        private set

    init {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        textureId = ids[0]
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
        for (name in intArrayOf(GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_TEXTURE_MAG_FILTER)) {
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, name, GLES20.GL_LINEAR)
        }
        for (name in intArrayOf(GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_TEXTURE_WRAP_T)) {
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, name, GLES20.GL_CLAMP_TO_EDGE)
        }
        texture = SurfaceTexture(textureId)
        texture.setOnFrameAvailableListener({ arrived.release() }, callbacks)
        surface = Surface(texture)
        try {
            extractor.setDataSource(path)
            val track = extractor.findVideo() ?: throw IOException("No video in $path")
            extractor.selectTrack(track)
            val format = extractor.getTrackFormat(track)
            transfer = transferOf(format)
            // Some decoders turn HDR into ordinary pictures themselves, and know best what their screen shows.
            if (transfer != 0 && Build.VERSION.SDK_INT >= 31) {
                format.setInteger(MediaFormat.KEY_COLOR_TRANSFER_REQUEST, MediaFormat.COLOR_TRANSFER_SDR_VIDEO)
            }
            codec = Decoders.open(format, surface)
            if (transfer != 0 && Decoders.makesOrdinary(codec)) transfer = 0
        } catch (e: Exception) {
            releaseTexture()
            throw e
        }
    }

    /**
     * Puts the picture for [timeUs] in the texture, waiting at most [waitMs]. If the decoder is
     * too slow, the older picture stays and [isCurrent] is false, so the caller can ask again.
     * Returns false while there is no picture at all.
     */
    fun show(timeUs: Long, waitMs: Long): Boolean {
        val goesBack = timeUs < targetUs
        val jumpsAhead = timeUs > maxOf(targetUs, 0L) + JUMP_US
        if (goesBack || jumpsAhead) seek(timeUs)
        targetUs = timeUs
        var reached = false
        var isLost = false

        val deadline = SystemClock.elapsedRealtime() + waitMs
        // Saving can wait long, so a busy phone does not make it fail. Playing keeps the short wait.
        val patienceMs = maxOf(FRAME_WAIT_MS, waitMs)
        var waitingSince = SystemClock.elapsedRealtime()
        while (true) {
            val frame = next ?: decode().also { next = it }
            if (frame != null) {
                val isLater = frame.timeUs > timeUs
                if (isLater && (candidate != null || (hasPicture && !isStale))) {
                    reached = true
                    break
                }
                // Before the first picture of the file, show that first picture.
                candidate?.let { codec.releaseOutputBuffer(it.index, false) }
                candidate = frame
                next = null
                if (isLater) {
                    reached = true
                    break
                }
                waitingSince = SystemClock.elapsedRealtime()
                continue
            }
            val now = SystemClock.elapsedRealtime()
            if (outputDone || now >= deadline) break
            // Some decoders stop until every picture is handed back, so do not hold one long.
            if (candidate != null && now - waitingSince > HOLD_MS && !display(patienceMs)) isLost = true
        }
        val isShown = display(patienceMs) && !isLost
        isCurrent = isShown && !isStale && (reached || outputDone)
        // The decoder has moved past a picture that got lost, so the next call must go back for it.
        if (!isShown) targetUs = Long.MAX_VALUE
        return hasPicture
    }

    /** Returns false if the picture got lost on its way to the texture. */
    private fun display(patienceMs: Long): Boolean {
        val frame = candidate ?: return true
        candidate = null
        arrived.drainPermits()
        codec.releaseOutputBuffer(frame.index, true)
        if (!arrived.tryAcquire(patienceMs, TimeUnit.MILLISECONDS)) return false
        texture.updateTexImage()
        texture.getTransformMatrix(matrix)
        hasPicture = true
        isStale = false
        return true
    }

    private fun decode(): Frame? {
        if (outputDone) return null
        while (!inputDone) {
            val fed = codec.feed(extractor, 0)
            if (fed == Fed.NO_ROOM) break
            wasFed = true
            inputDone = fed == Fed.ENDED
        }
        val index = codec.dequeueOutputBuffer(info, 4_000)
        if (index < 0) return null
        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
        if (info.size > 0) return Frame(index, info.presentationTimeUs)
        codec.releaseOutputBuffer(index, false)
        return null
    }

    private fun seek(timeUs: Long) {
        // A flush right after start would also throw away the decoder's setup data.
        if (wasFed) codec.flush()
        candidate = null
        next = null
        inputDone = false
        outputDone = false
        // The old picture stays on screen, but it no longer is the one before the target.
        isStale = true
        extractor.seekTo(timeUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
    }

    private fun releaseTexture() {
        surface.release()
        texture.release()
        GLES20.glDeleteTextures(1, intArrayOf(textureId), 0)
        extractor.release()
    }

    override fun close() {
        codec.release()
        releaseTexture()
    }

    companion object {
        const val HLG = 1
        const val PQ = 2

        fun transferOf(format: MediaFormat): Int =
            when (if (format.containsKey(MediaFormat.KEY_COLOR_TRANSFER)) format.getInteger(MediaFormat.KEY_COLOR_TRANSFER) else 0) {
                MediaFormat.COLOR_TRANSFER_HLG -> HLG
                MediaFormat.COLOR_TRANSFER_ST2084 -> PQ
                else -> 0
            }

        /** Beyond this it is faster to jump to a key frame than to decode everything between. */
        private const val JUMP_US = 1_500_000L
        private const val HOLD_MS = 40L
        private const val FRAME_WAIT_MS = 500L
    }
}
