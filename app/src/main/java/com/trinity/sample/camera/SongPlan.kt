package com.trinity.sample.camera

import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.domain.engine.SongGoesOn
import com.trinity.sample.engine.MixClip
import com.trinity.sample.engine.mixClips
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * What to play while the next clip is recorded: the music of the project, from where the video ends so far. A clip that will
 * play twice as fast is recorded to music at half the speed, so that afterwards both fit, as in TikTok.
 * Times are those of the recording, [speed] times as long as on the timeline.
 */
internal data class SongPlan(val clips: List<MixClip>, val fromMs: Long, val speed: Float) {
    companion object {
        /** Null if no music would be heard in the next clip. [longestMs] is how long the whole video may be. */
        fun of(project: EditorSnapshot, speed: Float, longestMs: Long): SongPlan? {
            val from = project.totalDurationMs
            if (longestMs - from < RecordingRules.SHORTEST_MS) return null
            val songs = SongGoesOn.until(project, from, longestMs).sounds
                .filter { it.kind == SoundKind.MUSIC && it.endMs > from && it.startMs < longestMs }
            val mix = project.copy(clips = emptyList(), pipOverlays = emptyList(), sounds = songs).mixClips()
            if (mix.isEmpty()) return null
            fun Long.slowed() = (this * speed.toDouble()).roundToLong()
            return SongPlan(
                mix.map { clip ->
                    clip.copy(
                        startMs = clip.startMs.slowed(), fadeInMs = clip.fadeInMs.slowed(), fadeOutMs = clip.fadeOutMs.slowed(),
                        speed = clip.speed.map { (at, own) -> at to own / speed }, envelope = clip.envelope.map { it.copy(atMs = it.atMs.slowed()) }
                    )
                },
                from.slowed(), speed
            )
        }
    }
}

/**
 * When the first moment of the song was heard, worked out from many reports of the phone. Each says which sample was heard
 * when, with the way through the phone and to a Bluetooth headphone counted in as far as the phone knows it.
 */
internal class HeardStart(private val sampleRate: Int) {
    private val starts = LongArray(MOST)
    private var count = 0

    @Synchronized
    fun add(timeNs: Long, sample: Long) {
        if (sample > 0 && count < MOST) starts[count++] = timeNs - sample * 1_000_000_000L / sampleRate
    }

    /** The middle one, because the first reports of some phones are far off. */
    @get:Synchronized
    val atNs: Long? get() = if (count == 0) null else starts.copyOf(count).apply { sort() }[count / 2]

    private companion object {
        const val MOST = 256
    }
}

/** What is needed to put a clip in time with the song. All times are of System.nanoTime. */
internal class SongTake(
    /** When the place in the song was heard at which the clip has to begin. Null if it never was. */
    val heardAtNs: Long?,
    /** When each picture around the start was taken, whether it got into the file or not. */
    val sentNs: LongArray,
    /** The first picture in the file is not later than this. */
    private val firstBeforeNs: Long
) {
    /** How much of the file comes before the song. [fileUs] are the times of the pictures in the file, in order. */
    fun leadMs(fileUs: LongArray): Long? {
        val heard = heardAtNs ?: return null
        val first = FrameTimes.firstOf(fileUs, sentNs)?.let { sentNs[it] } ?: firstBeforeNs
        return (((fileUs.firstOrNull() ?: 0L) * 1000 + heard - first) / 1e6).roundToLong().coerceAtLeast(0L)
    }

    /** The clip from where the song began, and not longer than [longestMs] of the file. Null if hardly anything is left. */
    fun place(clip: MediaClip, fileUs: LongArray, longestMs: Long): MediaClip? {
        val from = leadMs(fileUs) ?: return null
        val to = minOf(clip.durationMs, from + longestMs)
        return if (to - from < RecordingRules.SHORTEST_MS) null else clip.copy(trimStartMs = from, trimEndMs = to)
    }
}

/**
 * Tells which pictures got into a file. Every picture is given a time that is a tiny bit off, by a different and known
 * amount. The file keeps the times between its pictures, and only one place in the list has the same ones.
 */
internal class FrameTimes {
    private val sent = LongArray(MOST)
    private var count = 0
    private var number = 0
    private var lastTimeNs = 0L
    private var lastSeenNs = 0L

    /** Whether the camera says that its times go on while the phone sleeps. */
    @Volatile var isBootTime = false

    /** Before a recording. */
    @Synchronized
    fun restart() {
        count = 0
    }

    /** The time to send the picture with, which was taken at [timeNs] and is drawn at [nowNs]. */
    @Synchronized
    fun send(timeNs: Long, nowNs: Long = System.nanoTime()): Long {
        val marked = timeNs + mark(number++)
        lastTimeNs = timeNs
        lastSeenNs = nowNs
        if (count < MOST) sent[count++] = marked
        return marked
    }

    /** When the pictures were taken, by System.nanoTime. [asleepNs] is how long the phone has slept since it was turned on. */
    @Synchronized
    fun taken(asleepNs: Long): LongArray {
        // Like CameraX: some phones say the wrong thing, which can be seen once the two clocks are far apart.
        val isBoot = if (asleepNs > CLEAR_NS) abs(lastTimeNs - asleepNs - lastSeenNs) < abs(lastTimeNs - lastSeenNs) else isBootTime
        return LongArray(count) { sent[it] - if (isBoot) asleepNs else 0L }
    }

    companion object {
        private const val MOST = 1024
        private const val STEP_NS = 100_000L
        private const val CLEAR_NS = 3_000_000_000L
        /** A file counts in ninetieths of a millisecond. */
        private const val NEAR_NS = 40_000L
        private const val COMPARED = 60
        private const val FEWEST = 4

        /** One of eight amounts below a millisecond, without an order that repeats. */
        fun mark(number: Int): Long {
            var h = number * -0x61c88647
            h = (h xor (h ushr 15)) * -0x7a143589
            h = (h xor (h ushr 13)) * -0x3d4d51cb
            return ((h xor (h ushr 16)) ushr 29) * STEP_NS
        }

        /** The place in [sentNs] of the first picture of the file. Pictures may be missing in the file. Null if it is not clear. */
        fun firstOf(fileUs: LongArray, sentNs: LongArray): Int? {
            val compared = minOf(fileUs.size, COMPARED)
            if (compared < FEWEST) return null
            var best = -1
            var most = 0
            var second = 0
            for (first in sentNs.indices) {
                var found = 0
                var at = first
                for (i in 0 until compared) {
                    val wanted = sentNs[first] + (fileUs[i] - fileUs[0]) * 1000
                    while (at < sentNs.size && sentNs[at] < wanted - NEAR_NS) at++
                    if (at < sentNs.size && sentNs[at] <= wanted + NEAR_NS) found++
                }
                if (found > most) {
                    second = most
                    most = found
                    best = first
                } else if (found > second) second = found
            }
            return best.takeIf { most >= compared * 0.9 && second < most }
        }
    }
}
