package com.trinity.sample.engine

import com.trinity.sample.data.model.EditorSnapshot
import kotlin.math.ceil
import kotlin.math.roundToInt

/** The part of a video to save, in milliseconds of the timeline. */
data class SavePart(val startMs: Long, val endMs: Long) {
    val lengthMs: Long get() = endMs - startMs

    /** The same part inside a video that is [totalMs] long now, or null if that is all of it or nothing is left. */
    fun within(totalMs: Long): SavePart? {
        val end = endMs.coerceAtMost(totalMs)
        val start = startMs.coerceAtLeast(0L)
        return if (end - start < SHORTEST_MS || start == 0L && end == totalMs) null else SavePart(start, end)
    }

    companion object {
        const val SHORTEST_MS = 500L
    }
}

/** Exact size, start and length of a saved video. */
data class ExportPlan(val width: Int, val height: Int, val fps: Int, val durationMs: Long, val startMs: Long = 0L) {
    val videoFrames: Long = ceil(durationMs * fps / 1000.0).toLong()
    val soundFrames: Long = durationMs * SoundMixer.FRAMES_PER_MS
    /** Where the mixer starts. */
    val soundStart: Long = startMs * SoundMixer.FRAMES_PER_MS

    /** The moment on the timeline that a picture shows. */
    fun frameMs(frame: Long): Double = startMs + frame * 1000.0 / fps
    /** When it is shown in the file. */
    fun frameNs(frame: Long): Long = frame * 1_000_000_000L / fps
    /** How much sound belongs before the given picture ends. */
    fun soundUntil(frame: Long): Long = minOf(soundFrames, (frame + 1) * SoundMixer.SAMPLE_RATE / fps)

    companion object {
        /** Width divided by height of the finished picture. */
        fun aspect(project: EditorSnapshot): Float {
            project.canvasConfig.aspectRatio.ratio?.let { return it }
            val first = project.clips.firstOrNull() ?: return 9f / 16f
            // A clip that is cropped or turned gives the canvas the shape it has now.
            val framed = FramingMath.frame(first.displayWidth.toFloat(), first.displayHeight.coerceAtLeast(1).toFloat(), first.framing)
            return (framed.width / framed.height).coerceIn(0.4f, 2.5f)
        }

        /** [shortSide] is the number in "720p". [step] is what the encoder accepts, usually 2. */
        fun of(project: EditorSnapshot, shortSide: Int, fps: Int, step: Int = 2, part: SavePart? = null): ExportPlan {
            val aspect = aspect(project)
            fun fit(size: Float) = ((size / step).roundToInt() * step).coerceAtLeast(step)
            val width = fit(if (aspect < 1f) shortSide.toFloat() else shortSide * aspect)
            val height = fit(if (aspect < 1f) shortSide / aspect else shortSide.toFloat())
            val total = project.totalDurationMs
            val shown = part?.within(total) ?: SavePart(0L, total)
            return ExportPlan(width, height, fps, shown.lengthMs, shown.startMs)
        }
    }
}
