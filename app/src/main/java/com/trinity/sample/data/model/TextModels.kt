package com.trinity.sample.data.model

enum class TextSide { LEFT, CENTER, RIGHT }

/** How letters are drawn. Sizes are shares of the letter height, so they fit any canvas. */
data class TextLook(
    /** A font of TextFonts. An unknown one falls back to the first. */
    val fontId: String = "system",
    /** The second colour of a vertical blend, or null for one colour. */
    val colorEndHex: String? = null,
    val edgeHex: String? = null,
    val edge: Float = 0.12f,                // 0f .. 0.3f
    val shadowHex: String? = null,
    val shadow: Float = 0.1f,               // 0f .. 0.4f
    val shadowBlur: Float = 0.6f,           // 0f a hard edge .. 1f soft
    val glowHex: String? = null,
    val glow: Float = 0.35f,                // 0f .. 0.8f
    val backHex: String? = null,
    val backOpacity: Float = 0.6f,
    val backRound: Float = 0.3f,            // 0f square .. 1f round
    /** The back follows each line instead of being one box. */
    val backFollowsLines: Boolean = false,
    val side: TextSide = TextSide.CENTER,
    val letterSpacing: Float = 0f,          // -0.05f .. 0.5f
    val lineSpacing: Float = 1f,            // 0.8f .. 2f
    val isItalic: Boolean = false,
    val isUpperCase: Boolean = false
) {
    /** The same look, safe to draw. A saved file can hold nulls and wild numbers, whatever the types say. */
    @Suppress("USELESS_CAST", "USELESS_ELVIS")
    fun checked(): TextLook = copy(
        fontId = (fontId as String?) ?: "system", side = (side as TextSide?) ?: TextSide.CENTER,
        edge = edge.within(0f, 0.3f), shadow = shadow.within(0f, 0.4f), shadowBlur = shadowBlur.within(0f, 1f), glow = glow.within(0f, 0.8f),
        backOpacity = backOpacity.within(0f, 1f), backRound = backRound.within(0f, 1f),
        letterSpacing = letterSpacing.within(-0.05f, 0.5f), lineSpacing = lineSpacing.within(0.8f, 2f)
    )
}

private fun Float.within(least: Float, most: Float) = if (isNaN()) least else coerceIn(least, most)

/** A ready look with its main colour. */
data class TitleStyle(val id: String, val colorHex: String, val look: TextLook)

/** What [TextStylePreset] looks like as a [TextLook], so that a title of an older project can be changed further. */
fun TextStylePreset.asTitleStyle(colorHex: String): TitleStyle = when (this) {
    TextStylePreset.PILL -> TitleStyle(name, colorHex, TextLook(backHex = "#000000", backOpacity = 0.65f, backRound = 0.7f))
    TextStylePreset.OUTLINE -> TitleStyle(name, colorHex, TextLook(edgeHex = "#000000", edge = 0.12f))
    TextStylePreset.NEON -> TitleStyle(name, "#FFFFFF", TextLook(glowHex = colorHex, glow = 0.35f))
    TextStylePreset.SUBTITLE -> TitleStyle(name, colorHex, TextLook(backHex = "#000000", backOpacity = 0.55f, backRound = 0.2f))
}

/** One look and one place for all captions, so that they always match. */
data class CaptionStyle(
    /** Null draws captions as projects made before this did. */
    val look: TextLook? = null,
    val colorHex: String = "#FFFFFF",
    /** The word being said gets this colour. Null colours nothing. */
    val wordHex: String? = null,
    val size: Float = 1f,                   // 0.6f .. 2f
    val positionY: Float = 0.86f            // 0.08f .. 0.92f
)
