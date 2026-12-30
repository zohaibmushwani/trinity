package com.trinity.sample.engine

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.view.Surface

/** An OpenGL context and the surface it draws to. Use it from one thread only. */
internal class EglCore : AutoCloseable {
    private val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
    private val config: EGLConfig
    private val context: android.opengl.EGLContext
    /** A tiny surface, so the context works while there is no window. */
    private val idle: EGLSurface
    private var window: EGLSurface? = null

    init {
        val version = IntArray(2)
        check(EGL14.eglInitialize(display, version, 0, version, 1)) { "Could not start OpenGL" }
        val attributes = intArrayOf(
            EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT,
            EGLExt.EGL_RECORDABLE_ANDROID, 1, EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        EGL14.eglChooseConfig(display, attributes, 0, configs, 0, 1, count, 0)
        config = checkNotNull(configs[0]) { "This phone has no suitable OpenGL mode" }
        context = EGL14.eglCreateContext(
            display, config, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0
        )
        check(context != EGL14.EGL_NO_CONTEXT) { "Could not create an OpenGL context" }
        idle = EGL14.eglCreatePbufferSurface(display, config, intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
        try {
            makeCurrent(idle)
        } catch (e: IllegalStateException) {
            close()
            throw e
        }
    }

    val hasWindow: Boolean get() = window != null

    fun setWindow(surface: Surface?) {
        makeCurrent(idle)
        window?.let { EGL14.eglDestroySurface(display, it) }
        window = null
        if (surface == null || !surface.isValid) return
        val created = EGL14.eglCreateWindowSurface(display, config, surface, intArrayOf(EGL14.EGL_NONE), 0)
        if (created == null || created == EGL14.EGL_NO_SURFACE) return
        window = created
        makeCurrent(created)
    }

    /** Shows what was drawn. False if the surface is gone. */
    fun swap(timeNs: Long? = null): Boolean {
        val target = window ?: return false
        if (timeNs != null) EGLExt.eglPresentationTimeANDROID(display, target, timeNs)
        return EGL14.eglSwapBuffers(display, target)
    }

    /** Draws into a hidden picture of this size instead of a window. */
    fun setPicture(width: Int, height: Int) {
        makeCurrent(idle)
        window?.let { EGL14.eglDestroySurface(display, it) }
        window = null
        val created = EGL14.eglCreatePbufferSurface(
            display, config, intArrayOf(EGL14.EGL_WIDTH, width, EGL14.EGL_HEIGHT, height, EGL14.EGL_NONE), 0
        )
        check(created != null && created != EGL14.EGL_NO_SURFACE) { "Could not make a picture of this size" }
        window = created
        makeCurrent(created)
    }

    /** One of several windows for the same context, each used through [use] and [show]. Null if the surface is gone. */
    fun openWindow(surface: Surface): EGLSurface? =
        if (!surface.isValid) null
        else EGL14.eglCreateWindowSurface(display, config, surface, intArrayOf(EGL14.EGL_NONE), 0)?.takeIf { it != EGL14.EGL_NO_SURFACE }

    fun closeWindow(target: EGLSurface) {
        makeCurrent(idle)
        EGL14.eglDestroySurface(display, target)
    }

    /** False if the surface of this window is gone. */
    fun use(target: EGLSurface): Boolean = EGL14.eglMakeCurrent(display, target, target, context)

    /** False if the surface of this window is gone. */
    fun show(target: EGLSurface, timeNs: Long): Boolean {
        EGLExt.eglPresentationTimeANDROID(display, target, timeNs)
        return EGL14.eglSwapBuffers(display, target)
    }

    /** True if the phone took the OpenGL context away. Ask right after a call that failed. */
    fun isLost(): Boolean = EGL14.eglGetError() == EGL14.EGL_CONTEXT_LOST

    fun useNone() = makeCurrent(idle)

    private fun makeCurrent(surface: EGLSurface) {
        check(EGL14.eglMakeCurrent(display, surface, surface, context)) { "Could not use the OpenGL context" }
    }

    override fun close() {
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        window?.let { EGL14.eglDestroySurface(display, it) }
        EGL14.eglDestroySurface(display, idle)
        EGL14.eglDestroyContext(display, context)
        EGL14.eglReleaseThread()
    }
}
