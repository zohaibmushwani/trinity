package com.trinity.sample.camera

import kotlin.math.hypot

/** Where the skin of the faces is, as triangles with a soft edge: x and y in the picture, 0..1 from its top left, and a strength. */
internal class SkinMask {
    val corners = FloatArray(MOST_CORNERS * 3)
    var count = 0
        private set

    fun clear() {
        count = 0
    }

    private val outline = IntArray(OUTLINE.size)
    private val px = FloatArray(FaceMap.COUNT)
    private val py = FloatArray(FaceMap.COUNT)
    private val hull = IntArray(OUTLINE.size * 2)

    /**
     * The face up to its edge, soft inwards. The edge is what goes round all its points as they are seen: when the head is
     * turned, the points of the far side lie in front of the cheek and are no edge any more.
     */
    fun addFace(face: TrackedFace, ratio: Float) {
        val n = goRound(face)
        if (n < 3 || count + n * 9 > MOST_CORNERS) return
        var cx = 0f; var cy = 0f
        for (i in 0 until n) { cx += px[hull[i]]; cy += py[hull[i]] }
        cx /= n; cy /= n
        fun put(x: Float, y: Float, strength: Float) {
            corners[count * 3] = x
            corners[count * 3 + 1] = y / ratio
            corners[count * 3 + 2] = strength
            count++
        }
        fun put(i: Int, isInside: Boolean) {
            val dx = px[hull[i % n]] - cx
            val dy = py[hull[i % n]] - cy
            val out = face.pose.size / hypot(dx, dy).coerceAtLeast(1e-4f)
            val by = 1 + if (isInside) (-0.17f * out).coerceAtLeast(-0.7f) else 0.015f * out
            put(cx + dx * by, cy + dy * by, if (isInside) face.alpha else 0f)
        }
        for (i in 0 until n) {
            put(cx, cy, face.alpha); put(i, true); put(i + 1, true)
            put(i, true); put(i, false); put(i + 1, true)
            put(i + 1, true); put(i, false); put(i + 1, false)
        }
    }

    /** Fills [hull] with the points of the outermost edge, one after the other, and gives their number (Andrew's way). */
    private fun goRound(face: TrackedFace): Int {
        for (k in OUTLINE.indices) {
            val p = OUTLINE[k]
            px[p] = face.pose.pictureX(face.head[p * 3], face.head[p * 3 + 1], face.head[p * 3 + 2])
            py[p] = face.pose.pictureY(face.head[p * 3], face.head[p * 3 + 1], face.head[p * 3 + 2])
            var at = k
            while (at > 0 && px[outline[at - 1]] > px[p]) { outline[at] = outline[at - 1]; at-- }
            outline[at] = p
        }
        var n = 0
        fun add(p: Int, least: Int) {
            while (n >= least) {
                val a = hull[n - 2]; val b = hull[n - 1]
                if ((px[b] - px[a]) * (py[p] - py[a]) - (py[b] - py[a]) * (px[p] - px[a]) > 0f) break
                n--
            }
            hull[n++] = p
        }
        for (p in outline) add(p, 2)
        val half = n + 1
        for (k in outline.size - 2 downTo 0) add(outline[k], half)
        return n - 1
    }

    /** What must stay sharp: the eyes, the eyebrows and the mouth. */
    fun addHoles(face: TrackedFace, ratio: Float) {
        add(face, FaceMap.leftEye, 0.02f, 0.06f, 1f, ratio)
        add(face, FaceMap.rightEye, 0.02f, 0.06f, 1f, ratio)
        add(face, FaceMap.leftBrow, 0.005f, 0.035f, 1f, ratio)
        add(face, FaceMap.rightBrow, 0.005f, 0.035f, 1f, ratio)
        add(face, FaceMap.lips, 0.012f, 0.05f, 1f, ratio)
    }

    /** A shape that is full up to [inner] and ends at [outer]: distances from its points, outward, in face widths. */
    private fun add(face: TrackedFace, range: IntRange, inner: Float, outer: Float, strength: Float, ratio: Float) {
        val n = range.last - range.first + 1
        if (count + n * 9 > MOST_CORNERS) return
        val head = face.head
        var hx = 0f; var hy = 0f; var hz = 0f
        for (i in range) { hx += head[i * 3]; hy += head[i * 3 + 1]; hz += head[i * 3 + 2] }
        hx /= n; hy /= n; hz /= n
        for (k in 0 until n) {
            val a = range.first + k
            val b = range.first + (k + 1) % n
            corner(face, hx, hy, hz, strength, ratio)
            edge(face, a, hx, hy, inner, strength, ratio)
            edge(face, b, hx, hy, inner, strength, ratio)

            edge(face, a, hx, hy, inner, strength, ratio)
            edge(face, a, hx, hy, outer, 0f, ratio)
            edge(face, b, hx, hy, inner, strength, ratio)

            edge(face, b, hx, hy, inner, strength, ratio)
            edge(face, a, hx, hy, outer, 0f, ratio)
            edge(face, b, hx, hy, outer, 0f, ratio)
        }
    }

    private fun edge(face: TrackedFace, i: Int, hx: Float, hy: Float, out: Float, strength: Float, ratio: Float) {
        val x = face.head[i * 3]
        val y = face.head[i * 3 + 1]
        val grow = out / hypot(x - hx, y - hy).coerceAtLeast(0.01f)
        corner(face, x + (x - hx) * grow, y + (y - hy) * grow, face.head[i * 3 + 2], strength, ratio)
    }

    private fun corner(face: TrackedFace, hx: Float, hy: Float, hz: Float, strength: Float, ratio: Float) {
        corners[count * 3] = face.pose.pictureX(hx, hy, hz)
        corners[count * 3 + 1] = face.pose.pictureY(hx, hy, hz) / ratio
        corners[count * 3 + 2] = strength
        count++
    }

    private companion object {
        /** Points that can be at the edge of a face, seen from any side. */
        val OUTLINE = (FaceMap.oval + FaceMap.leftBrow + FaceMap.rightBrow + listOf(FaceMap.BRIDGE, FaceMap.NOSE_TIP, FaceMap.UPPER_LIP, FaceMap.LOWER_LIP)).toIntArray()
        val MOST_CORNERS = FoundFaces.MAX * 9 * (OUTLINE.size + 48)
    }
}
