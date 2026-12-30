package com.trinity.sample.camera

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicInteger

/** Finds the points of faces in a small picture. Used from one thread only; may take its time. */
internal interface FaceFinder : AutoCloseable {
    /** Looks at [picture], RGBA with the top row first, and fills the count and the points of [found], whose time is set. */
    fun find(picture: ByteBuffer, width: Int, height: Int, found: FoundFaces)
}

/** MediaPipe's face landmarker. It works on the phone alone, with the model that comes with the app. */
internal class MediaPipeFinder(context: Context) : FaceFinder {
    private val landmarker: FaceLandmarker
    private var bitmap: Bitmap? = null
    private var lastMs = 0L

    init {
        val bytes = context.assets.open(MODEL).use { it.readBytes() }
        // Read into memory, so that it does not matter whether the packed app keeps it compressed.
        val model = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).put(bytes)
        model.rewind()
        landmarker = FaceLandmarker.createFromOptions(
            context,
            FaceLandmarker.FaceLandmarkerOptions.builder()
                .setBaseOptions(BaseOptions.builder().setModelAssetBuffer(model).build())
                .setRunningMode(RunningMode.VIDEO)
                .setNumFaces(FoundFaces.MAX)
                .build()
        )
    }

    override fun find(picture: ByteBuffer, width: Int, height: Int, found: FoundFaces) {
        val image = bitmap?.takeIf { it.width == width && it.height == height }
            ?: Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap = it }
        picture.rewind()
        image.copyPixelsFromBuffer(picture)
        // The finder wants the time to go up, whatever the camera's clock does.
        lastMs = maxOf(lastMs + 1, found.timeNs / 1_000_000)
        val faces = landmarker.detectForVideo(BitmapImageBuilder(image).build(), lastMs).faceLandmarks()
        val ratio = height / width.toFloat()
        found.count = minOf(faces.size, FoundFaces.MAX)
        for (f in 0 until found.count) {
            val face = faces[f]
            val points = found.points[f]
            for (i in 0 until FaceMap.COUNT) {
                val point = face[FaceMap.finderPoints[i]]
                points[i * 3] = point.x()
                points[i * 3 + 1] = point.y() * ratio
                points[i * 3 + 2] = point.z()
            }
        }
    }

    override fun close() = landmarker.close()

    private companion object {
        const val MODEL = "faces/face_landmarker.task"
    }
}

/**
 * Runs a [FaceFinder] on a thread of its own, one search at a time. [picture] and [found] belong to the camera's thread
 * while the search [isIdle] or [isDone], and to the finder otherwise.
 */
internal class FaceSearch(private val makeFinder: () -> FaceFinder) : AutoCloseable {
    var picture: ByteBuffer = ByteBuffer.allocateDirect(0)
        private set
    val found = FoundFaces()

    val isIdle: Boolean get() = state.get() == IDLE
    val isDone: Boolean get() = state.get() == DONE
    /** The finder does not work on this phone. */
    val isBroken: Boolean get() = state.get() == BROKEN

    private val state = AtomicInteger(LOADING)
    private val lock = Object()
    @Volatile private var isClosed = false
    private var width = 0
    private var height = 0
    private val colorSum = FloatArray(3)
    private var colorCount = 0
    private val thread = Thread(::run, "Faces").apply { start() }

    /** Makes room for a picture. Only while the search is idle. */
    fun setSize(width: Int, height: Int) {
        if (width == this.width && height == this.height) return
        this.width = width
        this.height = height
        picture = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder())
    }

    /** Looks for faces in [picture], which was taken at [timeNs]. */
    fun start(timeNs: Long) {
        found.timeNs = timeNs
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
        var finder: FaceFinder? = null
        try {
            finder = makeFinder()
            move(IDLE)
            while (true) {
                synchronized(lock) { while (state.get() != WANTED && !isClosed) lock.wait() }
                if (isClosed) break
                finder.find(picture, width, height, found)
                look()
                move(DONE)
            }
        } catch (e: Throwable) {
            // A missing library is an Error, not an Exception. The camera goes on without faces.
            Log.w("Faces", "Faces cannot be found on this phone", e)
            move(BROKEN)
        } finally {
            runCatching { finder?.close() }
        }
    }

    /** Reads the colours of each skin and its lips and the light of the room from the picture. */
    private fun look() {
        var sum = 0
        for (row in 0 until 12) for (column in 0 until 8) {
            val at = ((row * 2 + 1) * height / 24 * width + (column * 2 + 1) * width / 16) * 4
            sum += channel(at) * 2 + channel(at + 1) * 5 + channel(at + 2)
        }
        found.light = sum / (96 * 8 * 255f)
        for (f in 0 until found.count) {
            val points = found.points[f]
            for (i in SKIN_POINTS) addColor(points[i * 3], points[i * 3 + 1])
            takeColor(found.colors[f], 0)
            // The middle of both lips, not their corners.
            for (i in LIP_POINTS) {
                val outer = (FaceMap.outerLips.first + i) * 3
                val inner = (FaceMap.innerLips.first + i) * 3
                addColor((points[outer] + points[inner]) / 2, (points[outer + 1] + points[inner + 1]) / 2)
            }
            takeColor(found.colors[f], 3)
        }
    }

    private fun addColor(atX: Float, atY: Float) {
        val x = (atX * width).toInt()
        val y = (atY * width).toInt()
        for (dy in -1..1) for (dx in -1..1) {
            if (x + dx !in 0 until width || y + dy !in 0 until height) continue
            val at = ((y + dy) * width + x + dx) * 4
            for (c in 0..2) colorSum[c] += channel(at + c) / 255f
            colorCount++
        }
    }

    private fun takeColor(to: FloatArray, at: Int) {
        for (c in 0..2) {
            to[at + c] = if (colorCount > 0) colorSum[c] / colorCount else 0.5f
            colorSum[c] = 0f
        }
        colorCount = 0
    }

    private fun channel(at: Int) = picture.get(at).toInt() and 0xFF

    private companion object {
        const val LOADING = 0
        const val IDLE = 1
        const val WANTED = 2
        const val DONE = 3
        const val BROKEN = 4

        val SKIN_POINTS = intArrayOf(FaceMap.LEFT_CHEEK, FaceMap.RIGHT_CHEEK, FaceMap.FOREHEAD, FaceMap.BRIDGE)
        val LIP_POINTS = intArrayOf(3, 4, 6, 7, 13, 14, 15, 16, 17)
    }
}
