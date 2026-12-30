package com.trinity.sample.camera

import androidx.annotation.StringRes
import com.trinity.sample.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** Something to wear on the face: its parts, back to front. */
internal class FaceEffect(val id: String, @param:StringRes val label: Int, val parts: List<Part>) {
    val sheet = ArtSheet(parts.map { it.art }.distinct())
}

/** The effects for faces, in the order of the panel. All pictures are drawn by [FaceArt]. */
internal object FaceEffects {
    /** How far behind the hairline ears grow: on the top of the head, also when it is turned to the side. */
    private const val EARS = 0.46f
    /** A nose of an animal sits a little into the person's own, so that it does not float in front of a profile. */
    private const val NOSE = 0.05f

    val all: List<FaceEffect> by lazy { listOf(cat(), dog(), bunny(), sunglasses(), crown(), flowers(), hearts(), blush(), moustache(), halo()) }

    fun find(id: String?): FaceEffect? = all.firstOrNull { it.id == id }

    private fun cat(): FaceEffect {
        val ear = ArtPiece(250, 270, FaceArt::catEar)
        val nose = ArtPiece(150, 110, FaceArt::catNose)
        val whiskers = ArtPiece(330, 200, FaceArt::whiskers)
        // An ear twitches now and then, never both at once.
        fun ear(side: Int, later: Float) = Part(
            ear, FaceMap.TOP, x = side * 0.35f, y = -0.13f, z = EARS, width = 0.5f, pivotY = 0.9f, roll = side * 8f, isMirrored = side > 0
        ) { keepUp(); roll = 1.2f * wave(time, 3.1f) - 9f * twitch(time + later, 3.7f) }
        fun whiskers(side: Int) = Part(
            whiskers, FaceMap.NOSE_BASE, x = side * 0.15f, y = 0.0f, z = 0.05f, width = 0.42f, pivotX = 0.96f, pivotY = 0.5f, turn = side * 24f,
            isMirrored = side > 0
        ) { roll = 2.4f * wave(time, 2.3f) }
        return FaceEffect(
            "cat", R.string.face_cat,
            listOf(ear(-1, 0f), ear(1, 1.6f), whiskers(-1), whiskers(1), Part(nose, FaceMap.NOSE_TIP, y = 0.01f, z = NOSE, width = 0.23f))
        )
    }

    private fun dog(): FaceEffect {
        val ear = ArtPiece(260, 370, FaceArt::dogEar)
        val nose = ArtPiece(230, 170, FaceArt::dogNose)
        val tongue = ArtPiece(170, 260, FaceArt::tongue)
        fun ear(side: Int) = Part(
            ear, FaceMap.TOP, x = side * 0.38f, y = -0.15f, z = EARS, width = 0.54f, pivotX = 0.8f, pivotY = 0.12f, roll = side * -10f,
            turn = side * 36f, isMirrored = side > 0
        ) { keepUp(); roll = 2.5f * wave(time, 2.6f) }
        return FaceEffect(
            "dog", R.string.face_dog,
            listOf(
                ear(-1), ear(1),
                // The tongue comes out when the mouth opens wide, not for a smile.
                Part(tongue, FaceMap.LOWER_LIP, y = -0.015f, z = -0.02f, width = 0.23f, pivotY = 0.05f) {
                    val out = ((mouth - 0.6f) / 0.25f).coerceIn(0f, 1f)
                    alpha = (out * 4).coerceAtMost(1f)
                    scaleY = out * (1 + 0.05f * wave(time, 0.5f))
                    scaleX = 0.8f + 0.2f * out
                    roll = 2f * wave(time, 1.1f)
                },
                Part(nose, FaceMap.NOSE_TIP, y = 0.005f, z = NOSE, width = 0.29f)
            )
        )
    }

    private fun bunny(): FaceEffect {
        val ear = ArtPiece(210, 500, FaceArt::bunnyEar)
        val nose = ArtPiece(130, 100, FaceArt::bunnyNose)
        val cheek = ArtPiece(200, 160, FaceArt::pinkCheek)
        fun ear(side: Int, later: Float) = Part(
            ear, FaceMap.TOP, x = side * 0.21f, y = -0.15f, z = EARS, width = 0.36f, pivotY = 0.95f, roll = side * 11f, isMirrored = side > 0
        ) { keepUp(); roll = 2.6f * wave(time + later, 2.8f) - 10f * twitch(time + later, 4.3f) }
        fun cheek(side: Int) = Part(cheek, if (side < 0) FaceMap.LEFT_CHEEK else FaceMap.RIGHT_CHEEK, y = 0.04f, width = 0.27f, turn = side * 28f, isPaint = true)
        return FaceEffect(
            "bunny", R.string.face_bunny,
            listOf(
                ear(-1, 0f), ear(1, 1.9f), cheek(-1), cheek(1),
                // It sniffs.
                Part(nose, FaceMap.NOSE_TIP, y = 0.02f, z = NOSE, width = 0.18f) { y = -0.008f * twitch(time, 2.1f); scaleX = 1 + 0.05f * twitch(time, 2.1f) }
            )
        )
    }

    private fun sunglasses(): FaceEffect {
        val front = ArtPiece(1000, 360, FaceArt::sunglasses)
        val arm = ArtPiece(420, 90, FaceArt::glassesArm)
        val glint = ArtPiece(180, 180, FaceArt::sparkle)
        fun arm(side: Int) = Part(
            arm, FaceMap.BRIDGE, x = side * 0.52f, y = -0.012f, z = 0.12f, width = 0.4f, pivotX = 1f, turn = side * 90f, isMirrored = side > 0
        )
        return FaceEffect(
            "sunglasses", R.string.face_sunglasses,
            listOf(
                arm(-1), arm(1),
                Part(front, FaceMap.BRIDGE, y = 0.055f, z = -0.03f, width = 1.12f, bend = 1f),
                Part(glint, FaceMap.BRIDGE, x = 0.36f, y = -0.05f, z = -0.03f, width = 0.24f, isFloating = true) { shine(time, 3.4f) }
            )
        )
    }

    private fun crown(): FaceEffect {
        val crown = ArtPiece(1016, 460, FaceArt::crown)
        val star = ArtPiece(180, 180, FaceArt::sparkle)
        val round = 0.47f
        val lean = -9f
        val y = -0.15f
        val z = 0.2f
        // A full ring: first what is seen of its inside, then its outside.
        fun half(isBack: Boolean, isInside: Boolean) = ring(crown, y, z, 0.95f, round, lean, isBack, isInside)
        fun star(x: Float, high: Float, later: Float) =
            Part(star, FaceMap.TOP, x = x, y = y - high, z = z, width = 0.2f, isFloating = true) { shine(time + later, 2.7f) }
        return FaceEffect(
            "crown", R.string.face_crown,
            listOf(
                half(isBack = true, isInside = true), half(isBack = false, isInside = true),
                half(isBack = true, isInside = false), half(isBack = false, isInside = false),
                star(0.02f, 0.5f, 0f), star(-0.3f, 0.36f, 0.9f), star(0.27f, 0.2f, 1.8f)
            )
        )
    }

    private fun flowers(): FaceEffect {
        val wreath = ArtPiece(1016, 330, FaceArt::flowers)
        val petal = ArtPiece(110, 90, FaceArt::petal)
        // Two petals come loose and sail down beside the face.
        fun petal(side: Int, later: Float) = Part(
            petal, FaceMap.BRIDGE, x = side * 0.62f, y = -0.3f, z = 0.1f, width = 0.11f, isFloating = true, isMirrored = side > 0
        ) {
            val way = part(time + later, 5.2f)
            x = 0.07f * wave(time + later, 1.9f)
            y = way * 1.25f
            roll = 40f * wave(time + later, 1.9f) + 120f * way
            alpha = ends(way)
        }
        return FaceEffect(
            "flowers", R.string.face_flowers,
            listOf(
                petal(-1, 1.4f), petal(1, 3.8f),
                ring(wreath, -0.02f, -0.03f, 0.62f, 0.52f, 14f, isBack = true), ring(wreath, -0.02f, -0.03f, 0.62f, 0.52f, 14f, isBack = false)
            )
        )
    }

    private fun hearts(): FaceEffect {
        val colors = listOf(ArtPiece(220, 210, FaceArt::roseHeart), ArtPiece(220, 210, FaceArt::coralHeart), ArtPiece(220, 210, FaceArt::violetHeart))
        val cheek = ArtPiece(200, 160, FaceArt::pinkCheek)
        fun cheek(side: Int) = Part(cheek, if (side < 0) FaceMap.LEFT_CHEEK else FaceMap.RIGHT_CHEEK, y = 0.03f, width = 0.3f, turn = side * 28f, isPaint = true)
        val rising = List(9) { i ->
            val side = if (i % 2 == 0) -1 else 1
            val out = floatArrayOf(0.5f, 0.6f, 0.34f, 0.42f, 0.66f, 0.2f, 0.12f, 0.56f, 0.44f)[i]
            val large = floatArrayOf(0.2f, 0.15f, 0.13f, 0.2f, 0.12f, 0.16f, 0.12f, 0.19f, 0.13f)[i]
            Part(colors[i % 3], FaceMap.TOP, x = side * out, y = 0.18f - (0.6f - out).coerceAtLeast(0f) * 0.7f, z = 0.15f, width = large, isFloating = true) {
                val way = part(time + i * 0.41f, 3.7f)
                x = 0.05f * wave(time + i * 0.7f, 1.7f)
                y = -0.72f * way
                roll = 12f * wave(time + i, 2.1f)
                // Pops up, then shrinks a little while it flies off.
                val size = if (way < 0.16f) pop(way / 0.16f) else 1f - 0.25f * way
                scale(size)
                alpha = ends(way)
            }
        }
        return FaceEffect("hearts", R.string.face_hearts, listOf(cheek(-1), cheek(1)) + rising)
    }

    private fun blush(): FaceEffect {
        val cheek = ArtPiece(330, 230, FaceArt::blush)
        val freckles = ArtPiece(620, 220, FaceArt::freckles)
        val glitter = ArtPiece(180, 180, FaceArt::sparkle)
        fun cheek(side: Int) = Part(
            cheek, if (side < 0) FaceMap.LEFT_CHEEK else FaceMap.RIGHT_CHEEK, x = side * -0.03f, y = -0.03f, width = 0.4f, turn = side * 34f, roll = side * -14f,
            isMirrored = side > 0, isPaint = true
        )
        fun glitter(anchor: Int, x: Float, y: Float, large: Float, later: Float) =
            Part(glitter, anchor, x = x, y = y, z = -0.02f, width = large, isFloating = true) { shine(time + later, 3.1f) }
        return FaceEffect(
            "blush", R.string.face_blush,
            listOf(
                cheek(-1), cheek(1),
                Part(freckles, FaceMap.BRIDGE, y = 0.2f, width = 0.72f, bend = 0.45f, isPaint = true),
                glitter(FaceMap.LEFT_CHEEK, -0.05f, -0.1f, 0.1f, 0f), glitter(FaceMap.RIGHT_CHEEK, 0.06f, -0.09f, 0.1f, 1.3f),
                glitter(FaceMap.NOSE_TIP, 0.012f, -0.03f, 0.08f, 2.2f)
            )
        )
    }

    private fun moustache(): FaceEffect {
        val hair = ArtPiece(640, 230, FaceArt::moustache)
        return FaceEffect(
            "moustache", R.string.face_moustache,
            listOf(
                // It lifts at its ends when the mouth moves.
                Part(hair, FaceMap.LIP_GROOVE, y = 0f, z = -0.03f, width = 0.62f, pivotY = 0.42f, bend = 0.42f) {
                    scaleX = 1 + 0.06f * mouth
                    y = -0.015f * mouth
                    roll = 1.2f * wave(time, 2.2f)
                }
            )
        )
    }

    private fun halo(): FaceEffect {
        val ring = ArtPiece(800, 800, FaceArt::halo)
        val star = ArtPiece(180, 180, FaceArt::sparkle)
        fun PartMove.float() { y = 0.018f * wave(time, 3f) }
        val stars = List(6) { i ->
            val x = floatArrayOf(-0.52f, 0.5f, -0.3f, 0.34f, -0.62f, 0.6f)[i]
            val y = floatArrayOf(-0.3f, -0.36f, -0.62f, -0.64f, 0.02f, -0.06f)[i]
            Part(star, FaceMap.TOP, x = x, y = y, z = 0.2f, width = if (i < 2) 0.2f else 0.14f, isFloating = true) {
                shine(time + i * 0.6f, 2.4f)
                this.y = -0.05f * part(time + i * 0.6f, 2.4f)
            }
        }
        return FaceEffect(
            "halo", R.string.face_halo,
            listOf(Part(ring, FaceMap.TOP, y = -0.56f, z = 0.5f, width = 1.0f, lean = -72f, hasTwoSides = true) { float() }) + stars
        )
    }

    /** One half of something round the head. [y] and [z] are the place of its front; the halves meet beside the ears. */
    private fun ring(art: ArtPiece, y: Float, z: Float, pivotY: Float, round: Float, lean: Float, isBack: Boolean, isInside: Boolean = false): Part {
        val angle = lean * PI / 180
        return Part(
            art, FaceMap.TOP, y = if (isBack) y + 2 * round * sin(angle).toFloat() else y, z = if (isBack) z + 2 * round * cos(angle).toFloat() else z,
            width = PI.toFloat() * round, pivotY = pivotY, lean = if (isBack) -lean else lean, turn = if (isBack) 180f else 0f, bend = round, isInside = isInside
        )
    }

    /** Ears would go down behind the forehead of someone who looks up. They come to the front then. */
    private fun PartMove.keepUp() {
        z = -0.34f * chinUp
    }

    /** -1..1 and back, once in [every] seconds. */
    private fun wave(time: Float, every: Float) = sin(time / every * 2 * PI).toFloat()

    /** 0..1, over and over. */
    private fun part(time: Float, every: Float) = time / every - floor(time / every)

    /** Nothing for most of the time, then two quick movements. */
    private fun twitch(time: Float, every: Float): Float {
        val at = part(time, every) * every
        return if (at > 0.5f) 0f else sin(at / 0.5f * 2 * PI).toFloat().let { it * it } * (1 - at)
    }

    /** Lets a star light up for a moment. */
    private fun PartMove.shine(time: Float, every: Float) {
        val at = part(time, every) / 0.45f
        val light = if (at >= 1f) 0f else sin(at * PI).toFloat()
        alpha = light
        scale(0.4f + 0.6f * light)
        roll = 30f * at
    }

    private fun ends(way: Float) = minOf(way / 0.08f, (1 - way) / 0.3f, 1f).coerceAtLeast(0f)

    /** From nothing to full size, a little too large on the way. */
    private fun pop(x: Float) = 1 + 2.7f * (x - 1) * (x - 1) * (x - 1) + 1.7f * (x - 1) * (x - 1)
}
