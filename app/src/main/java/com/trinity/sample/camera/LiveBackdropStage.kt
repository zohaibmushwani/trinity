package com.trinity.sample.camera

import android.content.Context
import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLES30
import android.opengl.GLUtils
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Tells the person from the room in the camera's own texture and draws another room.
 *
 * The search runs on another thread and is always about a picture that is a few frames old. The camera does not wait for it and
 * is not held back: the picture that was searched is kept, and what moved since then moves the mask along. Nobody sees a delay in
 * the mirror, and the sound stays with the lips.
 */
class LiveBackdropStage internal constructor(private val makeFinder: () -> PersonFinder) : BackdropStage {
    constructor(context: Context) : this(finderFor(context.applicationContext))

    private val _status = MutableStateFlow(BackdropStatus.OFF)
    /** Can be read from any thread. */
    val status: StateFlow<BackdropStatus> = _status

    private var search: PersonSearch? = null
    private val pictures = Pictures()
    private var gl: Gl? = null
    private var isBroken = false

    private var startNs = 0L
    private var lastNs = 0L
    private var lastPersonNs = 0L
    /** Since when the new room is seen, 0 while it is not. */
    private var shownNs = 0L
    private var hasMask = false
    /** Draw calls after a change that are still looked at for errors. */
    private var toCheck = 0
    private var checkedLook: BackdropLook? = null

    override fun draw(texture: Int, width: Int, height: Int, timeNs: Long, isMirrored: Boolean, look: BackdropLook, framebuffer: Int): Boolean {
        val isDrawn = when {
            !look.isOn || width <= 0 || height <= 0 -> false
            isBroken -> false
            else -> try {
                change(texture, width, height, timeNs, isMirrored, look, framebuffer)
            } catch (e: IllegalStateException) {
                Log.w("Backdrop", "This phone cannot change the background", e)
                giveUp()
                false
            }
        }
        leave(width, height, framebuffer)
        return isDrawn
    }

    private fun change(texture: Int, width: Int, height: Int, timeNs: Long, isMirrored: Boolean, look: BackdropLook, framebuffer: Int): Boolean {
        val gl = gl ?: Gl().also { gl = it }
        val search = search ?: PersonSearch(makeFinder).also { search = it }
        // The camera was closed for a while, or it is the other one: what was known is about another picture.
        if (startNs == 0L || timeNs < lastNs || timeNs - lastNs > 1_000_000_000L || gl.isOther(width, height, isMirrored)) {
            startNs = timeNs
            lastPersonNs = timeNs
            hasMask = false
            gl.forgetReading()
        }
        lastNs = timeNs
        if (search.isBroken) {
            giveUp()
            return false
        }

        gl.prepare(width, height, isMirrored)
        gl.shrink(texture)
        if (search.isDone) {
            if (search.timeNs >= startNs) {
                gl.learn(search.mask, !hasMask)
                hasMask = true
                if (search.share > SOMEBODY) lastPersonNs = timeNs
            }
            search.release()
        }
        gl.read(search, timeNs)

        val wantsPlace = look.id != BackdropLook.BLUR
        if (!wantsPlace) pictures.forget()
        val isReady = !wantsPlace || pictures.show(look, width, height) || pictures.hasFailed
        if (shownNs == 0L) {
            if (!hasMask || !isReady) {
                _status.value = BackdropStatus.GETTING_READY
                return false
            }
            shownNs = timeNs
        }
        // The camera was turned round. Who hides the room behind them does not want it to flash up now.
        if (!hasMask) gl.forgetPerson()
        gl.followPerson()
        // The place that was seen before stays until the new one is painted.
        val hasPlace = wantsPlace && !pictures.hasFailed && pictures.texture != 0
        val backdrop = if (hasPlace) pictures.texture else gl.blur(texture, if (pictures.hasFailed) 1f else look.blur.coerceIn(0f, 1f))
        val amount = if (timeNs < shownNs) 1f else ((timeNs - shownNs) / FADE_NS).coerceAtMost(1f)
        gl.compose(texture, backdrop, hasPlace && isMirrored, amount, framebuffer)
        if (look != checkedLook) {
            checkedLook = look
            toCheck = 3
        }
        if (toCheck > 0) {
            toCheck--
            val error = GLES20.glGetError()
            check(error == GLES20.GL_NO_ERROR) { "OpenGL error $error" }
        }

        _status.value = when {
            look.id == BackdropLook.PHOTO && pictures.hasFailed -> BackdropStatus.PHOTO_GONE
            // Somebody who is gone for a blink is not worth a word.
            timeNs - lastPersonNs < 700_000_000L -> BackdropStatus.PERSON
            else -> BackdropStatus.NOBODY
        }
        return true
    }

    private fun giveUp() {
        isBroken = true
        free()
        _status.value = BackdropStatus.NOT_ON_THIS_PHONE
    }

    /** The finder stays loaded, but does not work. */
    override fun rest() {
        if (isBroken || _status.value == BackdropStatus.OFF) return
        gl?.forgetReading()
        pictures.forget()
        search?.let { if (it.isDone) it.release() }
        startNs = 0L
        shownNs = 0L
        hasMask = false
        _status.value = BackdropStatus.OFF
    }

    private fun leave(width: Int, height: Int, framebuffer: Int) {
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glDisable(GLES20.GL_SCISSOR_TEST)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glUseProgram(0)
        for (unit in 6 downTo 0) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + unit)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer)
        GLES20.glViewport(0, 0, width, height)
    }

    private fun free() {
        search?.close()
        search = null
        pictures.close()
        gl?.close()
        gl = null
    }

    override fun close() {
        free()
        if (!isBroken) _status.value = BackdropStatus.OFF
    }

    /** Paints or loads the picture that is chosen on another thread and holds the last one on the graphics chip. */
    private class Pictures : AutoCloseable {
        private class Made(val key: String, val bitmap: Bitmap?)

        var texture = 0
            private set
        /** The one that is wanted cannot be read. */
        var hasFailed = false
            private set
        private var shown: String? = null
        @Volatile private var wanted: String? = null
        @Volatile private var made: Made? = null
        private val painter = Executors.newSingleThreadExecutor()

        /** Whether [texture] holds the picture of [look] now. */
        fun show(look: BackdropLook, width: Int, height: Int): Boolean {
            val isPhoto = look.id == BackdropLook.PHOTO
            // Drawings are soft and look the same made smaller.
            val scale = if (isPhoto) 1f else (DRAWN_SIDE / minOf(width, height)).coerceAtMost(1f)
            val w = (width * scale).roundToInt()
            val h = (height * scale).roundToInt()
            val key = "${look.id} ${if (isPhoto) look.photo else ""} $w $h"
            if (shown == key) return !hasFailed
            made?.takeIf { it.key == key }?.let {
                made = null
                wanted = null
                shown = key
                hasFailed = it.bitmap == null
                it.bitmap?.let(::upload)
                return !hasFailed
            }
            if (wanted != key) {
                hasFailed = false
                wanted = key
                shown = null
                painter.execute {
                    // Someone who taps through the choices does not wait for those passed by.
                    if (wanted == key) made = Made(key, runCatching { if (isPhoto) look.photo?.let { Backdrops.photo(it, w, h) } else Backdrops.find(look.id)?.paint(w, h) }.getOrNull())
                }
            }
            return false
        }

        private fun upload(bitmap: Bitmap) {
            if (texture == 0) texture = newTexture(GLES20.GL_LINEAR)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
            bitmap.recycle()
        }

        fun forget() {
            wanted = null
            made = null
            shown = null
            hasFailed = false
            if (texture != 0) GLES20.glDeleteTextures(1, intArrayOf(texture), 0)
            texture = 0
        }

        override fun close() {
            forget()
            painter.shutdown()
        }
    }

    /** A picture that is drawn to and then read from. With [hasSmaller] it also holds itself in half, a quarter and so on. */
    private class Sheet(val width: Int, val height: Int, private val hasSmaller: Boolean = false) : AutoCloseable {
        val texture = newTexture(if (hasSmaller) GLES20.GL_LINEAR_MIPMAP_NEAREST else GLES20.GL_LINEAR)
        val framebuffer: Int

        init {
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
            val id = IntArray(1)
            GLES20.glGenFramebuffers(1, id, 0)
            framebuffer = id[0]
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer)
            GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, texture, 0)
        }

        fun makeSmaller() {
            if (!hasSmaller) return
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        }

        override fun close() {
            GLES20.glDeleteFramebuffers(1, intArrayOf(framebuffer), 0)
            GLES20.glDeleteTextures(1, intArrayOf(texture), 0)
        }
    }

    /** Everything that lives in the OpenGL context. */
    private class Gl : AutoCloseable {
        private val programs = ArrayList<Program>()
        private val shrinkProgram = program(BackdropShaders.SHRINK)
        private val moveProgram = program(BackdropShaders.MOVE)
        private val agreeProgram = program(BackdropShaders.AGREE)
        private val followProgram = program(BackdropShaders.FOLLOW)
        private val rememberProgram = program(BackdropShaders.REMEMBER)
        private val sortProgram = program(BackdropShaders.SORT)
        private val strayProgram = program(BackdropShaders.STRAY)
        private val spreadProgram = program(BackdropShaders.SPREAD)
        private val roomProgram = program(BackdropShaders.ROOM)
        private val lensProgram = program(BackdropShaders.LENS)
        private val evenProgram = program(BackdropShaders.EVEN)
        private val composeProgram = program(BackdropShaders.COMPOSE)

        /** The newest small picture, the one on its way out of the graphics chip, the one that is searched, the one the mask is of. */
        private val views = Array(4) { Sheet(SIDE, SIDE, true) }
        private var now = 0
        private var reading = NONE
        private var sent = NONE
        private var seen = NONE

        private val coarse = arrayOf(Sheet(32, 32), Sheet(32, 32))
        private val moves = arrayOf(Sheet(64, 64), Sheet(64, 64))
        private val found = newTexture(GLES20.GL_LINEAR)
        /** The mask of the picture [seen], and room for the next one. */
        private var mask = Sheet(SIDE, SIDE)
        private var spare = Sheet(SIDE, SIDE)
        /** The newest small picture with the mask where things are now in its alpha. */
        private val known = Sheet(SIDE, SIDE)
        private val sorted = Sheet(128, 128, true)
        /** The room's and the person's colours at the edge, and how much these vary. */
        private val colors = arrayOf(Sheet(64, 64), Sheet(64, 64))
        private val strays = arrayOf(Sheet(64, 64), Sheet(64, 64))
        private var lens: Array<Sheet>? = null

        private val quad = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f)).position(0)
        }
        private var width = 0
        private var height = 0
        private var isMirrored = false

        /** OpenGL ES 3 can copy a picture out of the graphics chip while it works on; with 2 we have to wait for it. */
        private val hasLaterReading =
            GLES20.glGetString(GLES20.GL_VERSION).orEmpty().let { Regex("OpenGL ES (\\d)").find(it)?.groupValues?.get(1)?.toInt() ?: 2 } >= 3
        private val readBuffer = IntArray(1)
        private var fence = 0L
        private var readNs = 0L

        init {
            if (hasLaterReading) {
                GLES20.glGenBuffers(1, readBuffer, 0)
                GLES20.glBindBuffer(GLES30.GL_PIXEL_PACK_BUFFER, readBuffer[0])
                GLES20.glBufferData(GLES30.GL_PIXEL_PACK_BUFFER, READ_BYTES, null, GLES30.GL_STREAM_READ)
                GLES20.glBindBuffer(GLES30.GL_PIXEL_PACK_BUFFER, 0)
            }
        }

        private fun program(fragment: String) = Program(BackdropShaders.PLACE, fragment).also { programs += it }

        fun isOther(width: Int, height: Int, isMirrored: Boolean) = width != this.width || height != this.height || isMirrored != this.isMirrored

        fun prepare(width: Int, height: Int, isMirrored: Boolean) {
            GLES20.glDisable(GLES20.GL_SCISSOR_TEST)
            GLES20.glDisable(GLES20.GL_DEPTH_TEST)
            GLES20.glDisable(GLES20.GL_CULL_FACE)
            GLES20.glDisable(GLES20.GL_BLEND)
            GLES20.glColorMask(true, true, true, true)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
            this.isMirrored = isMirrored
            if (width == this.width && height == this.height) return
            this.width = width
            this.height = height
            lens?.forEach { it.close() }
            lens = null
        }

        fun shrink(texture: Int) {
            now = views.indices.first { it != reading && it != sent && it != seen }
            val step = 1f / SIDE
            shrinkProgram.use()
            shrinkProgram.set("step", step, step)
            shrinkProgram.picture(0, "picture", texture)
            into(views[now])
            views[now].makeSmaller()
        }

        /** Hands the newest small picture to [search] when it is free. */
        fun read(search: PersonSearch, timeNs: Long) {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, views[now].framebuffer)
            if (!hasLaterReading) {
                if (!search.isIdle) return
                search.picture.rewind()
                GLES20.glReadPixels(0, 0, SIDE, SIDE, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, search.picture)
                sent = now
                search.start(timeNs)
                return
            }
            GLES20.glBindBuffer(GLES30.GL_PIXEL_PACK_BUFFER, readBuffer[0])
            if (fence != 0L) {
                val answer = GLES30.glClientWaitSync(fence, 0, 0)
                if (answer == GLES30.GL_ALREADY_SIGNALED || answer == GLES30.GL_CONDITION_SATISFIED) {
                    if (search.isIdle) {
                        val pixels = GLES30.glMapBufferRange(GLES30.GL_PIXEL_PACK_BUFFER, 0, READ_BYTES, GLES30.GL_MAP_READ_BIT) as? ByteBuffer
                        if (pixels != null) {
                            search.picture.rewind()
                            search.picture.put(pixels)
                            GLES30.glUnmapBuffer(GLES30.GL_PIXEL_PACK_BUFFER)
                            sent = reading
                            search.start(readNs)
                        }
                    }
                    forgetReading()
                }
            }
            // Read ahead while the finder is busy, so that it never starts with an old picture.
            if (fence == 0L) {
                GLES30.glReadPixels(0, 0, SIDE, SIDE, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, 0)
                fence = GLES30.glFenceSync(GLES30.GL_SYNC_GPU_COMMANDS_COMPLETE, 0)
                reading = now
                readNs = timeNs
            }
            GLES20.glBindBuffer(GLES30.GL_PIXEL_PACK_BUFFER, 0)
        }

        fun forgetReading() {
            if (fence != 0L) GLES30.glDeleteSync(fence)
            fence = 0L
            reading = NONE
        }

        /** Takes over what the finder says about the picture it was given. */
        fun learn(answer: ByteBuffer, isFirst: Boolean) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, found)
            answer.rewind()
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_LUMINANCE, SIDE, SIDE, 0, GLES20.GL_LUMINANCE, GLES20.GL_UNSIGNED_BYTE, answer)
            if (!isFirst) follow(views[sent])
            rememberProgram.use()
            rememberProgram.set("isFirst", if (isFirst) 1f else 0f)
            rememberProgram.picture(0, "known", known.texture)
            rememberProgram.picture(1, "found", found)
            into(spare)
            mask = spare.also { spare = mask }
            seen = sent
            sent = NONE
        }

        /** Nobody is there until the finder has looked again. */
        fun forgetPerson() {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, mask.framebuffer)
            GLES20.glClearColor(0f, 0f, 0f, 0f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            seen = now
        }

        /** Works out where the person is in the newest picture, and which colours are at the edge. */
        fun followPerson() {
            follow(views[now])
            for (i in 0..1) {
                val isPerson = i.toFloat()
                sortProgram.use()
                sortProgram.set("isPerson", isPerson)
                sortProgram.picture(0, "known", known.texture)
                into(sorted)
                spread(colors[i])
                strayProgram.use()
                strayProgram.set("isPerson", isPerson)
                strayProgram.picture(0, "known", known.texture)
                strayProgram.picture(1, "mean", colors[i].texture)
                into(sorted)
                spread(strays[i])
            }
        }

        private fun spread(to: Sheet) {
            sorted.makeSmaller()
            spreadProgram.use()
            spreadProgram.picture(0, "sorted", sorted.texture)
            into(to)
        }

        /** Puts [mask], which belongs to [seen], onto the picture [to]. */
        private fun follow(to: Sheet) {
            val from = views[seen]
            findMoves(to, from, null, 8f, coarse)
            findMoves(to, from, coarse[1], 1.6f, moves)
            followProgram.use()
            followProgram.picture(0, "now", to.texture)
            followProgram.picture(1, "before", from.texture)
            followProgram.picture(2, "mask", mask.texture)
            followProgram.picture(3, "moves", moves[1].texture)
            into(known)
        }

        /** The answer is in the second of [answer]. */
        private fun findMoves(to: Sheet, from: Sheet, guess: Sheet?, reach: Float, answer: Array<Sheet>) {
            moveProgram.use()
            moveProgram.set("hasGuess", if (guess == null) 0f else 1f)
            moveProgram.set("reach", reach)
            moveProgram.picture(0, "now", to.texture)
            moveProgram.picture(1, "before", from.texture)
            moveProgram.picture(2, "guess", (guess ?: mask).texture)
            into(answer[0])
            agreeProgram.use()
            agreeProgram.set("step", 1f / answer[0].width, 1f / answer[0].height)
            agreeProgram.picture(0, "moves", answer[0].texture)
            into(answer[1])
        }

        /** The room out of focus, the person left out. Returns the texture it is in. */
        fun blur(texture: Int, strength: Float): Int {
            val short = minOf(width, height).toFloat()
            val sheets = lens ?: Array(3) { Sheet((width * LENS_SIDE / short).roundToInt(), (height * LENS_SIDE / short).roundToInt()) }.also { lens = it }
            val reach = (LEAST_BLUR + (MOST_BLUR - LEAST_BLUR) * strength) * short
            roomProgram.use()
            roomProgram.set("step", 0.25f / sheets[0].width, 0.25f / sheets[0].height)
            roomProgram.picture(0, "picture", texture)
            roomProgram.picture(1, "known", known.texture)
            into(sheets[0])
            lensProgram.use()
            lensProgram.set("wide", reach / width, reach / height)
            lensProgram.picture(0, "room", sheets[0].texture)
            lensProgram.picture(1, "spread", colors[0].texture)
            into(sheets[1])
            evenProgram.use()
            evenProgram.set("wide", reach / width / 3, reach / height / 3)
            evenProgram.picture(0, "picture", sheets[1].texture)
            into(sheets[2])
            return sheets[2].texture
        }

        fun compose(texture: Int, backdrop: Int, isFlipped: Boolean, amount: Float, framebuffer: Int) {
            composeProgram.use()
            composeProgram.set("flip", if (isFlipped) 1f else 0f)
            composeProgram.set("amount", amount)
            composeProgram.picture(0, "picture", texture)
            composeProgram.picture(1, "known", known.texture)
            composeProgram.picture(2, "person", colors[1].texture)
            composeProgram.picture(3, "room", colors[0].texture)
            composeProgram.picture(4, "personStray", strays[1].texture)
            composeProgram.picture(5, "roomStray", strays[0].texture)
            composeProgram.picture(6, "backdrop", backdrop)
            into(framebuffer, width, height, 1f)
        }

        private fun into(sheet: Sheet) = into(sheet.framebuffer, sheet.width, sheet.height, -1f)

        /** Fills a target with the program in use. */
        private fun into(framebuffer: Int, width: Int, height: Int, up: Float) {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer)
            GLES20.glViewport(0, 0, width, height)
            GLES20.glUniform1f(current.at("up"), up)
            GLES20.glEnableVertexAttribArray(0)
            GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 0, quad)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GLES20.glDisableVertexAttribArray(0)
        }

        private lateinit var current: Program

        private fun Program.use() {
            current = this
            GLES20.glUseProgram(id)
        }

        override fun close() {
            forgetReading()
            if (hasLaterReading) GLES20.glDeleteBuffers(1, readBuffer, 0)
            GLES20.glDeleteTextures(1, intArrayOf(found), 0)
            for (sheet in listOf(*views, *coarse, *moves, *colors, *strays, mask, spare, known, sorted) + lens.orEmpty()) sheet.close()
            for (program in programs) GLES20.glDeleteProgram(program.id)
        }
    }

    /** A pair of shaders whose only attribute is the place. */
    private class Program(vertex: String, fragment: String) {
        val id = GLES20.glCreateProgram()
        private val uniforms = HashMap<String, Int>()

        init {
            val shaders = intArrayOf(shader(GLES20.GL_VERTEX_SHADER, vertex), shader(GLES20.GL_FRAGMENT_SHADER, fragment))
            for (shader in shaders) GLES20.glAttachShader(id, shader)
            GLES20.glBindAttribLocation(id, 0, "place")
            GLES20.glLinkProgram(id)
            for (shader in shaders) GLES20.glDeleteShader(shader)
            val isLinked = IntArray(1)
            GLES20.glGetProgramiv(id, GLES20.GL_LINK_STATUS, isLinked, 0)
            check(isLinked[0] != 0) { "Backdrop shaders: ${GLES20.glGetProgramInfoLog(id)}" }
        }

        fun at(name: String): Int = uniforms.getOrPut(name) { GLES20.glGetUniformLocation(id, name) }

        fun set(name: String, value: Float) = GLES20.glUniform1f(at(name), value)

        fun set(name: String, x: Float, y: Float) = GLES20.glUniform2f(at(name), x, y)

        fun picture(unit: Int, name: String, texture: Int) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + unit)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
            GLES20.glUniform1i(at(name), unit)
        }

        private fun shader(type: Int, source: String): Int {
            val shader = GLES20.glCreateShader(type)
            GLES20.glShaderSource(shader, source)
            GLES20.glCompileShader(shader)
            val isCompiled = IntArray(1)
            GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, isCompiled, 0)
            check(isCompiled[0] != 0) { "Backdrop shader: ${GLES20.glGetShaderInfoLog(shader)}" }
            return shader
        }
    }

    private companion object {
        fun finderFor(app: Context): () -> PersonFinder = { MediaPipePersonFinder(app) }

        const val SIDE = BackdropShaders.SIDE
        const val READ_BYTES = SIDE * SIDE * 4
        const val NONE = -1
        /** Less of the picture than this is a mistake of the finder and not a person. */
        const val SOMEBODY = 0.004f
        const val FADE_NS = 250_000_000f
        const val DRAWN_SIDE = 720f
        /** The short side of the picture that is blurred. What is out of focus has no small details. */
        const val LENS_SIDE = 288f
        /** The radius of the blur in short sides, at 0% and at 100%. */
        const val LEAST_BLUR = 0.008f
        const val MOST_BLUR = 0.053f

        fun newTexture(smaller: Int): Int {
            val id = IntArray(1)
            GLES20.glGenTextures(1, id, 0)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id[0])
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, smaller)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            return id[0]
        }
    }
}
