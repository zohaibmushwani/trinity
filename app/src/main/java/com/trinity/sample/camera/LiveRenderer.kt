package com.trinity.sample.camera

import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLUtils
import android.os.Handler
import android.view.Surface
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.engine.EglCore
import com.trinity.sample.engine.Layer
import com.trinity.sample.engine.NativeEngine
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Draws every picture of the camera, with the chosen look, once for all who want it: the screen and the recording.
 *
 * camera -> standing upright -> another background -> faces -> filter and effect, by the C++ engine of the editor -> each surface as it lies.
 *
 * Use it from one thread. It makes nothing new while pictures run through.
 */
internal class LiveRenderer(private val newFaceStage: (() -> FaceStage)?, private val newBackdropStage: (() -> BackdropStage)? = null) : AutoCloseable {
    /** How a surface wants the picture. [update] turns the matrix of the camera's texture into the one for this surface. */
    fun interface Placing {
        fun update(out: FloatArray, camera: FloatArray)
    }

    private class Output(val key: Any, val window: EGLSurface, val width: Int, val height: Int, val placing: Placing) {
        /** From a place on this surface to the camera's texture. */
        val toCamera = FloatArray(16)
    }

    /** What the camera draws into. Its pictures lie as the camera is built in: turned by [degrees] they stand upright. */
    inner class Input(width: Int, height: Int, handler: Handler, onPicture: () -> Unit) : AutoCloseable {
        private val pacer = FramePacer()
        internal val texture = newTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES)
        private val pictures = SurfaceTexture(texture)
        val surface = Surface(pictures)
        var degrees = 0
        /** The person sees it like a mirror, and so it is recorded. */
        var isMirrored = false
        internal val matrix = FloatArray(16)
        val timeNs: Long get() = pictures.timestamp
        val dropped: Long get() = pacer.dropped

        init {
            pictures.setDefaultBufferSize(width, height)
            pictures.setOnFrameAvailableListener({ if (pacer.arrived()) onPicture() }, handler)
        }

        /** Takes the newest picture. False if there was none. */
        internal fun take(): Boolean {
            val count = pacer.take()
            repeat(count) { pictures.updateTexImage() }
            if (count > 0) pictures.getTransformMatrix(matrix)
            return count > 0
        }

        override fun close() {
            pictures.setOnFrameAvailableListener(null)
            surface.release()
            pictures.release()
            GLES20.glDeleteTextures(1, intArrayOf(texture), 0)
        }
    }

    /** A picture that is drawn to and then read from. */
    private class Canvas(val texture: Int, val framebuffer: Int)

    private val egl = EglCore()
    private var compositor = 0L
    private var fromCamera: Copy? = null
    private var fromPicture: Copy? = null
    private val outputs = ArrayList<Output>()
    private val canvases = arrayOfNulls<Canvas>(4)
    private var width = 0
    private var height = 0
    private var faces: FaceStage? = null
    private var backdrop: BackdropStage? = null

    private var look = LiveLook()
    private var filter: FilterPreset? = null
    private var numbers = FloatArray(Layer.STRIDE)
    private var isPacked = false
    private var packedMirrored = false
    private val clock = EffectClock()
    /** Knows which pictures went out, to find them again in the file. */
    var times = FrameTimes()
    /** Draw calls after a change that are still looked at for errors. Asking every time would slow the phone down. */
    private var toCheck = 0

    /** Colour tables on the graphics chip by path, the one used last at the end. */
    private val tables = LinkedHashMap<String, Int>()

    private val uprightToTurned = FloatArray(16)
    private val uprightToCamera = FloatArray(16)
    private val cameraToSeen = FloatArray(16)
    private val outputToSeen = FloatArray(16)

    /** Faces cannot be drawn on this phone. The rest goes on. */
    var areFacesBroken = false
        private set

    init {
        try {
            compositor = NativeEngine.compositorCreate()
            NativeEngine.compositorInit(compositor, false)?.let { error(it) }
            fromCamera = Copy(isCamera = true)
            fromPicture = Copy(isCamera = false)
        } catch (failed: Throwable) {
            close()
            throw failed
        }
    }

    fun openInput(width: Int, height: Int, handler: Handler, onPicture: () -> Unit): Input {
        egl.useNone()
        return Input(width, height, handler, onPicture)
    }

    /** Returns false if the surface is already gone. */
    fun addOutput(key: Any, surface: Surface, width: Int, height: Int, placing: Placing): Boolean {
        removeOutput(key)
        val window = egl.openWindow(surface) ?: return false
        outputs += Output(key, window, width, height, placing)
        return true
    }

    fun removeOutput(key: Any) {
        val at = outputs.indexOfFirst { it.key === key }
        if (at >= 0) egl.closeWindow(outputs.removeAt(at).window)
    }

    /** [table] is the colour table of [filter]. */
    fun show(look: LiveLook, filter: FilterPreset?, table: Bitmap?) {
        if (look.effect != this.look.effect) clock.restart()
        this.look = look
        this.filter = filter
        if (!look.backdrop.isOn) backdrop?.let {
            egl.useNone()
            it.rest()
        }
        val path = filter?.lutAssetPath
        if (path != null && table != null) {
            egl.useNone()
            // Taken out and put back, so that it counts as the newest.
            tables[path] = tables.remove(path) ?: upload(table)
            while (tables.size > TABLES) tables.remove(tables.keys.first())?.let { GLES20.glDeleteTextures(1, intArrayOf(it), 0) }
        }
        isPacked = false
        toCheck = CHECKED
    }

    /**
     * Shows the newest picture of [input] on all surfaces. [isPlain] leaves everything off, to compare. Returns false if
     * nothing was drawn. Fails if the phone cannot draw at all.
     */
    fun draw(input: Input, speed: Float, isPlain: Boolean = false): Boolean {
        val first = outputs.firstOrNull()
        // The camera waits until its picture is taken, also when nobody wants it.
        if (first == null) egl.useNone() else if (!egl.use(first.window)) return lose(first)
        if (!input.take() || first == null) return false
        for (i in outputs.indices) outputs[i].placing.update(outputs[i].toCamera, input.matrix)
        val seconds = clock.at(input.timeNs, speed)
        val texture = if (isPlain || look.isPlain) 0 else compose(input, first, seconds)
        if (texture != 0) {
            Turns.invert(cameraToSeen, uprightToCamera)
            if (input.isMirrored) Turns.mirrorResult(cameraToSeen)
        }
        GLES20.glDisable(GLES20.GL_BLEND)
        val sentNs = times.send(input.timeNs)
        var i = 0
        while (i < outputs.size) {
            val output = outputs[i]
            if (!egl.use(output.window)) {
                lose(output)
                continue
            }
            GLES20.glViewport(0, 0, output.width, output.height)
            if (texture == 0) fromCamera!!.draw(input.texture, output.toCamera) else {
                Turns.multiply(outputToSeen, cameraToSeen, output.toCamera)
                fromPicture!!.draw(texture, outputToSeen)
            }
            if (egl.show(output.window, sentNs)) i++ else lose(output)
        }
        if (toCheck > 0) {
            toCheck--
            check()
        }
        return outputs.isNotEmpty()
    }

    /** Filter, effect and faces on the upright picture, as the person sees it. Returns the texture it is in. */
    private fun compose(input: Input, first: Output, seconds: Float): Int {
        val isSideways = Turns.swapsSides(input.degrees)
        resize(if (isSideways) first.height else first.width, if (isSideways) first.width else first.height)
        Turns.uprightToTurned(uprightToTurned, input.degrees)
        Turns.multiply(uprightToCamera, first.toCamera, uprightToTurned)
        drawUpright(input, canvas(UPRIGHT).framebuffer, width, height)
        // Faces are looked for in front of the new background: what is worn lies over it, and nobody on a poster behind wears it too.
        val room = if (drawBackdrop(input)) canvas(BACKDROP) else canvas(UPRIGHT)
        val picture = if (look.faces.isOn && drawFaces(room.texture, input.timeNs)) canvas(FACES) else room

        if (!isPacked || packedMirrored != input.isMirrored) {
            val layer = LiveLooks.layer(look, filter, width, height, input.isMirrored)
            layer.pack(numbers, 0, 0, null, filter?.lutAssetPath?.let { tables[it] } ?: 0, width.toFloat(), height.toFloat())
            isPacked = true
            packedMirrored = input.isMirrored
        }
        numbers[TEXTURE] = picture.texture.toFloat()
        numbers[LiveLooks.EFFECT_SECONDS] = seconds
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, canvas(SEEN).framebuffer)
        NativeEngine.compositorDraw(compositor, numbers, 1, width, height)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        return canvas(SEEN).texture
    }

    private fun drawUpright(input: Input, framebuffer: Int, width: Int, height: Int) {
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glViewport(0, 0, width, height)
        fromCamera!!.draw(input.texture, uprightToCamera)
    }

    private fun drawBackdrop(input: Input): Boolean {
        if (!look.backdrop.isOn || newBackdropStage == null) return false
        val stage = backdrop ?: newBackdropStage.invoke().also { backdrop = it }
        return stage.draw(canvas(UPRIGHT).texture, width, height, input.timeNs, input.isMirrored, look.backdrop, canvas(BACKDROP).framebuffer)
    }

    private fun drawFaces(texture: Int, timeNs: Long): Boolean {
        if (areFacesBroken || newFaceStage == null) return false
        return try {
            val stage = faces ?: newFaceStage.invoke().also { faces = it }
            stage.draw(texture, width, height, timeNs, look.faces, canvas(FACES).framebuffer)
        } catch (_: Exception) {
            areFacesBroken = true
            runCatching { faces?.close() }
            faces = null
            // Its errors are not those of the rest.
            var left = CHECKED
            while (GLES20.glGetError() != GLES20.GL_NO_ERROR && left > 0) left--
            false
        }
    }

    /** A small upright picture of what the camera sees, without a look, as the person sees it. Call it after [draw]. */
    fun takePicture(input: Input, shortSide: Int): Bitmap? {
        val first = outputs.firstOrNull() ?: return null
        val isSideways = Turns.swapsSides(input.degrees)
        val fullW = if (isSideways) first.height else first.width
        val fullH = if (isSideways) first.width else first.height
        val scale = shortSide.toFloat() / minOf(fullW, fullH)
        val w = (fullW * scale).toInt().coerceAtLeast(1)
        val h = (fullH * scale).toInt().coerceAtLeast(1)
        egl.useNone()
        val small = newCanvas(w, h)
        // The rows are asked for from top to bottom, because OpenGL gives the lowest one first.
        val upsideDown = floatArrayOf(if (input.isMirrored) -1f else 1f, 0f, 0f, 0f, 0f, -1f, 0f, 0f, 0f, 0f, 1f, 0f, if (input.isMirrored) 1f else 0f, 1f, 0f, 1f)
        val upright = FloatArray(16)
        Turns.uprightToTurned(uprightToTurned, input.degrees)
        Turns.multiply(upright, uprightToTurned, upsideDown)
        Turns.multiply(uprightToCamera, first.toCamera, upright)
        drawUpright(input, small.framebuffer, w, h)
        val pixels = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder())
        GLES20.glPixelStorei(GLES20.GL_PACK_ALIGNMENT, 1)
        GLES20.glReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        drop(small)
        for (i in 3 until w * h * 4 step 4) pixels.put(i, -1)
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { copyPixelsFromBuffer(pixels) }
    }

    /** A surface that is gone is left out. Fails if it is not the surface but the whole context. */
    private fun lose(output: Output): Boolean {
        check(!egl.isLost()) { "The phone took OpenGL away" }
        outputs.remove(output)
        egl.closeWindow(output.window)
        return false
    }

    private fun check() {
        val error = GLES20.glGetError()
        check(error == GLES20.GL_NO_ERROR) { "OpenGL error $error" }
    }

    private fun resize(width: Int, height: Int) {
        if (width == this.width && height == this.height) return
        this.width = width
        this.height = height
        for (i in canvases.indices) {
            canvases[i]?.let(::drop)
            canvases[i] = null
        }
        isPacked = false
        toCheck = CHECKED
    }

    private fun canvas(index: Int): Canvas = canvases[index] ?: newCanvas(width, height).also { canvases[index] = it }

    private fun newCanvas(width: Int, height: Int): Canvas {
        val texture = newTexture(GLES20.GL_TEXTURE_2D)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
        val framebuffer = IntArray(1)
        GLES20.glGenFramebuffers(1, framebuffer, 0)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer[0])
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, texture, 0)
        val status = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        check(status == GLES20.GL_FRAMEBUFFER_COMPLETE) { "The phone cannot draw a picture of $width x $height" }
        return Canvas(texture, framebuffer[0])
    }

    private fun drop(canvas: Canvas) {
        GLES20.glDeleteFramebuffers(1, intArrayOf(canvas.framebuffer), 0)
        GLES20.glDeleteTextures(1, intArrayOf(canvas.texture), 0)
    }

    private fun upload(table: Bitmap): Int = newTexture(GLES20.GL_TEXTURE_2D).also { GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, table, 0) }

    /** Everything goes with the context. */
    override fun close() {
        runCatching { egl.useNone() }
        runCatching { faces?.close() }
        faces = null
        runCatching { backdrop?.close() }
        backdrop = null
        outputs.forEach { output -> runCatching { egl.closeWindow(output.window) } }
        outputs.clear()
        if (compositor != 0L) NativeEngine.compositorDestroy(compositor)
        compositor = 0L
        runCatching { egl.close() }
    }

    /** Fills what is drawn to with a picture, seen through a matrix. */
    private class Copy(isCamera: Boolean) {
        private val target = if (isCamera) GLES11Ext.GL_TEXTURE_EXTERNAL_OES else GLES20.GL_TEXTURE_2D
        private val program = GLES20.glCreateProgram()
        private val place: Int
        private val matrixAt: Int

        init {
            val kind = if (isCamera) "samplerExternalOES" else "sampler2D"
            add(GLES20.GL_VERTEX_SHADER, "attribute vec2 p; uniform mat4 m; varying vec2 at;\nvoid main() { gl_Position = vec4(p, 0.0, 1.0); at = (m * vec4(p * 0.5 + 0.5, 0.0, 1.0)).xy; }")
            add(
                GLES20.GL_FRAGMENT_SHADER,
                (if (isCamera) "#extension GL_OES_EGL_image_external : require\n" else "") +
                    "#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif\n" +
                    "varying vec2 at; uniform $kind picture;\nvoid main() { gl_FragColor = vec4(texture2D(picture, at).rgb, 1.0); }"
            )
            GLES20.glLinkProgram(program)
            val state = IntArray(1)
            GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, state, 0)
            check(state[0] != 0) { "program: " + GLES20.glGetProgramInfoLog(program) }
            place = GLES20.glGetAttribLocation(program, "p")
            matrixAt = GLES20.glGetUniformLocation(program, "m")
            GLES20.glUseProgram(program)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "picture"), 0)
        }

        private fun add(type: Int, source: String) {
            val shader = GLES20.glCreateShader(type)
            GLES20.glShaderSource(shader, source)
            GLES20.glCompileShader(shader)
            val state = IntArray(1)
            GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, state, 0)
            check(state[0] != 0) { "shader: " + GLES20.glGetShaderInfoLog(shader) }
            GLES20.glAttachShader(program, shader)
            GLES20.glDeleteShader(shader)
        }

        fun draw(texture: Int, matrix: FloatArray) {
            GLES20.glUseProgram(program)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(target, texture)
            GLES20.glUniformMatrix4fv(matrixAt, 1, false, matrix, 0)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
            GLES20.glEnableVertexAttribArray(place)
            GLES20.glVertexAttribPointer(place, 2, GLES20.GL_FLOAT, false, 0, Corners)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GLES20.glDisableVertexAttribArray(place)
        }
    }

    private companion object {
        /** Places of [canvases]. */
        const val UPRIGHT = 0
        const val FACES = 1
        const val SEEN = 2
        const val BACKDROP = 3
        /** Where Layer.pack puts the number of the texture. */
        const val TEXTURE = 1
        const val TABLES = 8
        const val CHECKED = 3

        val Corners = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
            position(0)
        }

        fun newTexture(target: Int): Int {
            val id = IntArray(1)
            GLES20.glGenTextures(1, id, 0)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(target, id[0])
            GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            return id[0]
        }
    }
}
