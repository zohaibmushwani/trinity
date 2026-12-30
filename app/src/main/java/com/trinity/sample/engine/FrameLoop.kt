package com.trinity.sample.engine

import android.os.Handler
import android.view.Choreographer

/** Calls [onFrame] once for every picture of the screen, on the thread of [handler], until it returns false. */
internal class FrameLoop(private val handler: Handler, private val onFrame: () -> Boolean) {
    private val callback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (onFrame()) Choreographer.getInstance().postFrameCallback(this)
        }
    }

    /** Can be called while it still runs from before. */
    fun start() {
        handler.post {
            // Pause and play in one go leave the old call waiting, and then every picture would be drawn twice.
            Choreographer.getInstance().removeFrameCallback(callback)
            Choreographer.getInstance().postFrameCallback(callback)
        }
    }
}
