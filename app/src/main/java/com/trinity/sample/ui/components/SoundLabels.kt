package com.trinity.sample.ui.components

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.trinity.sample.R
import com.trinity.sample.engine.MixGroup
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.SoundAmber
import com.trinity.sample.ui.theme.TextPlum
import com.trinity.sample.ui.theme.VideoBlue

/** Names of the sounds that come with the app, by their id in assets/sounds. */
private val SoundNames = mapOf(
    "lofi" to R.string.song_lofi, "upbeat" to R.string.song_upbeat, "ambient" to R.string.song_ambient,
    "acoustic" to R.string.song_acoustic, "cinematic" to R.string.song_cinematic, "bazaar" to R.string.song_bazaar,
    "whoosh_soft" to R.string.sfx_whoosh_soft, "whoosh_fast" to R.string.sfx_whoosh_fast, "whoosh_deep" to R.string.sfx_whoosh_deep,
    "swoosh" to R.string.sfx_swoosh, "riser" to R.string.sfx_riser, "impact" to R.string.sfx_impact, "boom" to R.string.sfx_boom,
    "pop" to R.string.sfx_pop, "click" to R.string.sfx_click, "tick" to R.string.sfx_tick, "bubble" to R.string.sfx_bubble,
    "shutter" to R.string.sfx_shutter, "typewriter" to R.string.sfx_typewriter, "ding" to R.string.sfx_ding,
    "notification" to R.string.sfx_notification, "correct" to R.string.sfx_correct, "wrong" to R.string.sfx_wrong, "cash" to R.string.sfx_cash,
    "sparkle" to R.string.sfx_sparkle, "drum_roll" to R.string.sfx_drum_roll, "scratch" to R.string.sfx_scratch,
    "heartbeat" to R.string.sfx_heartbeat, "wind" to R.string.sfx_wind, "rain" to R.string.sfx_rain
)

private val SongMoods = mapOf(
    "lofi" to R.string.mood_lofi, "upbeat" to R.string.mood_upbeat, "ambient" to R.string.mood_ambient,
    "acoustic" to R.string.mood_acoustic, "cinematic" to R.string.mood_cinematic, "bazaar" to R.string.mood_bazaar
)

@StringRes
fun bundledName(id: String): Int? = SoundNames[id]

@StringRes
fun bundledMood(id: String): Int? = SongMoods[id]

@get:StringRes
val MixGroup.label: Int
    get() = when (this) {
        MixGroup.VIDEO -> R.string.mix_video
        MixGroup.MUSIC -> R.string.mix_music
        MixGroup.VOICE -> R.string.mix_voice
        MixGroup.EFFECTS -> R.string.mix_effects
    }

val MixGroup.icon: ImageVector
    get() = when (this) {
        MixGroup.VIDEO -> StudioIcons.Clip
        MixGroup.MUSIC -> Icons.Rounded.MusicNote
        MixGroup.VOICE -> Icons.Rounded.Mic
        MixGroup.EFFECTS -> Icons.Rounded.AutoAwesome
    }

/** The same colours as the cards that add these sounds. */
val MixGroup.color: Color
    get() = when (this) {
        MixGroup.VIDEO -> VideoBlue
        MixGroup.MUSIC -> SoundAmber
        MixGroup.VOICE -> TextPlum
        MixGroup.EFFECTS -> Color(0xFFB98CFF)
    }

val MixGroup.fill: Brush
    get() = when (this) {
        MixGroup.VIDEO -> Fill.Sky
        MixGroup.MUSIC -> Fill.Amber
        MixGroup.VOICE -> Fill.Rose
        MixGroup.EFFECTS -> Fill.Violet
    }
