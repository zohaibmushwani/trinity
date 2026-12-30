package com.trinity.sample.engine

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Draws a tall picture lying on its left side, for encoders that only take wide ones. The file then says
 * that players must turn it a quarter clockwise. [width] and [height] are those of the tall picture.
 */
internal class TurnedCanvas(private val width: Int, private val height: Int) : AutoCloseable {
    private val texture = IntArray(1)
    private val frame = IntArray(1)
    private val program: Int
    private val corners = ByteBuffer.allocateDirect(CORNERS.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(CORNERS)

    init {
        GLES20.glGenTextures(1, texture, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture[0])
        for (name in intArrayOf(GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_TEXTURE_MAG_FILTER)) {
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, name, GLES20.GL_NEAREST)
        }
        for (name in intArrayOf(GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_TEXTURE_WRAP_T)) {
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, name, GLES20.GL_CLAMP_TO_EDGE)
        }
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
        GLES20.glGenFramebuffers(1, frame, 0)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, frame[0])
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, texture[0], 0)
        val isReady = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        program = GLES20.glCreateProgram()
        for ((kind, source) in listOf(GLES20.GL_VERTEX_SHADER to VERTEX, GLES20.GL_FRAGMENT_SHADER to FRAGMENT)) {
            val shader = GLES20.glCreateShader(kind)
            GLES20.glShaderSource(shader, source)
            GLES20.glCompileShader(shader)
            GLES20.glAttachShader(program, shader)
            GLES20.glDeleteShader(shader)
        }
        GLES20.glLinkProgram(program)
        val linked = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linked, 0)
        check(isReady && linked[0] != 0) { "Could not turn the picture" }
    }

    /** Runs [paint], which draws the tall picture, and puts the result turned into the window. */
    fun <T> draw(paint: () -> T): T {
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, frame[0])
        val result = try { paint() } finally { GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0) }
        GLES20.glViewport(0, 0, height, width)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glUseProgram(program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture[0])
        GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uTexture"), 0)
        val place = GLES20.glGetAttribLocation(program, "aPlace")
        val from = GLES20.glGetAttribLocation(program, "aFrom")
        GLES20.glEnableVertexAttribArray(place)
        GLES20.glEnableVertexAttribArray(from)
        corners.position(0)
        GLES20.glVertexAttribPointer(place, 2, GLES20.GL_FLOAT, false, 16, corners)
        corners.position(2)
        GLES20.glVertexAttribPointer(from, 2, GLES20.GL_FLOAT, false, 16, corners)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(place)
        GLES20.glDisableVertexAttribArray(from)
        return result
    }

    override fun close() {
        GLES20.glDeleteProgram(program)
        GLES20.glDeleteFramebuffers(1, frame, 0)
        GLES20.glDeleteTextures(1, texture, 0)
    }

    private companion object {
        /** x, y on the window and the point of the tall picture that belongs there. */
        val CORNERS = floatArrayOf(
            -1f, -1f, 0f, 1f,
            1f, -1f, 0f, 0f,
            -1f, 1f, 1f, 1f,
            1f, 1f, 1f, 0f
        )
        const val VERTEX = "attribute vec2 aPlace; attribute vec2 aFrom; varying vec2 vFrom;" +
            "void main() { gl_Position = vec4(aPlace, 0.0, 1.0); vFrom = aFrom; }"
        const val FRAGMENT = "precision highp float; varying vec2 vFrom; uniform sampler2D uTexture;" +
            "void main() { gl_FragColor = texture2D(uTexture, vFrom); }"
    }
}
