package com.trinity.sample.camera

/**
 * The time that moves a live effect. A clip that is recorded for 4x plays four times as fast afterwards, so its
 * effect runs four times slower while recording: on the timeline it then moves as in the editor.
 */
internal class EffectClock {
    private var lastNs = NONE
    private var seconds = 0.0

    fun restart() {
        lastNs = NONE
        seconds = 0.0
    }

    /** [timeNs] is the time of the picture. Times that go back or jump, as after a pause, count as nothing. */
    fun at(timeNs: Long, speed: Float): Float {
        val passed = timeNs - lastNs
        if (lastNs != NONE && passed in 1..LONGEST_NS) seconds += passed / 1e9 / speed.coerceAtLeast(0.1f)
        lastNs = timeNs
        return seconds.toFloat()
    }

    private companion object {
        const val NONE = Long.MIN_VALUE
        const val LONGEST_NS = 1_000_000_000L
    }
}

/**
 * Keeps up with the camera. Every picture is announced by a message; while one is drawn, more can come.
 * Only the newest of them is drawn, so that a slow phone shows fewer pictures and never late ones.
 */
internal class FramePacer {
    private var waiting = 0
    private var isAsked = false
    var dropped = 0L
        private set

    /** A picture came. True if drawing has to be asked for. */
    fun arrived(): Boolean {
        waiting++
        return !isAsked.also { isAsked = true }
    }

    /** How many pictures to take from the camera before drawing the last of them. */
    fun take(): Int {
        val count = waiting
        waiting = 0
        isAsked = false
        if (count > 1) dropped += count - 1
        return count
    }
}
