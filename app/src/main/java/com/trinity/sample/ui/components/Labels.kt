package com.trinity.sample.ui.components

import androidx.annotation.StringRes
import com.trinity.sample.R
import com.trinity.sample.data.model.AspectRatioPreset
import com.trinity.sample.data.model.CanvasScaleMode
import com.trinity.sample.data.model.SpeedCurvePreset
import com.trinity.sample.data.model.TextStylePreset

/** What an option is called on screen. The models themselves hold no words for the user. */
@get:StringRes
val AspectRatioPreset.useLabel: Int
    get() = when (this) {
        AspectRatioPreset.PORTRAIT_9_16 -> R.string.shape_portrait
        AspectRatioPreset.FEED_4_5 -> R.string.shape_feed
        AspectRatioPreset.SQUARE_1_1 -> R.string.shape_square
        AspectRatioPreset.LANDSCAPE_16_9 -> R.string.shape_wide
        AspectRatioPreset.ORIGINAL -> R.string.shape_original
    }

@get:StringRes
val CanvasScaleMode.labelRes: Int
    get() = when (this) {
        CanvasScaleMode.FILL -> R.string.fit_fill
        CanvasScaleMode.FIT -> R.string.fit_whole
        CanvasScaleMode.BLUR_BG -> R.string.fit_blur
    }

@get:StringRes
val SpeedCurvePreset.labelRes: Int
    get() = when (this) {
        SpeedCurvePreset.NONE -> R.string.speed_even
        SpeedCurvePreset.MONTAGE -> R.string.curve_montage
        SpeedCurvePreset.HERO -> R.string.curve_hero
        SpeedCurvePreset.BULLET -> R.string.curve_bullet
        SpeedCurvePreset.JUMP_CUT -> R.string.curve_jump
        SpeedCurvePreset.FLASH_IN -> R.string.curve_fast_start
        SpeedCurvePreset.FLASH_OUT -> R.string.curve_fast_end
        SpeedCurvePreset.CUSTOM -> R.string.curve_custom
    }

@get:StringRes
val TextStylePreset.labelRes: Int
    get() = when (this) {
        TextStylePreset.PILL -> R.string.style_pill
        TextStylePreset.OUTLINE -> R.string.style_outline
        TextStylePreset.NEON -> R.string.style_glow
        TextStylePreset.SUBTITLE -> R.string.style_subtitle
    }
