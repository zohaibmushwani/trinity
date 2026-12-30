package com.trinity.sample.ui.components

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import com.trinity.sample.R
import com.trinity.sample.data.model.Platform
import com.trinity.sample.ui.theme.Fill

@get:StringRes
val Platform.labelRes: Int
    get() = when (this) {
        Platform.TIKTOK -> R.string.place_tiktok
        Platform.REELS -> R.string.place_reels
        Platform.SHORTS -> R.string.place_shorts
        Platform.YOUTUBE -> R.string.place_youtube
        Platform.WHATSAPP -> R.string.place_whatsapp
        Platform.GALLERY -> R.string.place_gallery
    }

/** Plain icons, because the logos belong to the companies. */
@Suppress("DEPRECATION")
val Platform.icon: ImageVector
    get() = when (this) {
        Platform.TIKTOK -> Icons.Rounded.MusicNote
        Platform.REELS -> Icons.Rounded.Slideshow
        Platform.SHORTS -> Icons.Rounded.Bolt
        Platform.YOUTUBE -> Icons.Rounded.PlayArrow
        Platform.WHATSAPP -> Icons.Rounded.Chat
        Platform.GALLERY -> Icons.Rounded.PhotoLibrary
    }

val Platform.fill: Brush
    get() = when (this) {
        Platform.TIKTOK -> Fill.Slate
        Platform.REELS -> Fill.Rose
        Platform.SHORTS -> Fill.Amber
        Platform.YOUTUBE -> Fill.Coral
        Platform.WHATSAPP -> Fill.Sea
        Platform.GALLERY -> Fill.Sky
    }

/** "Up to 3 min" */
fun Platform.limitText(resources: Resources): String {
    val seconds = (longestMs ?: return resources.getString(R.string.place_any_length)) / 1000
    return when {
        seconds < 120 -> resources.getString(R.string.place_up_to_seconds, seconds)
        seconds < 7200 -> resources.getString(R.string.place_up_to_minutes, seconds / 60)
        else -> resources.getString(R.string.place_up_to_hours, seconds / 3600)
    }
}

/** [seconds] as SaveState.Working gives it. */
fun timeLeftText(resources: Resources, seconds: Int?): String = when {
    seconds == null -> resources.getString(R.string.time_left_unknown)
    seconds <= 0 -> resources.getString(R.string.time_left_soon)
    seconds < 60 -> resources.getString(R.string.time_left_seconds, seconds)
    else -> resources.getString(R.string.time_left_minutes, seconds / 60)
}
