package com.trinity.sample.domain.engine

import com.trinity.sample.data.model.MediaClip

/** Changes a clip to its reversed file and back. Speed, look, movement and length stay as they are. */
object Reversal {
    /** [file] holds the part of [clip] that plays, last picture first. */
    fun turned(clip: MediaClip, file: String): MediaClip {
        val length = clip.safeTrimEndMs - clip.safeTrimStartMs
        return clip.copy(
            path = file, durationMs = length, trimStartMs = 0L, trimEndMs = length,
            reversedFrom = clip.path, reversedAtMs = clip.safeTrimStartMs, reversedOfMs = clip.durationMs
        )
    }

    /** The part that shows the same pictures in the first file, also after the reversed clip was cut or trimmed. */
    fun back(clip: MediaClip): MediaClip {
        val original = clip.reversedFrom ?: return clip
        val end = clip.reversedAtMs + clip.durationMs
        return clip.copy(
            path = original, durationMs = clip.reversedOfMs, trimStartMs = end - clip.safeTrimEndMs, trimEndMs = end - clip.safeTrimStartMs,
            reversedFrom = null, reversedAtMs = 0L, reversedOfMs = 0L
        )
    }
}

/** One picture of a reversed video: the one at [sourceUs] in the file, shown from [atUs] on. */
data class ReversedPicture(val sourceUs: Long, val atUs: Long)

/**
 * The order in which to read and write the pictures. A video can only be read forwards from a key
 * picture, so it goes back piece by piece: each of [pieces] is read forwards, kept in memory and
 * written from its last picture to its first.
 */
class ReversePlan private constructor(val pieces: List<List<ReversedPicture>>) {
    val count: Int = pieces.sumOf { it.size }

    companion object {
        /** More pictures than this per second are left out. Slow motion films have up to 240. */
        private const val MOST_PER_SECOND = 60
        private const val MOST_AT_ONCE = 60

        /**
         * [timesUs] are the pictures of the file in any order, and [keysUs] those that can be read
         * without the ones before. The part from [fromUs] to [untilUs] is turned.
         */
        fun of(timesUs: List<Long>, keysUs: Set<Long>, fromUs: Long, untilUs: Long, atOnce: Int): ReversePlan {
            val sorted = timesUs.distinct().sorted()
            if (sorted.isEmpty() || untilUs <= fromUs) return ReversePlan(emptyList())
            // The picture on screen at the start began a little before it.
            val first = sorted.indexOfLast { it <= fromUs }.coerceAtLeast(0)
            var last = sorted[first]
            val gap = 1_000_000L / (MOST_PER_SECOND + 2)
            val used = listOf(last) + sorted.drop(first + 1).filter { at ->
                (at < untilUs && at - last >= gap).also { if (it) last = at }
            }
            val pictures = used.indices.map { i ->
                // It is shown when, played forwards, it would have been over.
                ReversedPicture(used[i], untilUs - if (i == used.lastIndex) untilUs else used[i + 1])
            }
            val pieces = mutableListOf<List<ReversedPicture>>()
            var end = pictures.size
            while (end > 0) {
                val furthest = maxOf(0, end - maxOf(1, atOnce))
                // From a key picture on, nothing has to be read that is not needed.
                val start = (furthest until end).firstOrNull { pictures[it].sourceUs in keysUs } ?: furthest
                pieces += pictures.subList(start, end).asReversed()
                end = start
            }
            return ReversePlan(pieces)
        }

        /** How many pictures fit in memory at once, on a phone with [phoneBytes] of it. */
        fun atOnce(width: Int, height: Int, phoneBytes: Long): Int {
            val room = (phoneBytes / 20).coerceIn(96L shl 20, 384L shl 20)
            return (room / (4L * width * height).coerceAtLeast(1)).coerceIn(2, MOST_AT_ONCE.toLong()).toInt()
        }
    }
}

/** Sound of [lengthFrames] from [fromFrame] on, read from its end to its start. */
class ReversedSound(private val fromFrame: Long, private val lengthFrames: Long, private val channels: Int) {
    /** Where in the source the sound for [frames] frames at [at] of the reversed one starts. */
    fun sourceOf(at: Long, frames: Int): Long = fromFrame + lengthFrames - at - frames

    /** Turns a block around. Left stays left. */
    fun turn(samples: ShortArray) {
        var a = 0
        var b = samples.size - channels
        while (a < b) {
            for (c in 0 until channels) samples[a + c] = samples[b + c].also { samples[b + c] = samples[a + c] }
            a += channels
            b -= channels
        }
    }
}
