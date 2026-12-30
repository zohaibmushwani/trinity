package com.trinity.sample.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor

/** The studio is dark, so that the user's own video is the brightest thing in it. */
val StudioBackground = Color(0xFF0D0A16)
/** Sheets and dialogs that lie over the studio. */
val StudioDock = Color(0xFF1B1526)
val StudioSurfaceHigh = Color(0xFF2A2338)
val StudioSurfaceBright = Color(0xFF3D354F)
val StudioOutline = Color(0xFF6C6480)
val StudioHairline = Color(0xFF322A42)

val TextPrimary = Color(0xFFFFFFFF)
val TextSecondary = Color(0xFFCFC9DC)
val TextMuted = Color(0xFFA9A2BA)
/** Words on white and on the bright fills. */
val Ink = Color(0xFF1A1226)
val InkOnSun = Color(0xFF2A1600)

/** Everything about video. */
val VideoBlue = Color(0xFF6BA0FF)
/** Titles, captions and stickers. */
val TextPlum = Color(0xFFF57BD0)
/** Music and voice. */
val SoundAmber = Color(0xFFFFB93E)

/** Effects and transitions. */
val EffectViolet = Color(0xFFB794FF)
/** Speed. */
val SpeedSea = Color(0xFF5FE0CF)

val DangerRed = Color(0xFFFF7381)
val RecordRed = Color(0xFFFF4757)
val SuccessGreen = Color(0xFF5FE3AE)

/** See-through white, for controls that lie on the glow or on a picture. */
val Glass = Color.White.copy(alpha = 0.14f)
val GlassEdge = Color.White.copy(alpha = 0.18f)
/** Dark enough for white words over any picture. */
val Smoke = Color(0xFF0D0A16).copy(alpha = 0.6f)

/** The bright fills. Each tool keeps its own, so that it is found by colour as well as by name. */
object Fill {
    /** Only for the one main action of a screen. */
    val Sun = fade(0xFFFFCB52, 0xFFFF9A3D)
    val Sky = fade(0xFF6AA5FF, 0xFF3D6BFF)
    val Sea = fade(0xFF2FCDB8, 0xFF0B8F95)
    val Violet = fade(0xFFB07BFF, 0xFF7446F5)
    val Rose = fade(0xFFF567C4, 0xFFC23591)
    val Amber = fade(0xFFFFB52E, 0xFFFF7A45)
    val Coral = fade(0xFFFF7A85, 0xFFE0344B)
    val Slate = fade(0xFF5B5670, 0xFF3B3650)
    val White = SolidColor(Color.White)
    val Clear = SolidColor(Glass)

    /** Covers for songs, which have no picture of their own. */
    val Covers = listOf(Amber, Rose, Violet, Sea, Sky, Coral)

    private fun fade(from: Long, to: Long): Brush = Brush.linearGradient(listOf(Color(from), Color(to)))
}
