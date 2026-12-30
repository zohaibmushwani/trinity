package com.trinity.sample.camera

import androidx.annotation.StringRes
import com.trinity.sample.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** A colour of makeup. [depth] is how bright it is beside the skin or lip it lies on, so that it suits every tone. */
internal class Shade(rgb: Int, val depth: Float, val amount: Float) {
    /** The colour at brightness 1. */
    val tint: FloatArray = floatArrayOf((rgb shr 16 and 0xFF) / 255f, (rgb shr 8 and 0xFF) / 255f, (rgb and 0xFF) / 255f).also {
        val light = brightness(it, 0)
        for (c in 0..2) it[c] /= light
    }

    companion object {
        fun brightness(rgb: FloatArray, at: Int) = 0.299f * rgb[at] + 0.587f * rgb[at + 1] + 0.114f * rgb[at + 2]
    }
}

/** A finished makeup look. [liner] is how strong the line above the lashes is, [wing] how far it goes on past the eye. */
internal class Makeup(val id: String, @param:StringRes val label: Int, val lips: Shade, val blush: Shade, val shadow: Shade, val liner: Float, val wing: Float) {
    companion object {
        val all = listOf(
            Makeup("natural", R.string.makeup_natural, Shade(0xC2706A, 0.86f, 0.6f), Shade(0xE8957F, 0.95f, 0.36f), Shade(0xA87A66, 0.82f, 0.42f), 0.3f, 0f),
            Makeup("rose", R.string.makeup_rose, Shade(0xBC5458, 0.76f, 0.7f), Shade(0xE68C84, 0.94f, 0.34f), Shade(0xAE7466, 0.78f, 0.5f), 0.5f, 0.35f),
            Makeup("peach", R.string.makeup_peach, Shade(0xD6745A, 0.88f, 0.62f), Shade(0xEC9878, 0.95f, 0.36f), Shade(0xC08A60, 0.82f, 0.52f), 0.4f, 0.2f),
            Makeup("red", R.string.makeup_red, Shade(0xAC2A2A, 0.46f, 0.88f), Shade(0xE08C7C, 0.94f, 0.32f), Shade(0x9A7566, 0.78f, 0.4f), 0.85f, 1f),
            Makeup("berry", R.string.makeup_berry, Shade(0x8E2634, 0.4f, 0.84f), Shade(0xD0807A, 0.91f, 0.34f), Shade(0x8E584A, 0.62f, 0.58f), 0.75f, 0.6f),
            Makeup("evening", R.string.makeup_evening, Shade(0xB4604C, 0.76f, 0.74f), Shade(0xD48A74, 0.91f, 0.34f), Shade(0x7E4C32, 0.5f, 0.68f), 0.9f, 0.75f)
        )

        fun find(id: String?): Makeup? = all.firstOrNull { it.id == id }
    }
}

/**
 * Makeup on the faces of one frame, as triangles. It does not cover the picture: each corner says by how much the picture
 * below is multiplied, so pores, wrinkles and the shine on lips stay.
 */
internal class MakeupMesh {
    /** For each corner: x and y in the picture, 0..1 from its top left; how strong, 0..1; what it lies on; red, green, blue. */
    val corners = FloatArray(MOST_CORNERS * SIZE)
    var count = 0
        private set

    private lateinit var face: TrackedFace
    private var ratio = 1f
    private var kind = 0f
    /** How round the face is where the makeup lies: how far it turns away from the middle to the side. */
    private var round = 0f
    private val gain = FloatArray(3)
    private val wish = FloatArray(3)
    /** A few points of the head: x, y, z and strength. */
    private val grid = FloatArray(COLUMNS * ROWS * 4)

    fun clear() {
        count = 0
    }

    /** Adds [makeup], [strength] 0..1, on [face]. [ratio] is the picture's height divided by its width. */
    fun add(makeup: Makeup, face: TrackedFace, strength: Float, ratio: Float) {
        if (count + CORNERS_OF_ONE > MOST_CORNERS) return
        this.face = face
        this.ratio = ratio
        val part = strength * face.alpha
        kind = ON_SKIN
        round = 2.6f
        mix(makeup.blush, 0, part)
        blush(-1)
        blush(1)
        mix(makeup.shadow, 0, part)
        shadow(FaceMap.leftLid.first, FaceMap.leftFold.first, -1)
        shadow(FaceMap.rightLid.first, FaceMap.rightFold.first, 1)
        kind = ON_LIPS
        round = 3.5f
        mix(makeup.lips, 3, part)
        lips()
        kind = ON_LASHES
        round = 2f
        gain[0] = 1 - 0.8f * makeup.liner * part
        gain[1] = 1 - 0.84f * makeup.liner * part
        gain[2] = 1 - 0.84f * makeup.liner * part
        liner(FaceMap.leftLid.first, FaceMap.leftFold.first, -1, makeup.wing)
        liner(FaceMap.rightLid.first, FaceMap.rightFold.first, 1, makeup.wing)
    }

    /** Works out how [shade] changes the person's own colour, which starts at [at] in the face's colours. */
    private fun mix(shade: Shade, at: Int, strength: Float) {
        val own = face.colors
        val usual = if (at == 0) USUAL_SKIN else USUAL_LIPS
        val bright = Shade.brightness(own, at).coerceAtLeast(0.03f)
        // Partly the colour in the pot, partly what it does to a usual skin or lip. The colour alone looks grey on dark skin.
        for (c in 0..2) wish[c] = 0.4f * shade.tint[c] + 0.6f * shade.tint[c] / usual[c] * own[at + c] / bright
        var light = bright * shade.depth / Shade.brightness(wish, 0)
        val most = maxOf(wish[0], wish[1], wish[2]) * light
        if (most > 0.96f) light *= 0.96f / most
        for (c in 0..2) {
            val wanted = (wish[c] * light / own[at + c].coerceAtLeast(0.03f)).coerceIn(0.12f, 1.95f)
            gain[c] = 1 + (wanted - 1) * shade.amount * strength
        }
    }

    /** A soft spot on the cheek that rises towards the temple. */
    private fun blush(side: Int) {
        val anchor = if (side < 0) FaceMap.LEFT_CHEEK else FaceMap.RIGHT_CHEEK
        val head = face.head
        val cx = head[anchor * 3] - side * 0.005f
        val cy = head[anchor * 3 + 1] - 0.02f
        val cz = head[anchor * 3 + 2]
        for (i in 0 until ROUND) {
            corner(cx, cy, cz, 1f)
            blushEdge(i, side, cx, cy, cz)
            blushEdge(i + 1, side, cx, cy, cz)
        }
    }

    private fun blushEdge(i: Int, side: Int, cx: Float, cy: Float, cz: Float) {
        val angle = (i * 2 * PI / ROUND).toFloat()
        val along = 0.23f * cos(angle)
        val up = 0.135f * sin(angle)
        // It lies on the cheek, which goes back towards the ear.
        val x = along * 0.9f + up * 0.43f
        val y = -along * 0.43f + up * 0.9f
        corner(cx + side * x * 0.8f, cy + y, cz + x * 0.55f, 0f)
    }

    /** From the lashes over the fold of the lid, ending under the eyebrow. Strongest outside. */
    private fun shadow(lid: Int, fold: Int, side: Int) {
        val head = face.head
        for (k in 0..LID) {
            val a = (lid + k) * 3
            val f = (fold + (k - 1).coerceIn(0, 6)) * 3
            val near = (lid + k.coerceIn(1, 7)) * 3
            // How the lid goes up here; less in the corners.
            val less = if (k == 0) 0.75f else if (k == LID) 0.6f else 1f
            val ux = (head[f] - head[near]) * less + if (k == 0) side * 0.02f else 0f
            val uy = (head[f + 1] - head[near + 1]) * less - 0.004f
            val uz = (head[f + 2] - head[near + 2]) * less
            val strong = SHADOW_STRENGTH[k]
            for (row in 0..3) {
                val up = SHADOW_UP[row]
                point(k + 1, row, head[a] + ux * up, head[a + 1] + uy * up, head[a + 2] + uz * up, strong * if (k == 0 && row == 0) 0.1f else SHADOW_ROW[row])
            }
        }
        // It fades out beside the eye.
        for (row in 0..3) {
            val a = (1 * ROWS + row) * 4
            point(0, row, grid[a] + side * 0.05f, grid[a + 1] - 0.012f, grid[a + 2] + 0.02f, 0f)
        }
        strip(LID + 2, 4)
    }

    private fun liner(lid: Int, fold: Int, side: Int, wing: Float) {
        val head = face.head
        for (k in 0..LID) {
            val a = (lid + k) * 3
            val near = (lid + k.coerceIn(1, 7)) * 3
            val f = (fold + (k - 1).coerceIn(0, 6)) * 3
            var ux = head[f] - head[near]
            var uy = head[f + 1] - head[near + 1]
            val long = hypot(ux, uy).coerceAtLeast(0.004f)
            ux /= long; uy /= long
            if (k == 0) {
                // Not along the wing, so that it starts as wide as the line.
                ux = 0f; uy = -1f
            }
            val thick = LINER[k] * (0.6f + 0.4f * wing)
            for (row in 0..3) {
                val up = when (row) { 0 -> -0.005f; 1 -> 0.0005f; 2 -> thick; else -> thick + 0.009f }
                point(k + 1, row, head[a] + ux * up, head[a + 1] + uy * up, head[a + 2], if (row == 1 || row == 2) if (k == LID) 0f else 1f else 0f)
            }
        }
        // The wing goes on in the direction of the lower lid and ends in a point.
        for (row in 0..3) {
            val a = (1 * ROWS + row) * 4
            val out = 0.012f + 0.036f * wing
            val up = (row - 1.5f) * 0.004f
            point(0, row, head[lid * 3] + side * (out - up * 0.45f), head[lid * 3 + 1] - out * 0.55f - up * 0.89f, grid[a + 2] + out * 0.6f, if (row == 1 || row == 2) 0.6f else 0f)
        }
        strip(LID + 2, 4)
    }

    /** Between the outer and the inner edge of the lips. What is inside the open mouth has no triangles at all. */
    private fun lips() {
        val head = face.head
        val n = LIP
        for (i in 0..n) {
            val o = (FaceMap.outerLips.first + i % n) * 3
            val e = (FaceMap.innerLips.first + i % n) * 3
            val dx = head[e] - head[o]
            val dy = head[e + 1] - head[o + 1]
            val dz = head[e + 2] - head[o + 2]
            val long = hypot(dx, dy).coerceAtLeast(0.004f)
            // Closed lips touch, but the finder leaves a thin line between them. It is filled up to the middle.
            val other = (FaceMap.innerLips.first + (n - i) % n) * 3
            val gap = hypot(head[other] - head[e], head[other + 1] - head[e + 1])
            val fill = 0.5f * ((0.045f - gap) / 0.02f).coerceIn(0f, 1f)
            for (row in 0..3) {
                // A soft edge that is as wide on thin lips as on full ones.
                val part = when (row) { 0 -> -0.009f / long; 1 -> (0.009f / long).coerceAtMost(0.4f); 2 -> 0.6f; else -> 1f }
                val more = if (row == 3) fill else 0f
                point(
                    i, row, head[o] + dx * part + (head[other] - head[e]) * more, head[o + 1] + dy * part + (head[other + 1] - head[e + 1]) * more,
                    head[o + 2] + dz * part, if (row == 0) 0f else 1f
                )
            }
        }
        strip(n + 1, 4)
    }

    private fun point(column: Int, row: Int, x: Float, y: Float, z: Float, strength: Float) {
        val at = (column * ROWS + row) * 4
        grid[at] = x; grid[at + 1] = y; grid[at + 2] = z; grid[at + 3] = strength
    }

    private fun strip(columns: Int, rows: Int) {
        for (c in 0 until columns - 1) for (r in 0 until rows - 1) {
            corner(c, r); corner(c + 1, r); corner(c, r + 1)
            corner(c, r + 1); corner(c + 1, r); corner(c + 1, r + 1)
        }
    }

    private fun corner(column: Int, row: Int) {
        val at = (column * ROWS + row) * 4
        corner(grid[at], grid[at + 1], grid[at + 2], grid[at + 3])
    }

    private fun corner(x: Float, y: Float, z: Float, strength: Float) {
        val at = count++ * SIZE
        corners[at] = face.pose.pictureX(x, y, z)
        corners[at + 1] = face.pose.pictureY(x, y, z) / ratio
        corners[at + 2] = strength * seen(x)
        corners[at + 3] = kind
        for (c in 0..2) corners[at + 4 + c] = gain[c]
    }

    /** 0..1: the far side of a face that looks away goes round the corner, and its makeup with it. */
    private fun seen(x: Float): Float {
        val turned = round * x
        val axes = face.pose.axes
        val facing = (axes[8] - axes[2] * turned) / hypot(1f, turned)
        return ((facing - 0.12f) / 0.25f).coerceIn(0f, 1f)
    }

    companion object {
        /** Numbers for one corner. */
        const val SIZE = 7
        const val ON_SKIN = 0f
        const val ON_LIPS = 1f
        const val ON_LASHES = 2f

        /** The colours that the shades were chosen on, at brightness 1. */
        private val USUAL_SKIN = floatArrayOf(1.16f, 0.96f, 0.8f)
        private val USUAL_LIPS = floatArrayOf(1.35f, 0.86f, 0.84f)

        private const val LID = 8
        private const val LIP = 20
        private const val ROUND = 20
        private const val ROWS = 4
        private const val COLUMNS = LIP + 1
        private const val CORNERS_OF_ONE = 2 * ROUND * 3 + 4 * (LID + 1) * 18 + LIP * 18
        private const val MOST_CORNERS = CORNERS_OF_ONE * FoundFaces.MAX

        private val SHADOW_STRENGTH = floatArrayOf(0.85f, 1f, 1f, 0.95f, 0.88f, 0.78f, 0.66f, 0.5f, 0f)
        private val SHADOW_UP = floatArrayOf(0f, 0.55f, 1.15f, 2.5f)
        private val SHADOW_ROW = floatArrayOf(1f, 1f, 0.66f, 0f)
        private val LINER = floatArrayOf(0.019f, 0.0165f, 0.0125f, 0.0105f, 0.009f, 0.0075f, 0.0055f, 0.004f, 0.002f)
    }
}
