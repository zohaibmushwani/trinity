package com.trinity.sample.data.model

/**
 * The part of a picture that is kept, as shares of the picture after its quarter turns. With
 * [Framing.straightenDeg] it may reach beyond the picture; see FramingMath.
 */
data class CropArea(val left: Float = 0f, val top: Float = 0f, val right: Float = 1f, val bottom: Float = 1f) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

/** How a picture is cut and turned before it is placed on the canvas. */
data class Framing(
    val crop: CropArea = CropArea(),
    /** Clockwise turns of 90 degrees, 0 to 3. */
    val quarterTurns: Int = 0,
    /** Small turn to set a tilted picture straight, clockwise. The crop never shows anything beside the picture. */
    val straightenDeg: Float = 0f,          // -45f .. +45f
    val mirrorX: Boolean = false,
    val mirrorY: Boolean = false
) {
    val isDefault: Boolean get() = this == Framing()
}

/** Where the main picture is on the canvas. */
data class Place(
    val scale: Float = 1f,                  // 0.1f .. 5f
    val offsetX: Float = 0f,                // share of the canvas
    val offsetY: Float = 0f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f
)

/** Filter and colours of one clip. */
data class ClipLook(
    val filterId: String = "original",
    val filterIntensity: Float = 1f,
    val adjustments: ColorAdjustments = ColorAdjustments()
)

/** How something comes in or goes away. Projects save the name. */
enum class EnterPreset(val isTextOnly: Boolean = false) {
    NONE, FADE, SLIDE_LEFT, SLIDE_RIGHT, SLIDE_UP, SLIDE_DOWN, GROW, SHRINK, POP, SPIN, DROP,
    /** One letter after the other. */
    TYPE(isTextOnly = true)
}

/** Movement that goes on all the time. */
enum class LoopPreset { NONE, PULSE, SWING, FLOAT, SHAKE, BLINK, TURN }

data class Motion(
    val enter: EnterPreset = EnterPreset.NONE,
    val enterMs: Long = 600L,
    val leave: EnterPreset = EnterPreset.NONE,
    val leaveMs: Long = 600L,
    val loop: LoopPreset = LoopPreset.NONE
) {
    val isDefault: Boolean get() = enter == EnterPreset.NONE && leave == EnterPreset.NONE && loop == LoopPreset.NONE
}

/** The picture that stands for the finished video in the gallery and in Trinity. */
data class Cover(
    val atMs: Long = 0L,
    val text: String = "",
    val look: TextLook = TextLook(),
    val colorHex: String = "#FFFFFF"
)
