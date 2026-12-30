package com.trinity.sample.engine

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.util.StringTokenizer
import kotlin.math.roundToInt

/**
 * Reads .cube colour tables, which other video and photo apps save, into the table that the
 * engine uses: 64 squares of 64 x 64, blue from square to square, red to the right, green down.
 */
object CubeLut {
    const val SIDE = 512
    private const val STEPS = 64

    /** The table as ARGB pixels, or null if the lines are not a whole table of 2 to 65 steps. */
    fun read(lines: Sequence<String>): IntArray? {
        var size = 0
        var filled = 0
        var values = FloatArray(0)
        val low = floatArrayOf(0f, 0f, 0f)
        val high = floatArrayOf(1f, 1f, 1f)
        for (raw in lines) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val words = StringTokenizer(line)
            val first = words.nextToken()
            if (first[0].isLetter()) {
                when (first.uppercase()) {
                    "LUT_3D_SIZE" -> {
                        size = words.next()?.toIntOrNull()?.takeIf { it in 2..65 && values.isEmpty() } ?: return null
                        values = FloatArray(size * size * size * 3)
                    }
                    // One curve for each colour, which is another kind of table.
                    "LUT_1D_SIZE" -> return null
                    "DOMAIN_MIN" -> for (i in 0..2) low[i] = words.number() ?: return null
                    "DOMAIN_MAX" -> for (i in 0..2) high[i] = words.number() ?: return null
                }
                continue
            }
            if (filled + 3 > values.size) return null
            values[filled++] = first.toFloatOrNull()?.takeIf { it.isFinite() } ?: return null
            repeat(2) { values[filled++] = words.number() ?: return null }
        }
        if (size == 0 || filled != values.size || (0..2).any { high[it] <= low[it] }) return null
        return resample(values, size, low, high)
    }

    /** The colours between the steps are mixed from the eight around them. */
    private fun resample(values: FloatArray, size: Int, low: FloatArray, high: FloatArray): IntArray {
        // For every step of ours: the step of the file below it, and how far it is to the next one.
        val below = Array(3) { IntArray(STEPS) }
        val share = Array(3) { FloatArray(STEPS) }
        for (c in 0..2) for (i in 0 until STEPS) {
            val at = ((i / (STEPS - 1f) - low[c]) / (high[c] - low[c])).coerceIn(0f, 1f) * (size - 1)
            below[c][i] = at.toInt().coerceAtMost(size - 2)
            share[c][i] = at - below[c][i]
        }
        val out = IntArray(SIDE * SIDE)
        for (b in 0 until STEPS) for (g in 0 until STEPS) for (r in 0 until STEPS) {
            val start = (below[2][b] * size + below[1][g]) * size + below[0][r]
            var pixel = 0xFF
            for (c in 0..2) {
                fun value(db: Int, dg: Int, dr: Int) = values[(start + (db * size + dg) * size + dr) * 3 + c]
                fun row(db: Int, dg: Int) = value(db, dg, 0) + (value(db, dg, 1) - value(db, dg, 0)) * share[0][r]
                fun square(db: Int) = row(db, 0) + (row(db, 1) - row(db, 0)) * share[1][g]
                val mixed = square(0) + (square(1) - square(0)) * share[2][b]
                pixel = pixel shl 8 or (mixed.coerceIn(0f, 1f) * 255).roundToInt()
            }
            out[(b / 8 * STEPS + g) * SIDE + b % 8 * STEPS + r] = pixel
        }
        return out
    }

    private fun StringTokenizer.next(): String? = if (hasMoreTokens()) nextToken() else null
    private fun StringTokenizer.number(): Float? = next()?.toFloatOrNull()?.takeIf { it.isFinite() }

    /** The table at [path]: in the assets, or a full path for one the user added. */
    fun load(assets: AssetManager, path: String): Bitmap? {
        // Scaling would mix up the colours in the table.
        val plain = BitmapFactory.Options().apply { inScaled = false }
        val bitmap = if (path.startsWith("/")) BitmapFactory.decodeFile(path, plain) else assets.open(path).use { BitmapFactory.decodeStream(it, null, plain) }
        return bitmap?.takeIf { it.width == SIDE && it.height == SIDE }
    }
}
