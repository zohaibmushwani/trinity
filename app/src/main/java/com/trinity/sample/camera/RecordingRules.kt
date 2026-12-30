package com.trinity.sample.camera

import androidx.camera.video.VideoRecordEvent.Finalize
import kotlin.math.roundToLong

/** Why a recording ended. */
internal enum class RecordingEnd {
    /** Stopped by the person, or as long as it may be. */
    DONE,
    /** The camera went away, or the phone could not go on: the app was left, or another app took what it needs. What was recorded until then is kept. */
    CUT_SHORT,
    STORAGE_FULL,
    /** Stopped before there was a picture. */
    TOO_SHORT,
    FAILED;

    companion object {
        /** [error] is one of [Finalize]'s, [hasFile] whether there is something in the file. */
        fun of(error: Int, hasFile: Boolean): RecordingEnd = when (error) {
            Finalize.ERROR_NONE, Finalize.ERROR_DURATION_LIMIT_REACHED, Finalize.ERROR_FILE_SIZE_LIMIT_REACHED -> if (hasFile) DONE else FAILED
            Finalize.ERROR_SOURCE_INACTIVE -> if (hasFile) CUT_SHORT else TOO_SHORT
            Finalize.ERROR_INSUFFICIENT_STORAGE -> STORAGE_FULL
            Finalize.ERROR_NO_VALID_DATA -> TOO_SHORT
            // The file is finished in the usual way all the same. Whether it can be played is seen when it is opened.
            else -> if (hasFile) CUT_SHORT else FAILED
        }
    }
}

internal object RecordingRules {
    /** A clip shorter than this is not worth starting for. */
    const val SHORTEST_MS = 300L

    /** A clip that is recorded for 2x is half as long on the timeline. */
    fun onTimeline(recordedMs: Long, speed: Float): Long = (recordedMs / speed.coerceAtLeast(0.1f)).roundToLong()

    /** How long to record until the video is as long as it may be. 0 if there is no room for another clip. */
    fun roomMs(usedMs: Long, longestMs: Long, speed: Float): Long {
        val left = longestMs - usedMs
        return if (left < SHORTEST_MS) 0L else (left * speed.toDouble()).roundToLong()
    }

    /** The recorder keeps this much free, and stops when there is less. */
    const val FREE_BYTES = 60L * 1024 * 1024
}

/** What to do when the live picture cannot be drawn. */
internal enum class Rescue {
    /** Drawing worked before. Phones lose an OpenGL context now and then, and a new one works. */
    START_AGAIN,
    /** The camera goes on without filters and effects. */
    GO_PLAIN;

    companion object {
        /** [drawn] is how many pictures came out since the start or the last rescue, [before] how often it was started again. */
        fun after(drawn: Long, before: Int): Rescue = if (drawn >= WORKED && before < TRIES) START_AGAIN else GO_PLAIN

        private const val WORKED = 60L
        private const val TRIES = 2
    }
}
