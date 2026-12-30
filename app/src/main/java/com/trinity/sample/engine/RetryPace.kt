package com.trinity.sample.engine

/** When the preview tries again to open what it could not. Less and less often, because each try makes it stop for a moment. */
internal class RetryPace {
    private var waitMs = FIRST_MS
    private var dueAtMs: Long? = null

    /** Call after drawing. [isBroken] says that something could not be opened. */
    fun drawn(isBroken: Boolean, nowMs: Long) {
        if (!isBroken) {
            waitMs = FIRST_MS
            dueAtMs = null
        } else if (dueAtMs == null) dueAtMs = nowMs + waitMs
    }

    /** True once each time it is time for another try. */
    fun isDue(nowMs: Long): Boolean {
        if (nowMs < (dueAtMs ?: return false)) return false
        dueAtMs = null
        waitMs = minOf(waitMs * 2, LONGEST_MS)
        return true
    }

    /** How long until the next try, or null when there is nothing to try. */
    fun leftMs(nowMs: Long): Long? = dueAtMs?.let { maxOf(it - nowMs, 0L) }

    private companion object {
        const val FIRST_MS = 1_000L
        const val LONGEST_MS = 8_000L
    }
}
