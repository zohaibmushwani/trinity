package com.trinity.sample.camera

import android.graphics.Bitmap
import android.graphics.Canvas

/** One drawing of an effect. [draw] fills an area of [width] x [height] from 0,0. */
internal class ArtPiece(val width: Int, val height: Int, val draw: (Canvas) -> Unit) {
    var left = 0
        internal set
    var top = 0
        internal set
}

/** All drawings of one effect side by side, so that a whole effect is drawn from one texture. */
internal class ArtSheet(val pieces: List<ArtPiece>) {
    init {
        // Shelves, the tallest drawings first.
        var x = GAP
        var y = GAP
        var tall = 0
        for (piece in pieces.sortedByDescending { it.height }) {
            if (x + piece.width + GAP > SIDE) {
                x = GAP
                y += tall + GAP
                tall = 0
            }
            piece.left = x
            piece.top = y
            x += piece.width + GAP
            tall = maxOf(tall, piece.height)
        }
        check(y + tall + GAP <= SIDE) { "The drawings of an effect do not fit into one sheet" }
    }

    /** Draws the sheet with [side] pixels on each side. Takes a moment, so not on the GL or the main thread. */
    fun paint(side: Int = SIDE): Bitmap {
        val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(side / SIDE.toFloat(), side / SIDE.toFloat())
        for (piece in pieces) {
            canvas.save()
            canvas.translate(piece.left.toFloat(), piece.top.toFloat())
            canvas.clipRect(0, 0, piece.width, piece.height)
            piece.draw(canvas)
            canvas.restore()
        }
        return bitmap
    }

    companion object {
        /** A power of two, so that smaller copies can be made for faces far away. */
        const val SIDE = 1024
        /** Keeps drawings from running into each other in the smaller copies. */
        private const val GAP = 4
    }
}
