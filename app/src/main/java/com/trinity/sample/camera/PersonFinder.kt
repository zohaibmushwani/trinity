package com.trinity.sample.camera

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.ByteBufferExtractor
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.imagesegmenter.ImageSegmenter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt

/** Tells people from what is behind them in a small picture. Used from one thread only; may take its time. */
internal interface PersonFinder : AutoCloseable {
    /**
     * Looks at [picture], RGBA, [SIDE] pixels wide and high with the top row first, and writes for each pixel into [mask] how
     * surely it is a person, 0..255.
     */
    fun find(picture: ByteBuffer, timeNs: Long, mask: ByteBuffer)

    companion object {
        const val SIDE = BackdropShaders.SIDE
        const val PIXELS = SIDE * SIDE
    }
}

/** MediaPipe's selfie segmenter. It works on the phone alone, with the model that comes with the app. */
internal class MediaPipePersonFinder(context: Context) : PersonFinder {
    private val segmenter: ImageSegmenter
    private val bitmap = Bitmap.createBitmap(PersonFinder.SIDE, PersonFinder.SIDE, Bitmap.Config.ARGB_8888)
    private val sure = FloatArray(PersonFinder.PIXELS)
    private val bytes = ByteArray(PersonFinder.PIXELS)
    private var lastMs = 0L

    init {
        val read = context.assets.open(MODEL).use { it.readBytes() }
        // Read into memory, so that it does not matter whether the packed app keeps it compressed.
        val model = ByteBuffer.allocateDirect(read.size).order(ByteOrder.nativeOrder()).put(read)
        model.rewind()
        segmenter = ImageSegmenter.createFromOptions(
            context,
            ImageSegmenter.ImageSegmenterOptions.builder()
                .setBaseOptions(BaseOptions.builder().setModelAssetBuffer(model).build())
                .setRunningMode(RunningMode.VIDEO)
                .setOutputConfidenceMasks(true)
                .setOutputCategoryMask(false)
                .build()
        )
    }

    override fun find(picture: ByteBuffer, timeNs: Long, mask: ByteBuffer) {
        picture.rewind()
        bitmap.copyPixelsFromBuffer(picture)
        // The finder wants the time to go up, whatever the camera's clock does.
        lastMs = maxOf(lastMs + 1, timeNs / 1_000_000)
        val image = segmenter.segmentForVideo(BitmapImageBuilder(bitmap).build(), lastMs).confidenceMasks().get().last()
        check(image.width == PersonFinder.SIDE && image.height == PersonFinder.SIDE) { "The mask is ${image.width} x ${image.height}" }
        val floats = ByteBufferExtractor.extract(image).order(ByteOrder.nativeOrder())
        floats.rewind()
        floats.asFloatBuffer().get(sure)
        for (i in sure.indices) bytes[i] = (sure[i] * 255f).roundToInt().coerceIn(0, 255).toByte()
        mask.rewind()
        mask.put(bytes).rewind()
        image.close()
    }

    override fun close() = segmenter.close()

    private companion object {
        const val MODEL = "people/selfie_segmenter.tflite"
    }
}

/**
 * Runs a [PersonFinder] on a thread of its own, one search at a time. [picture], [mask] and [share] belong to the camera's
 * thread while the search [isIdle] or [isDone], and to the finder otherwise.
 */
internal class PersonSearch(private val makeFinder: () -> PersonFinder) : AutoCloseable {
    val picture: ByteBuffer = ByteBuffer.allocateDirect(PersonFinder.PIXELS * 4).order(ByteOrder.nativeOrder())
    val mask: ByteBuffer = ByteBuffer.allocateDirect(PersonFinder.PIXELS).order(ByteOrder.nativeOrder())
    /** How much of the picture is a person, 0..1. */
    var share = 0f
        private set

    val isIdle: Boolean get() = state.get() == IDLE
    val isDone: Boolean get() = state.get() == DONE
    /** The finder does not work on this phone. */
    val isBroken: Boolean get() = state.get() == BROKEN

    private val state = AtomicInteger(LOADING)
    private val lock = Object()
    @Volatile private var isClosed = false
    /** When [picture] was taken. */
    var timeNs = 0L
        private set

    init {
        Thread(::run, "People").start()
    }

    /** Looks for people in [picture], which was taken at [timeNs]. */
    fun start(timeNs: Long) {
        this.timeNs = timeNs
        move(WANTED)
    }

    /** What was found has been read. */
    fun release() = move(IDLE)

    /** Does not wait: the thread ends after the search it is in. */
    override fun close() {
        isClosed = true
        synchronized(lock) { lock.notifyAll() }
    }

    private fun move(to: Int) {
        state.set(to)
        if (to == WANTED) synchronized(lock) { lock.notifyAll() }
    }

    private fun run() {
        var finder: PersonFinder? = null
        try {
            finder = makeFinder()
            move(IDLE)
            while (true) {
                synchronized(lock) { while (state.get() != WANTED && !isClosed) lock.wait() }
                if (isClosed) break
                finder.find(picture, timeNs, mask)
                var count = 0
                for (i in 0 until PersonFinder.PIXELS) if (mask.get(i) < 0) count++
                share = count / PersonFinder.PIXELS.toFloat()
                move(DONE)
            }
        } catch (e: Throwable) {
            // A missing library is an Error, not an Exception. The camera goes on without.
            Log.w("Backdrop", "People cannot be found on this phone", e)
            move(BROKEN)
        } finally {
            runCatching { finder?.close() }
        }
    }

    private companion object {
        const val LOADING = 0
        const val IDLE = 1
        const val WANTED = 2
        const val DONE = 3
        const val BROKEN = 4
    }
}
