package com.trinity.sample.data.repository

import com.trinity.sample.data.model.TextLook
import com.trinity.sample.data.model.TitleStyle

/** The ready looks for titles. Each is one tap; every part of it can be changed afterwards. */
object TitleStyles {
    /** What a new title has. */
    val First = TitleStyle("clean", "#FFFFFF", TextLook("lexend", shadowHex = "#B3000000", shadow = 0.06f, shadowBlur = 1f))

    val ready = listOf(
        First,
        TitleStyle("outline", "#FFFFFF", TextLook("lexend", edgeHex = "#000000", edge = 0.2f)),
        TitleStyle("viral", "#FFE600", TextLook("anton", edgeHex = "#000000", edge = 0.2f, shadowHex = "#000000", shadow = 0.1f, shadowBlur = 0f, isUpperCase = true)),
        TitleStyle("fire", "#FFE259", TextLook("anton", colorEndHex = "#FF3D2E", edgeHex = "#3A0508", edge = 0.14f, glowHex = "#FF6A1A", glow = 0.4f, isUpperCase = true)),
        TitleStyle("neon_pink", "#FFFFFF", TextLook("monoton", glowHex = "#FF2BD6", glow = 0.5f)),
        TitleStyle("neon_blue", "#E8FDFF", TextLook("righteous", edgeHex = "#19C8FF", edge = 0.05f, glowHex = "#19A8FF", glow = 0.55f)),
        TitleStyle("tag", "#1A1226", TextLook("lexend", backHex = "#FFFFFF", backOpacity = 1f, backRound = 0.5f, backFollowsLines = true)),
        TitleStyle("yellow_tag", "#111111", TextLook("bebas", backHex = "#FFD60A", backOpacity = 1f, backRound = 0f, letterSpacing = 0.04f, isUpperCase = true)),
        TitleStyle("sunset", "#FFD36E", TextLook("titan", colorEndHex = "#FF4D8D", edgeHex = "#FFFFFF", edge = 0.16f, shadowHex = "#99000000", shadow = 0.08f, shadowBlur = 0.6f)),
        TitleStyle("candy", "#FF8AE2", TextLook("titan", colorEndHex = "#8A5CFF", edgeHex = "#FFFFFF", edge = 0.22f, shadowHex = "#5B2BD9", shadow = 0.12f, shadowBlur = 0f)),
        TitleStyle("comic", "#FFFFFF", TextLook("bangers", edgeHex = "#111111", edge = 0.18f, shadowHex = "#FF2E4C", shadow = 0.14f, shadowBlur = 0f, letterSpacing = 0.04f)),
        TitleStyle("pop", "#FFE600", TextLook("bangers", colorEndHex = "#FF7A00", edgeHex = "#1B0F3B", edge = 0.2f, shadowHex = "#23D5FF", shadow = 0.12f, shadowBlur = 0f, letterSpacing = 0.04f, isItalic = true)),
        TitleStyle("elegant", "#FFF6E5", TextLook("dm_serif", shadowHex = "#99000000", shadow = 0.05f, shadowBlur = 1f)),
        TitleStyle("gold", "#FFF3B0", TextLook("dm_serif", colorEndHex = "#C98A1B", edgeHex = "#4A2C05", edge = 0.05f, shadowHex = "#B3000000", shadow = 0.07f, shadowBlur = 0.6f)),
        TitleStyle("cinema", "#FFFFFF", TextLook("bebas", shadowHex = "#80000000", shadow = 0.05f, shadowBlur = 1f, letterSpacing = 0.28f, isUpperCase = true)),
        TitleStyle("brush", "#FFFFFF", TextLook("pacifico", shadowHex = "#E0247A", shadow = 0.08f, shadowBlur = 0f)),
        TitleStyle("love", "#FFFFFF", TextLook("pacifico", glowHex = "#FF3B6B", glow = 0.45f)),
        TitleStyle("note", "#2B2118", TextLook("patrick", backHex = "#FFF1B8", backOpacity = 1f, backRound = 0.15f)),
        TitleStyle("marker", "#FFFFFF", TextLook("patrick", edgeHex = "#1F1F1F", edge = 0.12f)),
        TitleStyle("typed", "#F4F1E8", TextLook("courier", backHex = "#000000", backOpacity = 0.8f, backRound = 0f, backFollowsLines = true)),
        TitleStyle("retro", "#FF7A59", TextLook("righteous", edgeHex = "#FFF3DC", edge = 0.14f, shadowHex = "#2A6F75", shadow = 0.16f, shadowBlur = 0f)),
        TitleStyle("ice", "#FFFFFF", TextLook("righteous", colorEndHex = "#6FD3FF", edgeHex = "#0B3B8C", edge = 0.12f, glowHex = "#8FE3FF", glow = 0.25f)),
        TitleStyle("news", "#FFFFFF", TextLook("anton", backHex = "#E0162B", backOpacity = 1f, backRound = 0.1f, isUpperCase = true)),
        TitleStyle("bubble", "#FFFFFF", TextLook("lexend", backHex = "#6C4DFF", backOpacity = 0.95f, backRound = 1f)),
        TitleStyle("mint", "#7CFFCB", TextLook("lexend", colorEndHex = "#00B8A9", edgeHex = "#02332F", edge = 0.14f)),
        TitleStyle("headline", "#FFFFFF", TextLook("lalezar", edgeHex = "#000000", edge = 0.14f, shadowHex = "#FFB000", shadow = 0.1f, shadowBlur = 0f)),
        TitleStyle("poem", "#FFF7E0", TextLook("nastaliq", shadowHex = "#CC000000", shadow = 0.06f, shadowBlur = 0.8f))
    )
}
