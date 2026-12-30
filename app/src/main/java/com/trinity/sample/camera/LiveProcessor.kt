package com.trinity.sample.camera

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.util.Log
import android.util.LruCache
import androidx.camera.core.CameraEffect
import androidx.camera.core.SurfaceOutput
import androidx.camera.core.SurfaceProcessor
import androidx.camera.core.SurfaceRequest
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.engine.CubeLut
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * Puts [LiveRenderer] between the camera and CameraX, which hands the finished picture on to the screen and to the
 * recording. Both therefore always show the same. Drawing has a thread of its own, and colour tables are read on another.
 *
 * [onTrouble] is called once, on the drawing thread, when the phone cannot draw. The camera then has to be started
 * again without this.
 */
internal class LiveProcessor(
    private val assets: AssetManager, private val newFaceStage: (() -> FaceStage)?, private val newBackdropStage: (() -> BackdropStage)?,
    private val onTrouble: (Throwable) -> Unit
) : SurfaceProcessor, AutoCloseable {
    private val thread = HandlerThread("TrinityCamera", Process.THREAD_PRIORITY_DISPLAY).apply { start() }
    private val handler = Handler(thread.looper)
    private val executor = Executor { handler.post(it) }
    private val reader = Executors.newSingleThreadExecutor { Thread(it, "TrinityLooks") }
    private val read = LruCache<String, Bitmap>(3)

    /** For a UseCaseGroup. */
    val effect: CameraEffect = object : CameraEffect(PREVIEW or VIDEO_CAPTURE, executor, this, { fail(it) }) {}

    // Only for the drawing thread.
    private var renderer: LiveRenderer? = null
    private var input: LiveRenderer.Input? = null
    private var openInputs = 0
    private var isClosed = false
    private var hasFailed = false
    private var shown: Triple<LiveLook, FilterPreset?, Bitmap?>? = null
    private val wanted = ArrayList<Pair<Int, (Bitmap) -> Unit>>()

    @Volatile private var newest = 0

    /** Of the clip that is or will be recorded, see [EffectClock]. */
    @Volatile var speed = 1f

    /** Shows the camera as it is, to compare. */
    @Volatile var isPlain = false

    val times = FrameTimes()

    /** Pictures that went out. */
    @Volatile var drawn = 0L
        private set

    /** The picture changes with one of the next frames, once the colour table is read. */
    fun show(look: LiveLook, filter: FilterPreset?) {
        val number = ++newest
        if (reader.isShutdown) return
        reader.execute {
            // A finger on the slider or on the picture can be faster.
            if (number != newest) return@execute
            val table = filter?.lutAssetPath?.let { path ->
                read[path] ?: runCatching { CubeLut.load(assets, path) }.getOrNull()?.also { read.put(path, it) }
            }
            handler.post {
                shown = Triple(look, filter, table)
                safely { renderer?.show(look, filter, table) }
            }
        }
    }

    /** Gives a small upright picture of what the camera sees, without a look. [onReady] is called on the drawing thread. */
    fun takePicture(shortSide: Int, onReady: (Bitmap) -> Unit) {
        handler.post { wanted += shortSide to onReady }
    }

    override fun onInputSurface(request: SurfaceRequest) {
        if (isClosed || hasFailed) {
            request.willNotProvideSurface()
            return
        }
        val opened = safely {
            val ready = renderer ?: LiveRenderer(newFaceStage, newBackdropStage).also { new ->
                renderer = new
                new.times = times
                shown?.let { (look, filter, table) -> new.show(look, filter, table) }
            }
            var self: LiveRenderer.Input? = null
            ready.openInput(request.resolution.width, request.resolution.height, handler) { self?.let(::draw) }.also { self = it }
        }
        if (opened == null) {
            request.willNotProvideSurface()
            return
        }
        input = opened
        openInputs++
        request.setTransformationInfoListener(executor) { info ->
            opened.degrees = info.rotationDegrees
            opened.isMirrored = info.isMirroring
        }
        request.provideSurface(opened.surface, executor) {
            request.clearTransformationInfoListener()
            runCatching { opened.close() }
            if (input === opened) input = null
            openInputs--
            finish()
        }
    }

    override fun onOutputSurface(output: SurfaceOutput) {
        val ready = renderer
        if (isClosed || hasFailed || ready == null) {
            output.close()
            return
        }
        safely {
            val surface = output.getSurface(executor) {
                runCatching { ready.removeOutput(output) }
                output.close()
            }
            val isAdded = ready.addOutput(output, surface, output.size.width, output.size.height) { out, camera -> output.updateTransformMatrix(out, camera) }
            check(isAdded || !surface.isValid) { "OpenGL cannot draw to this surface" }
        }
    }

    private fun draw(from: LiveRenderer.Input) {
        // The camera before may still send a last picture.
        if (hasFailed || isClosed || from !== input) return
        val ready = renderer ?: return
        safely {
            if (!ready.draw(from, speed, isPlain)) return@safely
            drawn++
            if (wanted.isNotEmpty()) {
                wanted.forEach { (side, onReady) -> ready.takePicture(from, side)?.let(onReady) }
                wanted.clear()
            }
        }
    }

    private fun <T> safely(work: () -> T): T? = try {
        work()
    } catch (failed: Exception) {
        fail(failed)
        null
    } catch (failed: LinkageError) {
        fail(failed)
        null
    }

    private fun fail(why: Throwable) {
        if (hasFailed || isClosed) return
        hasFailed = true
        Log.w("TrinityCamera", "The live picture cannot be drawn", why)
        onTrouble(why)
    }

    /** Take it off the camera first. It ends when CameraX has given everything back. */
    override fun close() {
        reader.shutdown()
        handler.post {
            isClosed = true
            finish()
        }
    }

    private fun finish() {
        if (!isClosed || openInputs > 0) return
        runCatching { renderer?.close() }
        renderer = null
        thread.quitSafely()
    }
}
