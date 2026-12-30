package com.trinity.sample

import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Shader
import android.media.ImageReader
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.opengl.GLES20
import android.os.Handler
import android.os.HandlerThread
import android.os.ParcelFileDescriptor
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.trinity.sample.camera.CameraSession
import com.trinity.sample.camera.CameraSetup
import com.trinity.sample.camera.CameraStatus
import com.trinity.sample.camera.EffectClock
import com.trinity.sample.camera.FaceLook
import com.trinity.sample.camera.FaceStage
import com.trinity.sample.camera.LiveLook
import com.trinity.sample.camera.LiveRenderer
import com.trinity.sample.camera.Recorded
import com.trinity.sample.camera.RecordingEnd
import com.trinity.sample.camera.Turns
import com.trinity.sample.data.model.AspectRatioPreset
import com.trinity.sample.data.model.CanvasConfig
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.EffectPreset
import com.trinity.sample.data.model.EffectSegment
import com.trinity.sample.data.model.GlEffectType
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.repository.AssetCatalogRepository
import com.trinity.sample.engine.CubeLut
import com.trinity.sample.engine.EglCore
import com.trinity.sample.engine.FrameRenderer
import com.trinity.sample.engine.Scene
import java.io.File
import java.lang.reflect.Proxy
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.FutureTask
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The live camera on a phone or emulator. First a known picture goes through the drawing in place of the camera's, and
 * what comes out on two surfaces is compared with what the editor draws. Then the real or emulated camera is recorded.
 */
@RunWith(AndroidJUnit4::class)
class LiveCameraOnDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val dir = File(context.cacheDir, "camera_test").apply { deleteRecursively(); mkdirs() }
    private val filters = runBlocking { AssetCatalogRepository(context).loadFilters() }
    private val filter = filters.first { it.id == "kekou" }
    private val toClose = mutableListOf<() -> Unit>()

    @After
    fun clear() {
        toClose.asReversed().forEach { it() }
        dir.deleteRecursively()
    }

    // --- A known picture ---

    @Test
    fun aFilterLooksAsInTheEditorHoweverTheCameraLies() {
        val live = Live()
        val editor = Editor()
        for (degrees in listOf(0, 90, 180, 270)) for (isMirrored in listOf(false, true)) {
            val look = LiveLook(filter.id, 0.7f)
            live.open(degrees, isMirrored, look)
            live.feed()
            compare("$degrees degrees, mirrored: $isMirrored", editor.draw(live.seen, look, 0f), live)
        }
    }

    @Test
    fun everyEffectMovesAsInTheEditor() {
        val live = Live()
        val editor = Editor()
        val wrong = mutableListOf<String>()
        for (type in GlEffectType.entries - GlEffectType.NONE) {
            val look = LiveLook(filter.id, 1f, type, 0.8f)
            live.open(90, true, look)
            live.feed()
            SystemClock.sleep(280)
            live.feed()
            runCatching { compare("$type at ${live.seconds} s", editor.draw(live.seen, look, live.seconds), live) }.onFailure { wrong += it.message.orEmpty() }
        }
        assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test
    fun theLookChangesWhilePicturesRunAndComparingShowsThePlainCamera() {
        val live = Live()
        val editor = Editor()
        live.open(270, false, LiveLook())
        live.feed()
        compare("plain", live.seen, live)
        val looks = listOf(LiveLook(filter.id, 1f), LiveLook(filter.id, 0.3f), LiveLook(effect = GlEffectType.SPLIT_4), LiveLook())
        for (look in looks) {
            live.show(look)
            live.feed()
            compare("$look", editor.draw(live.seen, look, 0f), live)
        }
        live.show(looks[0])
        live.feed(isPlain = true)
        compare("comparing", live.seen, live)
        val small = on(live.thread) { live.renderer.takePicture(live.input, 180) }!!
        assertEquals(180, small.width)
        assertClose("the picture for the choices", Bitmap.createScaledBitmap(live.seen, small.width, small.height, true), small)
    }

    @Test
    fun aSurfaceThatGoesAwayDoesNotStopTheOther() {
        val live = Live()
        val look = LiveLook(filter.id, 1f)
        live.open(90, false, look)
        live.feed()
        on(live.thread) { live.renderer.removeOutput(live.keys[0]) }
        live.feed(outputs = listOf(1))
        assertClose("the one that is left", Editor().draw(live.seen, look, 0f), live.shown(1))
    }

    @Test
    fun facesAreDrawnUnderTheFilterAndTheirFailureStopsNothing() {
        val editor = Editor()
        val look = LiveLook(filter.id, 1f, faces = FaceLook(smooth = 0.5f))
        val painting = Live {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, it)
            GLES20.glClearColor(0.8f, 0.3f, 0.2f, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            true
        }
        painting.open(90, true, look)
        painting.feed()
        val painted = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(204, 77, 51)) }
        compare("what the face stage drew", editor.draw(painted, look, 0f), painting)
        assertFalse(painting.renderer.areFacesBroken)

        val broken = Live { error("no faces today") }
        broken.open(90, true, look)
        broken.feed()
        compare("without faces", editor.draw(broken.seen, look, 0f), broken)
        assertTrue(broken.renderer.areFacesBroken)
    }

    @Test
    fun howLongOnePictureTakes() {
        val live = Live()
        live.open(90, true, LiveLook(filter.id, 1f, GlEffectType.GLITCH))
        repeat(3) { live.feed() }
        live.drawMs.clear()
        repeat(30) { live.feed() }
        Log.i(TAG, "one picture takes ${live.drawMs.average()} ms, the slowest ${live.drawMs.max()} ms")
    }

    /** The drawing, fed with a picture that has a different colour in every corner. */
    private inner class Live(drawFaces: ((Int) -> Boolean)? = null) {
        val thread = thread("LiveTest")
        val keys = listOf(Any(), Any())
        val drawMs = mutableListOf<Double>()
        /** What a person has to see without a look. */
        lateinit var seen: Bitmap
        lateinit var input: LiveRenderer.Input
        var seconds = 0f
            private set
        private var clock = EffectClock()
        private var isPlain = false
        private lateinit var sensor: Bitmap
        private val drawn = LinkedBlockingQueue<Result<Boolean>>()
        private var readers = emptyList<ImageReader>()
        val renderer = on(thread) { LiveRenderer(drawFaces?.let { { faceStage(it) } }) }

        init {
            toClose += {
                on(thread) {
                    if (::input.isInitialized) input.close()
                    renderer.close()
                }
                readers.forEach { it.close() }
            }
        }

        fun open(degrees: Int, isMirrored: Boolean, look: LiveLook) {
            // The camera sees more than is shown, and the shown part is not in the middle.
            val upright = paint(WIDTH + 120, HEIGHT)
            val shown = Bitmap.createBitmap(upright, 40, 0, WIDTH, HEIGHT)
            seen = turned(shown, 0, isMirrored)
            sensor = turned(upright, -degrees, false)
            val isSideways = Turns.swapsSides(degrees)
            val w = if (isSideways) HEIGHT else WIDTH
            val h = if (isSideways) WIDTH else HEIGHT
            val left = when (degrees) { 0 -> 40; 180 -> 80; else -> 0 }
            val top = when (degrees) { 90 -> 80; 270 -> 40; else -> 0 }
            val crop = floatArrayOf(
                w / sensor.width.toFloat(), 0f, 0f, 0f, 0f, h / sensor.height.toFloat(), 0f, 0f, 0f, 0f, 1f, 0f,
                left / sensor.width.toFloat(), 1f - (top + h) / sensor.height.toFloat(), 0f, 1f
            )
            val old = readers
            // One as large as the picture and one smaller, like a screen beside a recording.
            readers = listOf(1, 2).map { ImageReader.newInstance(w / it, h / it, PixelFormat.RGBA_8888, 3) }
            on(thread) {
                if (::input.isInitialized) input.close()
                keys.forEachIndexed { i, key ->
                    val added = renderer.addOutput(key, readers[i].surface, readers[i].width, readers[i].height) { out, camera -> Turns.multiply(out, camera, crop) }
                    assertTrue("a surface can be drawn to", added)
                }
                input = renderer.openInput(sensor.width, sensor.height, Handler(thread.looper)) {
                    val from = System.nanoTime()
                    drawn += runCatching { renderer.draw(input, 1f, isPlain) }
                    drawMs += (System.nanoTime() - from) / 1e6
                }
                input.degrees = degrees
                input.isMirrored = isMirrored
            }
            old.forEach { it.close() }
            show(look)
        }

        fun show(look: LiveLook) {
            clock = EffectClock()
            val chosen = filters.find { it.id == look.filterId && it.lutAssetPath != null }
            val table = chosen?.lutAssetPath?.let { CubeLut.load(context.assets, it) }
            on(thread) { renderer.show(look, chosen, table) }
        }

        private val pictures = arrayOfNulls<Bitmap>(2)

        fun feed(isPlain: Boolean = false, outputs: List<Int> = listOf(0, 1)) {
            this.isPlain = isPlain
            val canvas = input.surface.lockCanvas(null)
            canvas.drawBitmap(sensor, 0f, 0f, null)
            input.surface.unlockCanvasAndPost(canvas)
            val result = drawn.poll(30, TimeUnit.SECONDS) ?: throw AssertionError("nothing was drawn")
            assertTrue("a picture was drawn", result.getOrThrow())
            seconds = clock.at(input.timeNs, 1f)
            for (i in outputs) pictures[i] = turned(next(readers[i]), input.degrees, input.isMirrored)
        }

        /** What is on a surface, after CameraX has turned and mirrored it. */
        fun shown(output: Int): Bitmap = pictures[output]!!
    }

    /** The preview of the editor, with a picture as its only clip. */
    private inner class Editor {
        private val thread = thread("EditorTest")
        private val egl = on(thread) { EglCore().apply { setPicture(WIDTH, HEIGHT) } }
        private val renderer = on(thread) { FrameRenderer(context.assets) }
        private var count = 0

        init {
            toClose += {
                on(thread) {
                    renderer.close()
                    egl.close()
                }
            }
        }

        fun draw(picture: Bitmap, look: LiveLook, seconds: Float): Bitmap {
            val file = File(dir, "picture${count++}.png")
            file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val project = EditorSnapshot(
                clips = listOf(
                    MediaClip(path = file.path, durationMs = 10_000L, width = picture.width, height = picture.height, isFreezeFrame = true, freezeImagePath = file.path)
                ),
                selectedFilterId = look.filterId, filterIntensity = look.filterStrength,
                appliedEffects = if (look.effect == GlEffectType.NONE) emptyList() else listOf(
                    EffectSegment(preset = EffectPreset(0, "", "", "", "", effectType = look.effect), endMs = 10_000L, strength = look.effectStrength)
                ),
                aspectRatio = AspectRatioPreset.PORTRAIT_9_16, canvasConfig = CanvasConfig(AspectRatioPreset.PORTRAIT_9_16),
                formatVersion = EditorSnapshot.CURRENT_FORMAT
            )
            return on(thread) {
                assertTrue("the editor draws", renderer.draw(Scene(project, filters), seconds * 1000.0, WIDTH, HEIGHT, 5_000L, aheadMs = 0))
                val pixels = ByteBuffer.allocateDirect(WIDTH * HEIGHT * 4).order(ByteOrder.nativeOrder())
                GLES20.glReadPixels(0, 0, WIDTH, HEIGHT, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels)
                val upsideDown = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888).apply { copyPixelsFromBuffer(pixels) }
                Bitmap.createBitmap(upsideDown, 0, 0, WIDTH, HEIGHT, Matrix().apply { setScale(1f, -1f) }, false)
            }
        }
    }

    private fun compare(what: String, wanted: Bitmap, live: Live) {
        assertClose("$what, first surface", wanted, live.shown(0))
        assertClose("$what, second surface", wanted, live.shown(1))
    }

    private fun assertClose(what: String, wanted: Bitmap, got: Bitmap) {
        val difference = difference(wanted, got)
        Log.i(TAG, "$what: differs by $difference of 255")
        assertTrue("$what: differs by $difference of 255", difference < 4.0)
    }

    // --- The camera ---

    @Test
    fun theBackCameraIsRecordedWithItsLook() = record(isFront = false)

    @Test
    fun theFrontCameraIsRecordedAsSeen() = record(isFront = true)

    /** Two seconds with mirrored halves, which can be told from any scene, then two seconds without, in one clip. */
    private fun record(isFront: Boolean) {
        val screen = Screen(isFront)
        val mirror = LiveLook(effect = GlEffectType.MIRROR)
        main { screen.session.show(mirror, null) }
        // The picture as the person sees it, before any look.
        val plain = LinkedBlockingQueue<Bitmap>()
        main { screen.session.takePicture(180) { plain += it } }
        val seen = plain.poll(WAIT_S, TimeUnit.SECONDS) ?: throw AssertionError("no picture of the camera")
        assertTrue("it stands upright", seen.height > seen.width)
        val file = File(dir, "clip.mp4")
        assertTrue("it records", main { screen.session.record(file, false, 60_000L) })
        waitFor("the first part") { screen.session.recordedMs >= 2_000L }
        val changedAt = screen.session.recordedMs
        main { screen.session.show(LiveLook(), null) }
        // Counted in pictures too: a slow emulator draws only one in two seconds, and the first ones after the change may still have the old look.
        val drawnAtChange = screen.session.drawn
        waitFor("the second part") { screen.session.recordedMs >= changedAt + 2_500L && screen.session.drawn >= drawnAtChange + 10 }
        main { screen.session.stop() }
        val recorded = screen.recorded.poll(WAIT_S, TimeUnit.SECONDS) ?: throw AssertionError("the clip never came")
        assertEquals(RecordingEnd.DONE, recorded.end)

        val times = pictureTimes(file)
        val longestGap = times.zipWithNext { a, b -> b - a }.max()
        Log.i(TAG, "front: $isFront, ${times.size} pictures in ${times.last() - times.first()} ms, longest gap $longestGap ms")
        assertTrue("no hole when the look changes: $longestGap ms", longestGap < if (Build.HARDWARE in setOf("ranchu", "goldfish")) 5_000L else 500L)
        val clip = MediaMetadataRetriever()
        try {
            clip.setDataSource(file.path)
            val before = clip.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST)!!
            val after = clip.getFrameAtTime((times.last() - 300L) * 1000, MediaMetadataRetriever.OPTION_CLOSEST)!!
            assertEquals("shape of the file", 9f / 16f, before.width / before.height.toFloat(), 0.02f)
            val sides = listOf(seen, before, after).map { difference(it, turned(it, 0, true)) }
            Log.i(TAG, "left and right differ by $sides in the camera, with the effect and without")
            assertTrue("both halves are the same with the effect: $sides", sides[1] < 6.0)
            if (sides[0] > 15.0) {
                assertTrue("the effect ends in the same clip: $sides", sides[2] > 10.0)
                val ways = listOf(difference(seen, after), difference(turned(seen, 0, true), after), difference(turned(seen, 180, false), after))
                Log.i(TAG, "the file compared with the screen, its mirror, and upside down: $ways")
                assertTrue("the file shows what was seen: $ways", ways[0] <= ways.min() + 2.0)
            }
        } finally {
            clip.release()
        }
    }

    @Test
    fun aRecordingEndsByItselfWhenTheVideoIsFull() {
        val screen = Screen(false)
        val file = File(dir, "full.mp4")
        assertTrue(main { screen.session.record(file, false, 1_500L) })
        val recorded = screen.recorded.poll(WAIT_S, TimeUnit.SECONDS) ?: throw AssertionError("it does not end")
        assertEquals(RecordingEnd.DONE, recorded.end)
        val times = pictureTimes(file)
        assertTrue("${times.last()} ms", times.last() - times.first() <= 1_700L)
        assertFalse(screen.session.isRecording)
    }

    @Test
    fun leavingTheAppKeepsWhatWasRecorded() {
        val screen = Screen(false)
        val file = File(dir, "left.mp4")
        assertTrue(main { screen.session.record(file, false, 60_000L) })
        waitFor("a second") { screen.session.recordedMs >= 1_000L }
        main { screen.life.currentState = Lifecycle.State.CREATED }
        val recorded = screen.recorded.poll(WAIT_S, TimeUnit.SECONDS) ?: throw AssertionError("the clip never came")
        assertEquals(RecordingEnd.CUT_SHORT, recorded.end)
        assertTrue(pictureTimes(file).size > 3)
        // And the camera is there again afterwards.
        main { screen.life.currentState = Lifecycle.State.RESUMED }
        waitFor("the camera comes back") { screen.session.canRecord }
    }

    /** What the record screen does, without its controls. */
    private inner class Screen(isFront: Boolean) : LifecycleOwner {
        val recorded = LinkedBlockingQueue<Recorded>()
        val life = LifecycleRegistry(this)
        val session: CameraSession
        override val lifecycle: Lifecycle get() = life
        private val drain = Handler(thread("PreviewTest").looper)

        init {
            for (permission in listOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)) {
                val answer = instrumentation.uiAutomation.executeShellCommand("pm grant ${context.packageName} $permission")
                ParcelFileDescriptor.AutoCloseInputStream(answer).use { it.readBytes() }
            }
            val provider = ProcessCameraProvider.getInstance(context).get(WAIT_S, TimeUnit.SECONDS)
            val side = if (isFront) androidx.camera.core.CameraSelector.DEFAULT_FRONT_CAMERA else androidx.camera.core.CameraSelector.DEFAULT_BACK_CAMERA
            assumeTrue("this device has no such camera", provider.hasCamera(side))
            session = main { CameraSession(context, null) { recorded += it } }
            main {
                life.currentState = Lifecycle.State.RESUMED
                session.bind(this, preview, CameraSetup(isFront, 720, 9f / 16f, Surface.ROTATION_0))
            }
            toClose += {
                main {
                    session.close()
                    life.currentState = Lifecycle.State.DESTROYED
                }
            }
            waitFor("the camera opens") { session.canRecord && session.status == CameraStatus.OPEN && (session.drawn > 5 || !session.hasLooks) }
            assertTrue("the live look works here", session.hasLooks)
        }

        private val preview: Preview.SurfaceProvider
            get() = Preview.SurfaceProvider { request ->
                val reader = ImageReader.newInstance(request.resolution.width, request.resolution.height, PixelFormat.RGBA_8888, 3)
                reader.setOnImageAvailableListener({ from -> runCatching { from.acquireLatestImage()?.close() } }, drain)
                request.provideSurface(reader.surface, ContextCompat.getMainExecutor(context)) { drain.post { reader.close() } }
            }
    }

    private fun pictureTimes(file: File): List<Long> {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(file.path)
            val track = (0 until extractor.trackCount).first { extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("video/") }
            extractor.selectTrack(track)
            return buildList {
                while (extractor.sampleTime >= 0) {
                    add(extractor.sampleTime / 1000)
                    extractor.advance()
                }
            }.sorted()
        } finally {
            extractor.release()
        }
    }

    // --- Tools ---

    private fun thread(name: String) = HandlerThread(name).also { made ->
        made.start()
        toClose += { made.quitSafely() }
    }

    private fun <T> on(thread: HandlerThread, work: () -> T): T {
        val task = FutureTask(work)
        Handler(thread.looper).post(task)
        return task.get(120, TimeUnit.SECONDS)
    }

    private fun <T> main(work: () -> T): T {
        val task = FutureTask(work)
        instrumentation.runOnMainSync(task)
        return task.get()
    }

    private fun waitFor(what: String, isTrue: () -> Boolean) {
        val until = SystemClock.uptimeMillis() + WAIT_S * 1000
        while (!main(isTrue)) {
            if (SystemClock.uptimeMillis() > until) throw AssertionError("waited too long: $what")
            SystemClock.sleep(50)
        }
    }

    /** A stage that calls [draw] with its framebuffer. */
    private fun faceStage(draw: (Int) -> Boolean): FaceStage =
        Proxy.newProxyInstance(FaceStage::class.java.classLoader, arrayOf(FaceStage::class.java)) { _, method, arguments ->
            if (method.name == "draw") draw(arguments!!.last() as Int) else null
        } as FaceStage

    private fun next(reader: ImageReader): Bitmap {
        val until = SystemClock.uptimeMillis() + 10_000
        while (true) {
            val image = reader.acquireLatestImage()
            if (image == null) {
                if (SystemClock.uptimeMillis() > until) throw AssertionError("nothing arrived on the surface")
                SystemClock.sleep(5)
                continue
            }
            return image.use {
                val plane = it.planes[0]
                val wide = Bitmap.createBitmap(plane.rowStride / plane.pixelStride, it.height, Bitmap.Config.ARGB_8888)
                // The last row can be shorter than the others.
                val bytes = ByteBuffer.allocate(plane.rowStride * it.height).apply { put(plane.buffer); rewind() }
                wide.copyPixelsFromBuffer(bytes)
                Bitmap.createBitmap(wide, 0, 0, it.width, it.height)
            }
        }
    }

    /** Colours that run in both directions, with a different mark near each corner. */
    private fun paint(width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint()
        paint.shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(), Color.rgb(230, 190, 120), Color.rgb(40, 70, 130), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null
        val marks = listOf(Color.RED to (0.25f to 0.2f), Color.GREEN to (0.7f to 0.25f), Color.WHITE to (0.3f to 0.8f), Color.BLACK to (0.72f to 0.7f))
        for ((color, at) in marks) {
            paint.color = color
            canvas.drawRect(at.first * width - 40, at.second * height - 50, at.first * width + 40, at.second * height + 50, paint)
        }
        return bitmap
    }

    private fun turned(bitmap: Bitmap, degrees: Int, isMirrored: Boolean): Bitmap {
        val matrix = Matrix().apply {
            postRotate(degrees.toFloat())
            if (isMirrored) postScale(-1f, 1f)
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, false)
    }

    /** Average difference of small areas, so that sizes and coding do not matter. */
    private fun difference(a: Bitmap, b: Bitmap): Double {
        fun small(from: Bitmap) = Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(from, WIDTH / 2, HEIGHT / 2, true), WIDTH / 4, HEIGHT / 4, true)
        val x = small(a)
        val y = small(b)
        var total = 0L
        for (row in 0 until x.height) for (column in 0 until x.width) {
            val p = x.getPixel(column, row)
            val q = y.getPixel(column, row)
            total += abs(Color.red(p) - Color.red(q)) + abs(Color.green(p) - Color.green(q)) + abs(Color.blue(p) - Color.blue(q))
        }
        return total / (3.0 * x.width * x.height)
    }

    private companion object {
        const val TAG = "LiveCameraOnDeviceTest"
        const val WIDTH = 360
        const val HEIGHT = 640
        const val WAIT_S = 90L
    }
}
