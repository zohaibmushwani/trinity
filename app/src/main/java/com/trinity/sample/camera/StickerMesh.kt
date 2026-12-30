package com.trinity.sample.camera

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** What one part of an effect does at one moment. Reused, so that nothing is made anew for a frame. */
internal class PartMove {
    /** Seconds since the camera started. */
    var time = 0f
    /** How far the mouth is open, 0..1. */
    var mouth = 0f
    /** How far the chin is up, 0..1. */
    var chinUp = 0f

    /** In face widths, along the head's own axes. */
    var x = 0f
    var y = 0f
    var z = 0f
    var scaleX = 1f
    var scaleY = 1f
    /** Degrees, clockwise. */
    var roll = 0f
    var alpha = 1f

    fun reset() {
        x = 0f; y = 0f; z = 0f; scaleX = 1f; scaleY = 1f; roll = 0f; alpha = 1f
    }

    fun scale(by: Float) {
        scaleX = by
        scaleY = by
    }
}

/**
 * One picture of an effect and its place on the head. All lengths are in face widths along the head's own axes, so that a
 * part turns, shrinks and leans with the head: x to the right, y down the face, z into the head.
 */
internal class Part(
    val art: ArtPiece,
    /** The point of the [FaceMap] that the part holds on to. */
    val anchor: Int,
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f,
    val width: Float,
    val height: Float = width * art.height / art.width,
    /** The point of the picture that lies on the anchor. */
    val pivotX: Float = 0.5f,
    val pivotY: Float = 0.5f,
    /** How the part itself is turned, in degrees: clockwise, its top away from the camera, its right side away from the camera. */
    val roll: Float = 0f,
    val lean: Float = 0f,
    val turn: Float = 0f,
    /** The part lies around an upright cylinder with this radius; 0 is flat. */
    val bend: Float = 0f,
    val isMirrored: Boolean = false,
    /** Always turned to the camera, as things that float in the air. */
    val isFloating: Boolean = false,
    /** Seen from both sides, or only from its front. */
    val hasTwoSides: Boolean = false,
    /** The part is seen from its inside, in its own shadow. */
    val isInside: Boolean = false,
    /** Lies on the skin like paint, so it gets no more light than the skin. */
    val isPaint: Boolean = false,
    val move: (PartMove.() -> Unit)? = null
)

/** The corners of everything that is drawn on the faces of one frame, as triangles. */
internal class StickerMesh {
    /** x and y in the picture, 0..1 from its top left corner. */
    val places = FloatArray(MOST_CORNERS * 2)
    /** x and y in the sheet of pictures, 0..1 from its top left corner. */
    val pictures = FloatArray(MOST_CORNERS * 2)
    /** How visible and how bright a corner is, 0..1. */
    val tones = FloatArray(MOST_CORNERS * 2)
    var corners = 0
        private set

    private val move = PartMove()
    private val column = FloatArray((MOST_COLUMNS + 1) * 6)

    fun clear() {
        corners = 0
    }

    /** Adds [effect] on [face]. [ratio] is the picture's height divided by its width. */
    fun add(effect: FaceEffect, face: TrackedFace, seconds: Float, light: Float, ratio: Float) {
        move.time = seconds
        move.mouth = face.mouth
        move.chinUp = (-face.pose.axes[5] / 0.35f).coerceIn(0f, 1f)
        for (part in effect.parts) {
            move.reset()
            part.move?.invoke(move)
            if (move.alpha > 0.004f && move.scaleX != 0f && move.scaleY != 0f) add(part, face, light, ratio)
        }
    }

    private fun add(part: Part, face: TrackedFace, light: Float, ratio: Float) {
        val columns = if (part.bend > 0f) MOST_COLUMNS else 1
        if (corners + columns * 6 > MOST_CORNERS) return
        val pose = face.pose
        val head = face.head
        val ax = head[part.anchor * 3] + part.x + move.x
        val ay = head[part.anchor * 3 + 1] + part.y + move.y
        val az = head[part.anchor * 3 + 2] + part.z + move.z
        val roll = radians(part.roll + if (part.isMirrored) -move.roll else move.roll)
        val cr = cos(roll); val sr = sin(roll)
        val cl = cos(radians(part.lean)); val sl = sin(radians(part.lean))
        val ct = cos(radians(part.turn)); val st = sin(radians(part.turn))
        val lit = if (part.isPaint) minOf(light, (0.2f + 1.9f * Shade.brightness(face.colors, 0)).coerceAtLeast(0.35f)) else light
        // What floats is only rolled with the head, not turned away with it.
        val fx = cos(pose.roll); val fy = sin(pose.roll)

        for (i in 0..columns) {
            val across = i / columns.toFloat()
            val flat = (across - if (part.isMirrored) 1 - part.pivotX else part.pivotX) * part.width
            val angle = if (part.bend > 0f) flat / part.bend else 0f
            val bx = (if (part.bend > 0f) part.bend * sin(angle) else flat) * move.scaleX
            val bz = if (part.bend > 0f) part.bend * (1 - cos(angle)) else 0f
            val nx = sin(angle); val nz = -cos(angle)

            // The front as the part itself is turned: lean, then turn. Roll does not matter much for how it catches the light.
            val leanedNy = nz * sl; val leanedNz = nz * cl
            val turnedNx = nx * ct - leanedNz * st
            val turnedNz = nx * st + leanedNz * ct
            val toCamera = -(pose.axes[2] * turnedNx + pose.axes[5] * leanedNy + pose.axes[8] * turnedNz)
            val facing = when {
                part.isFloating || part.hasTwoSides -> 1f
                part.isInside -> -toCamera
                else -> toCamera
            }
            // The inside of a ring is only seen from above. From below there is the head.
            val open = if (part.isInside) (pose.axes[5] / 0.15f).coerceIn(0f, 1f) else 1f
            // Something flat that is seen from its edge is only a line, so it goes earlier.
            val seen = (facing / if (part.bend > 0f) 0.3f else 0.4f).coerceIn(0f, 1f) * open

            for (row in 0..1) {
                val by = (row - part.pivotY) * part.height * move.scaleY
                val rx = bx * cr - by * sr
                val ry = bx * sr + by * cr
                val ly = ry * cl + bz * sl
                val lz = -ry * sl + bz * cl
                val tx = rx * ct - lz * st
                val tz = rx * st + lz * ct
                val x: Float
                val y: Float
                if (part.isFloating) {
                    x = pose.pictureX(ax, ay, az) + pose.size * (fx * rx - fy * ry)
                    y = pose.pictureY(ax, ay, az) + pose.size * (fy * rx + fx * ry)
                } else {
                    x = pose.pictureX(ax + tx, ay + ly, az + tz)
                    y = pose.pictureY(ax + tx, ay + ly, az + tz)
                }
                column[i * 6 + row * 2] = x
                column[i * 6 + row * 2 + 1] = y / ratio
            }
            column[i * 6 + 4] = move.alpha * face.alpha * seen * seen * (3 - 2 * seen)
            // A little darker where a round part turns away.
            column[i * 6 + 5] = lit * if (part.isInside) 0.5f else if (part.bend > 0f) 0.72f + 0.28f * facing.coerceIn(0f, 1f) else 1f
        }

        val art = part.art
        for (i in 0 until columns) {
            corner(art, part, columns, i, 0)
            corner(art, part, columns, i + 1, 0)
            corner(art, part, columns, i, 1)
            corner(art, part, columns, i, 1)
            corner(art, part, columns, i + 1, 0)
            corner(art, part, columns, i + 1, 1)
        }
    }

    private fun corner(art: ArtPiece, part: Part, columns: Int, i: Int, row: Int) {
        val across = if (part.isMirrored) 1 - i / columns.toFloat() else i / columns.toFloat()
        places[corners * 2] = column[i * 6 + row * 2]
        places[corners * 2 + 1] = column[i * 6 + row * 2 + 1]
        pictures[corners * 2] = (art.left + across * art.width) / ArtSheet.SIDE
        pictures[corners * 2 + 1] = (art.top + row * art.height).toFloat() / ArtSheet.SIDE
        tones[corners * 2] = column[i * 6 + 4]
        tones[corners * 2 + 1] = column[i * 6 + 5]
        corners++
    }

    companion object {
        const val MOST_COLUMNS = 14
        const val MOST_CORNERS = FoundFaces.MAX * 90 * 6

        private fun radians(degrees: Float) = degrees * (PI / 180).toFloat()
    }
}
