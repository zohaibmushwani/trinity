@file:Suppress("FunctionName", "unused")

package com.trinity.sample

import android.graphics.Bitmap
import android.graphics.Color
import android.opengl.GLES20
import android.opengl.GLES30
import android.opengl.GLUtils
import java.io.File
import java.nio.Buffer
import java.nio.ByteBuffer
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements

/** OpenGL ES of this computer, see host_gles_jni.cc. */
internal object HostGl {
    private val isLoaded: Boolean by lazy {
        val library = File("build/host_gles/libhostgles.so").absoluteFile
        val source = File("src/test/cpp/host_gles_jni.cc")
        val include = File(System.getProperty("java.home"), "include")
        runCatching {
            library.parentFile!!.mkdirs()
            val build = ProcessBuilder(
                "g++", "-std=c++20", "-O1", "-shared", "-fPIC", "-I$include", "-I$include/linux", source.path, "-lEGL", "-lGLESv2", "-o", library.path
            ).inheritIO().start()
            check(build.waitFor() == 0)
            System.load(library.path)
        }.isSuccess
    }

    /** False on a computer without g++, EGL or Mesa. */
    fun begin(): Boolean = isLoaded && start(16, 16)

    external fun ActiveTexture(a: Int)
    external fun Clear(a: Int)
    external fun CompileShader(a: Int)
    external fun DeleteProgram(a: Int)
    external fun DeleteShader(a: Int)
    external fun Disable(a: Int)
    external fun DisableVertexAttribArray(a: Int)
    external fun Enable(a: Int)
    external fun EnableVertexAttribArray(a: Int)
    external fun GenerateMipmap(a: Int)
    external fun LinkProgram(a: Int)
    external fun UseProgram(a: Int)
    external fun AttachShader(a: Int, b: Int)
    external fun BindBuffer(a: Int, b: Int)
    external fun BindFramebuffer(a: Int, b: Int)
    external fun BindTexture(a: Int, b: Int)
    external fun BlendFunc(a: Int, b: Int)
    external fun Uniform1i(a: Int, b: Int)
    external fun CreateProgram(): Int
    external fun CreateShader(a: Int): Int
    external fun BlendFuncSeparate(a: Int, b: Int, c: Int, d: Int)
    external fun Viewport(a: Int, b: Int, c: Int, d: Int)
    external fun ColorMask(r: Boolean, g: Boolean, b: Boolean, a: Boolean)
    external fun ClearColor(r: Float, g: Float, b: Float, a: Float)
    external fun DrawArrays(a: Int, b: Int, c: Int)
    external fun TexParameteri(a: Int, b: Int, c: Int)
    external fun FramebufferTexture2D(a: Int, b: Int, c: Int, d: Int, e: Int)
    external fun BufferData(a: Int, size: Int, data: Buffer?, usage: Int)
    external fun TexImage2D(a: Int, b: Int, c: Int, w: Int, h: Int, d: Int, e: Int, f: Int, data: Buffer?)
    external fun Uniform1f(at: Int, a: Float)
    external fun Uniform2f(at: Int, a: Float, b: Float)
    external fun Uniform3f(at: Int, a: Float, b: Float, c: Float)
    external fun VertexAttribPointer(at: Int, size: Int, type: Int, n: Boolean, stride: Int, data: Buffer?, from: Int)
    external fun ReadPixels(x: Int, y: Int, w: Int, h: Int, f: Int, t: Int, data: Buffer?)
    external fun BindAttribLocation(a: Int, b: Int, name: String)
    external fun GetUniformLocation(a: Int, name: String): Int
    external fun ShaderSource(a: Int, source: String)
    external fun GetString(a: Int): String
    external fun GetProgramInfoLog(a: Int): String
    external fun GetShaderInfoLog(a: Int): String
    external fun GenBuffers(n: Int, ids: IntArray)
    external fun GenFramebuffers(n: Int, ids: IntArray)
    external fun GenTextures(n: Int, ids: IntArray)
    external fun DeleteBuffers(n: Int, ids: IntArray)
    external fun DeleteFramebuffers(n: Int, ids: IntArray)
    external fun DeleteTextures(n: Int, ids: IntArray)
    external fun GetProgramiv(id: Int, what: Int): Int
    external fun GetShaderiv(id: Int, what: Int): Int
    external fun GetIntegerv(what: Int): Int
    external fun start(w: Int, h: Int): Boolean
    external fun error(): Int
    external fun FenceSync(what: Int, flags: Int): Long
    external fun ClientWaitSync(sync: Long, flags: Int, wait: Long): Int
    external fun DeleteSync(sync: Long)
    external fun ReadPixelsLater(x: Int, y: Int, w: Int, h: Int, f: Int, t: Int, at: Int)
    external fun MapBufferRange(target: Int, from: Int, size: Int, access: Int): ByteBuffer?
    external fun UnmapBuffer(target: Int): Boolean
}

/** Sends the calls of the app's own code to [HostGl]. */
@Implements(GLES20::class)
internal object HostGles20 {
    @Implementation @JvmStatic fun glActiveTexture(a: Int) = HostGl.ActiveTexture(a)
    @Implementation @JvmStatic fun glClear(a: Int) = HostGl.Clear(a)
    @Implementation @JvmStatic fun glCompileShader(a: Int) = HostGl.CompileShader(a)
    @Implementation @JvmStatic fun glDeleteProgram(a: Int) = HostGl.DeleteProgram(a)
    @Implementation @JvmStatic fun glDeleteShader(a: Int) = HostGl.DeleteShader(a)
    @Implementation @JvmStatic fun glDisable(a: Int) = HostGl.Disable(a)
    @Implementation @JvmStatic fun glDisableVertexAttribArray(a: Int) = HostGl.DisableVertexAttribArray(a)
    @Implementation @JvmStatic fun glEnable(a: Int) = HostGl.Enable(a)
    @Implementation @JvmStatic fun glEnableVertexAttribArray(a: Int) = HostGl.EnableVertexAttribArray(a)
    @Implementation @JvmStatic fun glGenerateMipmap(a: Int) = HostGl.GenerateMipmap(a)
    @Implementation @JvmStatic fun glLinkProgram(a: Int) = HostGl.LinkProgram(a)
    @Implementation @JvmStatic fun glUseProgram(a: Int) = HostGl.UseProgram(a)
    @Implementation @JvmStatic fun glAttachShader(a: Int, b: Int) = HostGl.AttachShader(a, b)
    @Implementation @JvmStatic fun glBindBuffer(a: Int, b: Int) = HostGl.BindBuffer(a, b)
    @Implementation @JvmStatic fun glBindFramebuffer(a: Int, b: Int) = HostGl.BindFramebuffer(a, b)
    @Implementation @JvmStatic fun glBindTexture(a: Int, b: Int) = HostGl.BindTexture(a, b)
    @Implementation @JvmStatic fun glBlendFunc(a: Int, b: Int) = HostGl.BlendFunc(a, b)
    @Implementation @JvmStatic fun glUniform1i(a: Int, b: Int) = HostGl.Uniform1i(a, b)
    @Implementation @JvmStatic fun glCreateProgram(): Int = HostGl.CreateProgram()
    @Implementation @JvmStatic fun glCreateShader(a: Int): Int = HostGl.CreateShader(a)
    @Implementation @JvmStatic fun glBlendFuncSeparate(a: Int, b: Int, c: Int, d: Int) = HostGl.BlendFuncSeparate(a, b, c, d)
    @Implementation @JvmStatic fun glViewport(a: Int, b: Int, c: Int, d: Int) = HostGl.Viewport(a, b, c, d)
    @Implementation @JvmStatic fun glColorMask(r: Boolean, g: Boolean, b: Boolean, a: Boolean) = HostGl.ColorMask(r, g, b, a)
    @Implementation @JvmStatic fun glClearColor(r: Float, g: Float, b: Float, a: Float) = HostGl.ClearColor(r, g, b, a)
    @Implementation @JvmStatic fun glDrawArrays(a: Int, b: Int, c: Int) = HostGl.DrawArrays(a, b, c)
    @Implementation @JvmStatic fun glTexParameteri(a: Int, b: Int, c: Int) = HostGl.TexParameteri(a, b, c)
    @Implementation @JvmStatic fun glFramebufferTexture2D(a: Int, b: Int, c: Int, d: Int, e: Int) = HostGl.FramebufferTexture2D(a, b, c, d, e)
    @Implementation @JvmStatic fun glBufferData(a: Int, size: Int, data: Buffer?, usage: Int) = HostGl.BufferData(a, size, data, usage)
    @Implementation @JvmStatic fun glTexImage2D(a: Int, b: Int, c: Int, w: Int, h: Int, d: Int, e: Int, f: Int, data: Buffer?) = HostGl.TexImage2D(a, b, c, w, h, d, e, f, data)
    @Implementation @JvmStatic fun glUniform1f(at: Int, a: Float) = HostGl.Uniform1f(at, a)
    @Implementation @JvmStatic fun glUniform2f(at: Int, a: Float, b: Float) = HostGl.Uniform2f(at, a, b)
    @Implementation @JvmStatic fun glUniform3f(at: Int, a: Float, b: Float, c: Float) = HostGl.Uniform3f(at, a, b, c)
    @Implementation @JvmStatic fun glVertexAttribPointer(at: Int, size: Int, type: Int, n: Boolean, stride: Int, data: Buffer?) = HostGl.VertexAttribPointer(at, size, type, n, stride, data, data!!.position() * 4)
    @Implementation @JvmStatic fun glReadPixels(x: Int, y: Int, w: Int, h: Int, f: Int, t: Int, data: Buffer?) = HostGl.ReadPixels(x, y, w, h, f, t, data)
    @Implementation @JvmStatic fun glBindAttribLocation(a: Int, b: Int, name: String) = HostGl.BindAttribLocation(a, b, name)
    @Implementation @JvmStatic fun glGetUniformLocation(a: Int, name: String): Int = HostGl.GetUniformLocation(a, name)
    @Implementation @JvmStatic fun glShaderSource(a: Int, source: String) = HostGl.ShaderSource(a, source)
    @Implementation @JvmStatic fun glGetString(a: Int): String = HostGl.GetString(a)
    @Implementation @JvmStatic fun glGetProgramInfoLog(a: Int): String = HostGl.GetProgramInfoLog(a)
    @Implementation @JvmStatic fun glGetShaderInfoLog(a: Int): String = HostGl.GetShaderInfoLog(a)
    @Implementation @JvmStatic fun glGenBuffers(n: Int, ids: IntArray, at: Int) = HostGl.GenBuffers(n, ids)
    @Implementation @JvmStatic fun glGenFramebuffers(n: Int, ids: IntArray, at: Int) = HostGl.GenFramebuffers(n, ids)
    @Implementation @JvmStatic fun glGenTextures(n: Int, ids: IntArray, at: Int) = HostGl.GenTextures(n, ids)
    @Implementation @JvmStatic fun glDeleteBuffers(n: Int, ids: IntArray, at: Int) = HostGl.DeleteBuffers(n, ids)
    @Implementation @JvmStatic fun glDeleteFramebuffers(n: Int, ids: IntArray, at: Int) = HostGl.DeleteFramebuffers(n, ids)
    @Implementation @JvmStatic fun glDeleteTextures(n: Int, ids: IntArray, at: Int) = HostGl.DeleteTextures(n, ids)
    @Implementation @JvmStatic fun glGetProgramiv(id: Int, what: Int, out: IntArray, at: Int) { out[at] = HostGl.GetProgramiv(id, what) }
    @Implementation @JvmStatic fun glGetShaderiv(id: Int, what: Int, out: IntArray, at: Int) { out[at] = HostGl.GetShaderiv(id, what) }
    @Implementation @JvmStatic fun glGetIntegerv(what: Int, out: IntArray, at: Int) { out[at] = HostGl.GetIntegerv(what) }
    @Implementation @JvmStatic fun glGetError() = HostGl.error()
}

@Implements(GLES30::class)
internal object HostGles30 {
    @Implementation @JvmStatic fun glFenceSync(what: Int, flags: Int) = HostGl.FenceSync(what, flags)
    @Implementation @JvmStatic fun glClientWaitSync(sync: Long, flags: Int, wait: Long) = HostGl.ClientWaitSync(sync, flags, wait)
    @Implementation @JvmStatic fun glDeleteSync(sync: Long) = HostGl.DeleteSync(sync)
    @Implementation @JvmStatic fun glReadPixels(x: Int, y: Int, w: Int, h: Int, f: Int, t: Int, at: Int) = HostGl.ReadPixelsLater(x, y, w, h, f, t, at)
    @Implementation @JvmStatic fun glMapBufferRange(target: Int, from: Int, size: Int, access: Int): Buffer? = HostGl.MapBufferRange(target, from, size, access)
    @Implementation @JvmStatic fun glUnmapBuffer(target: Int) = HostGl.UnmapBuffer(target)
}

@Implements(GLUtils::class)
internal object HostGlUtils {
    @Implementation @JvmStatic
    fun texImage2D(target: Int, level: Int, bitmap: Bitmap, border: Int) {
        HostGl.TexImage2D(target, level, GLES20.GL_RGBA, bitmap.width, bitmap.height, border, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, bitmap.rgba())
    }
}

/** The pixels as on a phone. On this computer a bitmap has blue first. */
internal fun Bitmap.rgba(): ByteBuffer = ByteBuffer.allocateDirect(byteCount).also { copyPixelsToBuffer(it); swapRedAndBlue(it) }

internal fun rgbaBitmap(width: Int, height: Int, pixels: ByteBuffer): Bitmap =
    Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply { swapRedAndBlue(pixels); copyPixelsFromBuffer(pixels) }

private fun swapRedAndBlue(pixels: ByteBuffer) {
    val probe = ByteBuffer.allocate(4)
    Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).apply { setPixel(0, 0, Color.RED) }.copyPixelsToBuffer(probe)
    if (probe.get(0) == 0.toByte()) for (i in 0 until pixels.capacity() step 4) {
        val red = pixels.get(i)
        pixels.put(i, pixels.get(i + 2))
        pixels.put(i + 2, red)
    }
    pixels.rewind()
}
