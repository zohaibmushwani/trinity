package com.trinity.sample.domain.engine

import com.trinity.sample.data.model.CaptionStyle
import com.trinity.sample.data.model.TextLook

/** The ready looks for captions. */
enum class CaptionLook(val look: TextLook?, val colorHex: String, val wordHex: String) {
    CLASSIC(null, "#FFFFFF", "#FFD84D"),
    BOLD(TextLook(edgeHex = "#000000", edge = 0.2f, isUpperCase = true), "#FFFFFF", "#FFE14D"),
    SUNNY(TextLook(edgeHex = "#000000", edge = 0.16f), "#FFE14D", "#FFFFFF"),
    BOX(TextLook(backHex = "#000000", backOpacity = 0.7f, backRound = 0.25f), "#FFFFFF", "#5FE3AE"),
    PAPER(TextLook(backHex = "#FFFFFF", backOpacity = 1f, backRound = 0.5f), "#14101F", "#E0344B"),
    GLOW(TextLook(glowHex = "#A855F7", glow = 0.5f), "#FFFFFF", "#7CF5FF"),
    NEON(TextLook(glowHex = "#00C2FF", glow = 0.6f), "#B8FBFF", "#FF6AD5"),
    SHADOW(TextLook(shadowHex = "#000000", shadow = 0.18f), "#FFFFFF", "#FFB93E"),
    SUNSET(TextLook(colorEndHex = "#FF6A3D", edgeHex = "#3A0D00", edge = 0.12f), "#FFE9A8", "#FFFFFF"),
    POP(TextLook(backHex = "#C23591", backOpacity = 0.95f, backRound = 1f, isItalic = true, isUpperCase = true), "#FFFFFF", "#FFF07A");

    /** Size, place and whether words light up stay as the user set them. */
    fun applyTo(style: CaptionStyle): CaptionStyle =
        style.copy(look = look, colorHex = colorHex, wordHex = if (style.wordHex == null) null else wordHex)

    fun isOn(style: CaptionStyle): Boolean = if (look == null) style.look == null else style.look == look && style.colorHex == colorHex

    companion object {
        fun of(style: CaptionStyle): CaptionLook? = entries.find { it.isOn(style) }
    }
}
