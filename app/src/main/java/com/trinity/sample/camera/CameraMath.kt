package com.trinity.sample.camera

import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.VideoResolutionPreset
import com.trinity.sample.engine.ExportPlan
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Turns and mirrors of the camera picture, as 4 x 4 matrices for OpenGL that map a place in one picture to
 * the same place in another. Places are shares from the bottom left. Nothing here makes new objects, because
 * it runs for every picture of the camera.
 */
internal object Turns {
    /** [out] goes through [second] after [first]. It must be neither of them. */
    fun multiply(out: FloatArray, second: FloatArray, first: FloatArray) {
        for (column in 0..3) for (row in 0..3) {
            var sum = 0f
            for (i in 0..3) sum += second[i * 4 + row] * first[column * 4 + i]
            out[column * 4 + row] = sum
        }
    }

    /** The way back through a flat matrix. False if there is none. */
    fun invert(out: FloatArray, of: FloatArray): Boolean {
        val a = of[0]
        val b = of[4]
        val c = of[1]
        val d = of[5]
        val det = a * d - b * c
        if (det == 0f || !det.isFinite()) return false
        out.fill(0f)
        out[0] = d / det
        out[4] = -b / det
        out[1] = -c / det
        out[5] = a / det
        out[12] = -(out[0] * of[12] + out[4] * of[13])
        out[13] = -(out[1] * of[12] + out[5] * of[13])
        out[10] = 1f
        out[15] = 1f
        return true
    }

    /**
     * From a place in the upright picture to the same place in a picture that has to be turned
     * [degrees] clockwise to stand upright.
     */
    fun uprightToTurned(out: FloatArray, degrees: Int) {
        out.fill(0f)
        out[10] = 1f
        out[15] = 1f
        when (quarter(degrees)) {
            0 -> { out[0] = 1f; out[5] = 1f }
            1 -> { out[4] = -1f; out[1] = 1f; out[12] = 1f }
            2 -> { out[0] = -1f; out[5] = -1f; out[12] = 1f; out[13] = 1f }
            else -> { out[4] = 1f; out[1] = -1f; out[13] = 1f }
        }
    }

    /** Swaps left and right in what [matrix] gives. */
    fun mirrorResult(matrix: FloatArray) {
        for (column in 0..3) matrix[column * 4] = matrix[column * 4 + 3] - matrix[column * 4]
    }

    /** True if the upright picture is as wide as the turned one is high. */
    fun swapsSides(degrees: Int) = quarter(degrees) % 2 != 0

    private fun quarter(degrees: Int) = Math.floorMod(degrees / 90, 4)
}

/** The shape of what the camera shows and records: that of the project, so that the editor shows the same. */
internal object CameraFrame {
    /** Width divided by height. */
    fun aspect(project: EditorSnapshot, isSideways: Boolean): Float {
        val aspect = ExportPlan.aspect(project)
        // A project without a shape of its own takes that of its first clip, so the phone decides.
        val isOpen = project.canvasConfig.aspectRatio.ratio == null && project.clips.isEmpty()
        return if (isOpen && isSideways) 1f / aspect else aspect
    }

    /** [aspect] in whole numbers, such as 9 and 16, so that the camera cuts to the pixel. */
    fun shape(aspect: Float): Pair<Int, Int> {
        for (high in 1..50) {
            val wide = (aspect * high).roundToInt()
            if (wide > 0 && abs(aspect * high - wide) < 0.001f) return wide to high
        }
        return (aspect * 1000).roundToInt().coerceAtLeast(1) to 1000
    }

    /** The camera stands still in the largest frame of this shape. Returns width and height. */
    fun fit(aspect: Float, width: Float, height: Float): Pair<Float, Float> =
        if (width / height > aspect) height * aspect to height else width to width / aspect

    /** The short side of what is recorded. 4K is only for saving; not every camera has it. */
    fun shortSide(preset: VideoResolutionPreset) = minOf(preset.shortSide, VideoResolutionPreset.FHD_1080P.shortSide)
}

internal object Zoom {
    /** Where [ratio] is on a slider from 0 to 1. Equal steps feel equal: twice as near is as far at the start as at the end. */
    fun share(ratio: Float, least: Float, most: Float): Float =
        if (most <= least || least <= 0f) 0f else (ln(ratio / least) / ln(most / least)).coerceIn(0f, 1f)

    fun ratio(share: Float, least: Float, most: Float): Float =
        if (most <= least || least <= 0f) least else (least * Math.pow((most / least).toDouble(), share.toDouble()).toFloat()).coerceIn(least, most)

    /** "1", "2.5" */
    fun label(ratio: Float): String {
        val tenths = (ratio * 10).roundToInt()
        return if (tenths % 10 == 0) "${tenths / 10}" else "${tenths / 10}.${tenths % 10}"
    }

    private fun ln(value: Float) = kotlin.math.ln(value.coerceAtLeast(0.001f))
}
