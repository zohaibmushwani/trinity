package com.trinity.sample.engine

import com.trinity.sample.data.model.EditorSnapshot
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Exact size and length of a saved video. */
data class ExportPlan(val width: Int, val height: Int, val fps: Int, val durationMs: Long) {
    val videoFrames: Long = ceil(durationMs * fps / 1000.0).toLong()
    val soundFrames: Long = durationMs * SoundMixer.FRAMES_PER_MS

    fun frameMs(frame: Long): Double = frame * 1000.0 / fps
    fun frameNs(frame: Long): Long = frame * 1_000_000_000L / fps
    /** How much sound belongs before the given picture ends. */
    fun soundUntil(frame: Long): Long = minOf(soundFrames, (frame + 1) * SoundMixer.SAMPLE_RATE / fps)

    companion object {
        /** Width divided by height of the finished picture. */
        fun aspect(project: EditorSnapshot): Float {
            project.canvasConfig.aspectRatio.ratio?.let { return it }
            val first = project.clips.firstOrNull() ?: return 9f / 16f
            return (first.displayWidth.toFloat() / first.displayHeight.coerceAtLeast(1)).coerceIn(0.4f, 2.5f)
        }

        /** [shortSide] is the number in "720p". [step] is what the encoder accepts, usually 2. */
        fun of(project: EditorSnapshot, shortSide: Int, fps: Int, step: Int = 2): ExportPlan {
            val aspect = aspect(project)
            fun fit(size: Float) = ((size / step).roundToInt() * step).coerceAtLeast(step)
            val width = fit(if (aspect < 1f) shortSide.toFloat() else shortSide * aspect)
            val height = fit(if (aspect < 1f) shortSide / aspect else shortSide.toFloat())
            return ExportPlan(width, height, fps, project.totalDurationMs)
        }
    }
}
