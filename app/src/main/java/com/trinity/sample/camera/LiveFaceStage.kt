package com.trinity.sample.camera

import android.content.Context
import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLES30
import android.opengl.GLUtils
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.Executors
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Finds faces in the camera's own texture and draws on them. The search runs on another thread and is always about a
 * picture that is a few frames old; [FaceTracker] works out where the face is by now.
 */
class LiveFaceStage internal constructor(private val makeFinder: () -> FaceFinder) : FaceStage {
    constructor(context: Context) : this(finderFor(context.applicationContext))

    private val _status = MutableStateFlow(FaceStatus.OFF)
    /** Whether there is a face. Can be read from any thread. */
    val status: StateFlow<FaceStatus> = _status

    private var search: FaceSearch? = null
    private val tracker = FaceTracker()
    private val mesh = StickerMesh()
    private val mask = SkinMask()
    private val makeupMesh = MakeupMesh()
    private val sheets = Sheets()

    private var gl: Gl? = null
    /** The graphics chip did not take the shaders. */
    private var isBroken = false
    private var startNs = 0L
    private var lastNs = 0L
    private var hasAnswer = false
    private var lastFaceNs = 0L

    override fun draw(texture: Int, width: Int, height: Int, timeNs: Long, look: FaceLook, framebuffer: Int): Boolean {
        val effect = if (look.effectId == null) null else FaceEffects.find(look.effectId)
        val smooth = look.smooth.coerceIn(0f, 1f)
        val bright = look.bright.coerceIn(0f, 1f)
        val strength = look.makeupStrength.coerceIn(0f, 1f)
        val makeup = if (strength > 0f) Makeup.find(look.makeupId) else null
        val hasSkin = smooth > 0f || bright > 0f
        if (effect == null && makeup == null && !hasSkin || width <= 0 || height <= 0 || !makeGl()) {
            if (isBroken) _status.value = if (look.isOn) FaceStatus.NOT_ON_THIS_PHONE else FaceStatus.OFF else rest()
            leave(width, height, framebuffer)
            return false
        }
        val search = search ?: FaceSearch(makeFinder).also { search = it }
        // The camera was closed for a while, or its clock is another one: nothing known about faces is still true.
        if (startNs == 0L || timeNs < lastNs || timeNs - lastNs > 1_000_000_000L) {
            tracker.clear()
            startNs = timeNs
            lastFaceNs = timeNs
        }
        lastNs = timeNs

        val gl = checkNotNull(gl)
        gl.prepare(width, height)
        gl.shrink(texture)
        if (search.isDone) {
            tracker.add(search.found, timeNs)
            hasAnswer = true
            search.release()
        }
        if (search.isIdle) search.setSize(gl.smallWidth, gl.smallHeight)
        if (!search.isBroken) gl.read(search, timeNs)
        tracker.moveTo(timeNs)
        report(search, timeNs)

        val isReady = effect != null && sheets.isReady(effect)
        val isDrawn = tracker.hasFace && (hasSkin || makeup != null || isReady)
        if (isDrawn) {
            val ratio = height / width.toFloat()
            if (hasSkin) gl.smooth(ratio, bright > 0f)
            gl.copy(texture, framebuffer)
            if (hasSkin) gl.addSkin(texture, smooth, bright)
            if (makeup != null) gl.makeUp(texture, makeup, strength, ratio)
            if (effect != null && isReady) {
                mesh.clear()
                val seconds = (timeNs - startNs) / 1e9f
                // Things do not glow in a dark room.
                val light = (0.5f + 1.15f * tracker.light).coerceAtMost(1f)
                for (face in tracker.faces) if (!face.isFree) mesh.add(effect, face, seconds, light, ratio)
                gl.wear(sheets.texture)
            }
        }
        leave(width, height, framebuffer)
        return isDrawn
    }

    private fun makeGl(): Boolean {
        if (gl == null && !isBroken) try {
            gl = Gl()
        } catch (e: IllegalStateException) {
            Log.w("Faces", "This phone cannot draw on faces", e)
            isBroken = true
        }
        return !isBroken
    }

    /** Nothing is chosen: the finder stays loaded, but does not work. */
    private fun rest() {
        if (_status.value == FaceStatus.OFF) return
        tracker.clear()
        gl?.forgetReading()
        search?.let { if (it.isDone) it.release() }
        hasAnswer = false
        startNs = 0L
        _status.value = FaceStatus.OFF
    }

    private fun report(search: FaceSearch, timeNs: Long) {
        if (tracker.hasFace) lastFaceNs = timeNs
        val now = when {
            search.isBroken -> FaceStatus.NOT_ON_THIS_PHONE
            tracker.hasFace -> FaceStatus.FACE
            !hasAnswer -> FaceStatus.GETTING_READY
            // A face that is gone for a blink is not worth a word.
            timeNs - lastFaceNs < 700_000_000L -> return
            else -> FaceStatus.NO_FACE
        }
        if (now != _status.value) _status.value = now
    }

    private fun leave(width: Int, height: Int, framebuffer: Int) {
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glDisable(GLES20.GL_SCISSOR_TEST)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glUseProgram(0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer)
        GLES20.glViewport(0, 0, width, height)
    }

    override fun close() {
        search?.close()
        search = null
        sheets.close()
        gl?.close()
        gl = null
        tracker.clear()
        _status.value = FaceStatus.OFF
    }

    /** Draws the sheet of an effect on another thread and keeps the last few. */
    private inner class Sheets : AutoCloseable {
        var texture = 0
            private set
        private var shown: FaceEffect? = null
        @Volatile private var wanted: FaceEffect? = null
        private val painter = Executors.newSingleThreadExecutor()
        private val painted = object : LinkedHashMap<String, Bitmap>(8, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>) = size > 4
        }

        /** Whether [texture] holds [effect] now. */
        fun isReady(effect: FaceEffect): Boolean {
            if (shown === effect) return true
            val bitmap = synchronized(painted) { painted[effect.id] }
            if (bitmap == null) {
                if (wanted !== effect) {
                    wanted = effect
                    painter.execute {
                        // Someone who taps through the effects does not wait for those passed by.
                        if (wanted === effect) effect.sheet.paint().let { synchronized(painted) { painted[effect.id] = it } }
                    }
                }
                return false
            }
            wanted = null
            if (texture == 0) texture = newTexture(GLES20.GL_LINEAR_MIPMAP_LINEAR)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
            shown = effect
            return true
        }

        override fun close() {
            wanted = null
            painter.shutdown()
            if (texture != 0) GLES20.glDeleteTextures(1, intArrayOf(texture), 0)
            texture = 0
            shown = null
        }
    }

    /** Everything that lives in the OpenGL context. */
    private inner class Gl : AutoCloseable {
        var smallWidth = 0
            private set
        var smallHeight = 0
            private set
        private var fullWidth = 0
        private var fullHeight = 0

        private val copyProgram = Program(FaceShaders.PLACE, FaceShaders.COPY, "place")
        private val shrinkProgram = Program(FaceShaders.PLACE, FaceShaders.SHRINK, "place")
        private val smoothProgram = Program(FaceShaders.PLACE, FaceShaders.SMOOTH, "place")
        private val skinProgram = Program(FaceShaders.PLACE, FaceShaders.SKIN, "place")
        private val maskProgram = Program(FaceShaders.MASK_PLACE, FaceShaders.MASK, "place")
        private val makeupProgram = Program(FaceShaders.MAKEUP_PLACE, FaceShaders.MAKEUP, "place", "gain")
        private val stickerProgram = Program(FaceShaders.STICKER_PLACE, FaceShaders.STICKER, "place", "inSheet", "tone")

        /**
         * Small pictures, top row first: as the camera sees; half smoothed, with the whole faces in its alpha; smooth, with
         * the skin that is smoothed in its alpha.
         */
        private val textures = IntArray(3)
        private val framebuffers = IntArray(3)

        private val quad = floats(8)
        private val quadCorners = FloatArray(8)
        private val maskCorners = floats(mask.corners.size)
        private val makeupCorners = floats(makeupMesh.corners.size)
        private val places = floats(mesh.places.size)
        private val pictures = floats(mesh.pictures.size)
        private val tones = floats(mesh.tones.size)

        /** OpenGL ES 3 can copy a picture out of the graphics chip while it works on; with 2 we have to wait for it. */
        private val hasLaterReading = GLES20.glGetString(GLES20.GL_VERSION).orEmpty().let { Regex("OpenGL ES (\\d)").find(it)?.groupValues?.get(1)?.toInt() ?: 2 } >= 3
        private val readBuffer = IntArray(1)
        private var fence = 0L
        private var readNs = 0L

        init {
            GLES20.glGenFramebuffers(3, framebuffers, 0)
            for (i in 0..2) textures[i] = newTexture(GLES20.GL_LINEAR)
            if (hasLaterReading) GLES20.glGenBuffers(1, readBuffer, 0)
        }

        /** Makes the small pictures when the size of the camera's picture is new. */
        fun prepare(width: Int, height: Int) {
            GLES20.glDisable(GLES20.GL_SCISSOR_TEST)
            GLES20.glDisable(GLES20.GL_DEPTH_TEST)
            GLES20.glDisable(GLES20.GL_CULL_FACE)
            GLES20.glDisable(GLES20.GL_BLEND)
            GLES20.glColorMask(true, true, true, true)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
            if (width == fullWidth && height == fullHeight) return
            fullWidth = width
            fullHeight = height
            val scale = (SHORT_SIDE / minOf(width, height)).coerceAtMost(1f)
            smallWidth = (width * scale).roundToInt().coerceAtLeast(1)
            smallHeight = (height * scale).roundToInt().coerceAtLeast(1)
            forgetReading()
            for (i in 0..2) {
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[i])
                GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, smallWidth, smallHeight, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
                GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffers[i])
                GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, textures[i], 0)
            }
            if (hasLaterReading) {
                GLES20.glBindBuffer(GLES30.GL_PIXEL_PACK_BUFFER, readBuffer[0])
                GLES20.glBufferData(GLES30.GL_PIXEL_PACK_BUFFER, smallWidth * smallHeight * 4, null, GLES30.GL_STREAM_READ)
                GLES20.glBindBuffer(GLES30.GL_PIXEL_PACK_BUFFER, 0)
            }
        }

        fun shrink(texture: Int) {
            into(0)
            shrinkProgram.use()
            GLES20.glUniform1f(shrinkProgram.at("up"), -1f)
            GLES20.glUniform2f(shrinkProgram.at("step"), 0.25f / smallWidth, 0.25f / smallHeight)
            bind(0, texture, shrinkProgram.at("picture"))
            whole()
        }

        /** Hands the newest small picture to [search] when it is free. */
        fun read(search: FaceSearch, timeNs: Long) {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffers[0])
            if (!hasLaterReading) {
                if (!search.isIdle) return
                search.picture.rewind()
                GLES20.glReadPixels(0, 0, smallWidth, smallHeight, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, search.picture)
                search.start(timeNs)
                return
            }
            GLES20.glBindBuffer(GLES30.GL_PIXEL_PACK_BUFFER, readBuffer[0])
            if (fence != 0L) {
                val answer = GLES30.glClientWaitSync(fence, 0, 0)
                if (answer == GLES30.GL_ALREADY_SIGNALED || answer == GLES30.GL_CONDITION_SATISFIED) {
                    if (search.isIdle) {
                        val size = smallWidth * smallHeight * 4
                        val pixels = GLES30.glMapBufferRange(GLES30.GL_PIXEL_PACK_BUFFER, 0, size, GLES30.GL_MAP_READ_BIT) as? ByteBuffer
                        if (pixels != null) {
                            search.picture.rewind()
                            search.picture.put(pixels)
                            GLES30.glUnmapBuffer(GLES30.GL_PIXEL_PACK_BUFFER)
                            search.start(readNs)
                        }
                    }
                    forgetReading()
                }
            }
            // Read ahead while the finder is busy, so that it never starts with an old picture.
            if (fence == 0L) {
                GLES30.glReadPixels(0, 0, smallWidth, smallHeight, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, 0)
                fence = GLES30.glFenceSync(GLES30.GL_SYNC_GPU_COMMANDS_COMPLETE, 0)
                readNs = timeNs
            }
            GLES20.glBindBuffer(GLES30.GL_PIXEL_PACK_BUFFER, 0)
        }

        fun forgetReading() {
            if (fence != 0L) GLES30.glDeleteSync(fence)
            fence = 0L
        }

        /** Smooths the faces in the small picture and writes the masks. */
        fun smooth(ratio: Float, isBright: Boolean) {
            val faces = tracker.faces
            into(1)
            smoothProgram.use()
            GLES20.glUniform1f(smoothProgram.at("up"), -1f)
            GLES20.glUniform1f(smoothProgram.at("isLast"), 0f)
            bind(0, textures[0], smoothProgram.at("picture"))
            for (face in faces) if (!face.isFree) {
                GLES20.glUniform2f(smoothProgram.at("step"), face.pose.size * REACH, 0f)
                around(face, 1.15f, ratio)
            }

            into(2)
            GLES20.glClearColor(0f, 0f, 0f, 0f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            GLES20.glEnable(GLES20.GL_BLEND)
            maskProgram.use()
            mask.clear()
            for (face in faces) if (!face.isFree) mask.addFace(face, ratio)
            val faceCorners = mask.count
            for (face in faces) if (!face.isFree) mask.addHoles(face, ratio)
            maskCorners.position(0)
            maskCorners.put(mask.corners, 0, mask.count * 3).position(0)
            pointer(maskProgram.places[0], 3, maskCorners)
            GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, faceCorners)
            GLES20.glBlendFunc(GLES20.GL_ZERO, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, faceCorners, mask.count - faceCorners)
            GLES20.glDisableVertexAttribArray(maskProgram.places[0])

            smoothProgram.use()
            GLES20.glUniform1f(smoothProgram.at("isLast"), 1f)
            bind(0, textures[1], smoothProgram.at("picture"))
            // The colour is replaced, the mask is multiplied with how much a spot looks like skin.
            GLES20.glBlendFuncSeparate(GLES20.GL_ONE, GLES20.GL_ZERO, GLES20.GL_ZERO, GLES20.GL_SRC_ALPHA)
            for (face in faces) if (!face.isFree) {
                GLES20.glUniform2f(smoothProgram.at("step"), 0f, face.pose.size * REACH / ratio)
                GLES20.glUniform3f(smoothProgram.at("skin"), face.colors[0], face.colors[1], face.colors[2])
                around(face, 1.05f, ratio)
            }

            if (isBright) {
                into(1)
                GLES20.glColorMask(false, false, false, true)
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
                maskProgram.use()
                pointer(maskProgram.places[0], 3, maskCorners)
                GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, faceCorners)
                GLES20.glDisableVertexAttribArray(maskProgram.places[0])
                GLES20.glColorMask(true, true, true, true)
            }
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        fun copy(texture: Int, framebuffer: Int) {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer)
            GLES20.glViewport(0, 0, fullWidth, fullHeight)
            copyProgram.use()
            GLES20.glUniform1f(copyProgram.at("up"), 1f)
            bind(0, texture, copyProgram.at("picture"))
            whole()
        }

        fun addSkin(texture: Int, amount: Float, bright: Float) {
            skinProgram.use()
            GLES20.glUniform1f(skinProgram.at("up"), 1f)
            GLES20.glUniform1f(skinProgram.at("amount"), amount * STRONGEST)
            GLES20.glUniform1f(skinProgram.at("bright"), bright)
            bind(1, textures[0], skinProgram.at("before"))
            bind(2, textures[2], skinProgram.at("after"))
            bind(3, textures[1], skinProgram.at("face"))
            bind(0, texture, skinProgram.at("picture"))
            val ratio = fullHeight / fullWidth.toFloat()
            for (face in tracker.faces) if (!face.isFree) {
                GLES20.glUniform3f(skinProgram.at("skin"), face.colors[0], face.colors[1], face.colors[2])
                around(face, 1f, ratio)
            }
            for (unit in 3 downTo 1) {
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + unit)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
            }
        }

        fun makeUp(texture: Int, makeup: Makeup, strength: Float, ratio: Float) {
            makeupProgram.use()
            bind(1, textures[0], makeupProgram.at("before"))
            bind(0, texture, makeupProgram.at("picture"))
            GLES20.glEnable(GLES20.GL_BLEND)
            // Twice the drawn colour times the picture: 0.5 leaves it as it is, so makeup can also be lighter than the skin.
            GLES20.glBlendFuncSeparate(GLES20.GL_DST_COLOR, GLES20.GL_SRC_COLOR, GLES20.GL_ZERO, GLES20.GL_ONE)
            for (face in tracker.faces) if (!face.isFree) {
                makeupMesh.clear()
                makeupMesh.add(makeup, face, strength, ratio)
                makeupCorners.position(0)
                makeupCorners.put(makeupMesh.corners, 0, makeupMesh.count * MakeupMesh.SIZE)
                makeupCorners.position(0)
                pointer(makeupProgram.places[0], 4, makeupCorners, MakeupMesh.SIZE * 4)
                makeupCorners.position(4)
                pointer(makeupProgram.places[1], 3, makeupCorners, MakeupMesh.SIZE * 4)
                GLES20.glUniform3f(makeupProgram.at("skin"), face.colors[0], face.colors[1], face.colors[2])
                GLES20.glUniform3f(makeupProgram.at("lips"), face.colors[3], face.colors[4], face.colors[5])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, makeupMesh.count)
            }
            GLES20.glDisable(GLES20.GL_BLEND)
            for (place in makeupProgram.places) GLES20.glDisableVertexAttribArray(place)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        }

        fun wear(sheet: Int) {
            if (mesh.corners == 0) return
            stickerProgram.use()
            bind(0, sheet, stickerProgram.at("sheet"))
            fill(places, mesh.places)
            fill(pictures, mesh.pictures)
            fill(tones, mesh.tones)
            pointer(stickerProgram.places[0], 2, places)
            pointer(stickerProgram.places[1], 2, pictures)
            pointer(stickerProgram.places[2], 2, tones)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.corners)
            GLES20.glDisable(GLES20.GL_BLEND)
            for (place in stickerProgram.places) GLES20.glDisableVertexAttribArray(place)
        }

        private fun fill(buffer: FloatBuffer, from: FloatArray) {
            buffer.position(0)
            buffer.put(from, 0, mesh.corners * 2).position(0)
        }

        private fun into(small: Int) {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffers[small])
            GLES20.glViewport(0, 0, smallWidth, smallHeight)
        }

        private fun bind(unit: Int, texture: Int, uniform: Int) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + unit)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
            GLES20.glUniform1i(uniform, unit)
        }

        private fun pointer(place: Int, size: Int, values: FloatBuffer, stride: Int = 0) {
            GLES20.glEnableVertexAttribArray(place)
            GLES20.glVertexAttribPointer(place, size, GLES20.GL_FLOAT, false, stride, values)
        }

        private fun whole() = box(0f, 0f, 1f, 1f)

        /** The part of the picture with [face] in it, whichever way it is turned. */
        private fun around(face: TrackedFace, grow: Float, ratio: Float) {
            var left = 1f; var top = 1f; var right = 0f; var bottom = 0f
            val pose = face.pose
            val head = face.head
            for (i in FaceMap.oval) {
                val x = pose.pictureX(head[i * 3], head[i * 3 + 1], head[i * 3 + 2])
                val y = pose.pictureY(head[i * 3], head[i * 3 + 1], head[i * 3 + 2]) / ratio
                left = minOf(left, x); right = maxOf(right, x); top = minOf(top, y); bottom = maxOf(bottom, y)
            }
            val more = pose.size * (0.04f + (grow - 1f))
            box((left - more).coerceAtLeast(0f), (top - more / ratio).coerceAtLeast(0f), (right + more).coerceAtMost(1f), (bottom + more / ratio).coerceAtMost(1f))
        }

        /** Draws with the program in use, whose first attribute is the place. */
        private fun box(left: Float, top: Float, right: Float, bottom: Float) {
            if (right <= left || bottom <= top) return
            quadCorners[0] = left; quadCorners[1] = top; quadCorners[2] = right; quadCorners[3] = top
            quadCorners[4] = left; quadCorners[5] = bottom; quadCorners[6] = right; quadCorners[7] = bottom
            quad.position(0)
            quad.put(quadCorners).position(0)
            pointer(PLACE, 2, quad)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GLES20.glDisableVertexAttribArray(PLACE)
        }

        override fun close() {
            forgetReading()
            if (hasLaterReading) GLES20.glDeleteBuffers(1, readBuffer, 0)
            GLES20.glDeleteFramebuffers(3, framebuffers, 0)
            GLES20.glDeleteTextures(3, textures, 0)
            for (program in arrayOf(copyProgram, shrinkProgram, smoothProgram, skinProgram, maskProgram, makeupProgram, stickerProgram)) program.close()
        }
    }

    /** A pair of shaders. [names] are its attributes; the first is always at [PLACE]. */
    private class Program(vertex: String, fragment: String, vararg names: String) : AutoCloseable {
        private val id = GLES20.glCreateProgram()
        val places = IntArray(names.size) { it }
        private val uniforms = HashMap<String, Int>()

        init {
            val shaders = intArrayOf(shader(GLES20.GL_VERTEX_SHADER, vertex), shader(GLES20.GL_FRAGMENT_SHADER, fragment))
            for (shader in shaders) GLES20.glAttachShader(id, shader)
            names.forEachIndexed { i, name -> GLES20.glBindAttribLocation(id, i, name) }
            GLES20.glLinkProgram(id)
            for (shader in shaders) GLES20.glDeleteShader(shader)
            val isLinked = IntArray(1)
            GLES20.glGetProgramiv(id, GLES20.GL_LINK_STATUS, isLinked, 0)
            check(isLinked[0] != 0) { "Face shaders: ${GLES20.glGetProgramInfoLog(id)}" }
        }

        fun use() = GLES20.glUseProgram(id)

        fun at(name: String): Int = uniforms.getOrPut(name) { GLES20.glGetUniformLocation(id, name) }

        override fun close() = GLES20.glDeleteProgram(id)

        private fun shader(type: Int, source: String): Int {
            val shader = GLES20.glCreateShader(type)
            GLES20.glShaderSource(shader, source)
            GLES20.glCompileShader(shader)
            val isCompiled = IntArray(1)
            GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, isCompiled, 0)
            check(isCompiled[0] != 0) { "Face shader: ${GLES20.glGetShaderInfoLog(shader)}" }
            return shader
        }
    }

    private companion object {
        fun finderFor(app: Context): () -> FaceFinder = { MediaPipeFinder(app) }

        /** The short side of the picture that is searched and smoothed. */
        const val SHORT_SIDE = 360f
        const val PLACE = 0
        /** How far one step of the smoothing goes, in face widths. */
        const val REACH = 0.011f
        /** 100% on the slider. Skin without any change of light in it looks like plastic. */
        const val STRONGEST = 0.8f

        fun floats(count: Int): FloatBuffer = ByteBuffer.allocateDirect(count * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()

        fun newTexture(small: Int): Int {
            val id = IntArray(1)
            GLES20.glGenTextures(1, id, 0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id[0])
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, small)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            return id[0]
        }
    }
}
