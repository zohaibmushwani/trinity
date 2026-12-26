package com.trinity.sample.domain.gl

import com.trinity.sample.data.model.CanvasConfig
import com.trinity.sample.data.model.ColorAdjustments
import com.trinity.sample.data.model.GlEffectType
import com.trinity.sample.domain.engine.EvaluatedKeyframe

/**
 * Immutable rendering state consumed identically by live GLSurfaceView preview
 * and offscreen EGL14 baked MediaCodec export.
 */
data class RenderFrameParams(
    val canvasConfig: CanvasConfig = CanvasConfig(),
    val videoWidth: Int = 720,
    val videoHeight: Int = 1280,
    val lutAssetPath: String? = null,
    val filterIntensity: Float = 1.0f,
    val adjustments: ColorAdjustments = ColorAdjustments(),
    val fallbackContrast: Float = 1.0f,
    val fallbackSaturation: Float = 1.0f,
    val fallbackBrightness: Float = 0.0f,
    val fallbackTintR: Float = 1.0f,
    val fallbackTintG: Float = 1.0f,
    val fallbackTintB: Float = 1.0f,
    val effectType: GlEffectType = GlEffectType.NONE,
    val effectElapsedSec: Float = 0.0f,
    val keyframe: EvaluatedKeyframe = EvaluatedKeyframe(),
    val flipVertical: Boolean = false
)
