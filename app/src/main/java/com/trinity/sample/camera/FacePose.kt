package com.trinity.sample.camera

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Where a head is and how it is turned. The place and [size] (the width of the face) are in widths of the picture; z goes
 * away from the camera. Angles are in radians: [roll] turns clockwise, [yaw] turns the nose to the left side of the
 * picture, [pitch] turns it down.
 */
internal class FacePose {
    var x = 0f
    var y = 0f
    var z = 0f
    var size = 0f
    var roll = 0f
    var yaw = 0f
    var pitch = 0f

    /** The head's own axes in the picture, row by row: across the face, down the face, into the head. Follows [turn]. */
    val axes = FloatArray(9)

    /** Works out [axes] after the angles were changed. */
    fun turn() {
        val cr = cos(roll); val sr = sin(roll)
        val cy = cos(yaw); val sy = sin(yaw)
        val cp = cos(pitch); val sp = sin(pitch)
        axes[0] = cr * cy; axes[1] = sr * cy; axes[2] = -sy
        axes[3] = cr * sy * sp - sr * cp; axes[4] = sr * sy * sp + cr * cp; axes[5] = cy * sp
        axes[6] = cr * sy * cp + sr * sp; axes[7] = sr * sy * cp - cr * sp; axes[8] = cy * cp
    }

    /** Reads the pose from [points], the points of a [FaceMap]. False when they are no face. */
    fun measure(points: FloatArray): Boolean {
        var cx = 0f; var cy = 0f; var cz = 0f
        for (i in RIGID) { cx += points[i * 3]; cy += points[i * 3 + 1]; cz += points[i * 3 + 2] }
        x = cx / RIGID.size; y = cy / RIGID.size; z = cz / RIGID.size

        // Across the face: from side to side and from eye to eye.
        var ax = across(points, 0); var ay = across(points, 1); var az = across(points, 2)
        val width = sqrt(ax * ax + ay * ay + az * az)
        if (!(width > 1e-4f) || width.isInfinite()) return false
        size = width / CALM_ACROSS
        ax /= width; ay /= width; az /= width

        // Down the face: only from the forehead to the nose, because the mouth and the chin move when someone talks.
        var dx = down(points, 0); var dy = down(points, 1); var dz = down(points, 2)
        val along = ax * dx + ay * dy + az * dz
        dx -= ax * along; dy -= ay * along; dz -= az * along
        val height = sqrt(dx * dx + dy * dy + dz * dz)
        if (!(height > 1e-5f)) return false

        roll = atan2(ay, ax)
        yaw = asin((-az).coerceIn(-1f, 1f))
        val inZ = (ax * dy - ay * dx) / height
        pitch = atan2(dz / height, inZ) - CALM_PITCH
        turn()
        return true
    }

    /** Point [i] of [points] in the head's own axes, in face widths, into [out] at [at]. */
    fun toHead(points: FloatArray, i: Int, out: FloatArray, at: Int) {
        val px = (points[i] - x) / size; val py = (points[i + 1] - y) / size; val pz = (points[i + 2] - z) / size
        for (row in 0..2) out[at + row] = axes[row * 3] * px + axes[row * 3 + 1] * py + axes[row * 3 + 2] * pz
    }

    /** The other way round: a point of the head, in face widths, in the picture. */
    fun pictureX(hx: Float, hy: Float, hz: Float) = x + size * (axes[0] * hx + axes[3] * hy + axes[6] * hz)
    fun pictureY(hx: Float, hy: Float, hz: Float) = y + size * (axes[1] * hx + axes[4] * hy + axes[7] * hz)
    fun pictureZ(hx: Float, hy: Float, hz: Float) = z + size * (axes[2] * hx + axes[5] * hy + axes[8] * hz)

    companion object {
        /** Points that keep their place in the head whatever the face does. */
        private val RIGID = intArrayOf(
            FaceMap.LEFT_EYE_OUTER, FaceMap.LEFT_EYE_INNER, FaceMap.RIGHT_EYE_INNER, FaceMap.RIGHT_EYE_OUTER,
            FaceMap.BRIDGE, FaceMap.TOP, FaceMap.LEFT_SIDE, FaceMap.RIGHT_SIDE
        )

        private fun across(p: FloatArray, axis: Int) =
            p[FaceMap.RIGHT_SIDE * 3 + axis] - p[FaceMap.LEFT_SIDE * 3 + axis] + p[FaceMap.RIGHT_EYE_OUTER * 3 + axis] - p[FaceMap.LEFT_EYE_OUTER * 3 + axis]

        private fun down(p: FloatArray, axis: Int) =
            (p[FaceMap.NOSE_BASE * 3 + axis] + p[FaceMap.LEFT_NOSTRIL * 3 + axis] + p[FaceMap.RIGHT_NOSTRIL * 3 + axis]) / 3 -
                (p[FaceMap.TOP * 3 + axis] + p[FaceMap.FOREHEAD * 3 + axis]) / 2

        /** What [across] and [down] give for a face that looks straight ahead. */
        private val CALM_ACROSS = across(FaceMap.calmFace, 0)
        private val CALM_PITCH = atan2(down(FaceMap.calmFace, 2), down(FaceMap.calmFace, 1))
    }
}
