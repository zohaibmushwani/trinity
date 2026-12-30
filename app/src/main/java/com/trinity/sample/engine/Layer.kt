package com.trinity.sample.engine

/**
 * One picture for the C++ compositor to draw. See `Layer` in compositor.h for the meaning of
 * each field; [pack] must keep the same order as `ReadLayer` in trinity_engine_jni.cc.
 */
data class Layer(
    val isMain: Boolean,
    /** Displayed size of the picture. 0 when only known after it is loaded. */
    val width: Float = 0f,
    val height: Float = 0f,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val opacity: Float = 1f,
    val cornerRadius: Float = 0f,
    val look: Look = Look(),
    /** TransitionPreset.ordinal when this main layer takes over from the main layer before it. */
    val transition: Int = 0,
    val progress: Float = 0f,
    /** The part of the picture that is seen. [width] and [height] are the size of that part. */
    val uv: UvMap = UvMap()
) {
    /** Colour, background and effect of the main video. Overlays ignore it. */
    data class Look(
        val scaleMode: Int = 0,
        val blur: Float = 0.65f,
        val backgroundTop: Int = 0,
        val backgroundBottom: Int = 0,
        val lutAsset: String? = null,
        val filterIntensity: Float = 0f,
        val brightness: Float = 0f,
        val contrast: Float = 1f,
        val saturation: Float = 1f,
        val warmth: Float = 0f,
        val vignette: Float = 0f,
        val sharpen: Float = 0f,
        val highlights: Float = 0f,
        val shadows: Float = 0f,
        val greenPink: Float = 0f,
        val fade: Float = 0f,
        val tint: List<Float> = listOf(1f, 1f, 1f),
        val filterContrast: Float = 1f,
        val filterSaturation: Float = 1f,
        val filterBrightness: Float = 0f,
        val effect: Int = 0,
        val effectSeconds: Float = 0f,
        val effectStrength: Float = 1f,
        /** A picture file behind the video, in place of the colours. */
        val backgroundImage: String? = null
    )

    /** A loaded picture for [Look.backgroundImage]. */
    class Background(val texture: Int, val width: Int, val height: Int)

    /** [transfer] is that of a [VideoSource]. */
    fun pack(
        out: FloatArray, index: Int, texture: Int, matrix: FloatArray?, lut: Int, pictureW: Float, pictureH: Float, background: Background? = null,
        transfer: Int = 0
    ) {
        var at = index * STRIDE
        fun put(value: Float) {
            out[at++] = value
        }
        fun putColor(argb: Int) {
            for (shift in intArrayOf(16, 8, 0)) put((argb shr shift and 0xFF) / 255f)
        }
        put(if (isMain) 0f else 1f)
        put(texture.toFloat())
        put(if (matrix != null) 1f else 0f)
        for (i in 0 until 16) put(matrix?.get(i) ?: 0f)
        listOf(pictureW, pictureH, x, y, scale, rotation, opacity, cornerRadius, look.scaleMode.toFloat(), look.blur).forEach(::put)
        putColor(look.backgroundTop)
        putColor(look.backgroundBottom)
        put(lut.toFloat())
        listOf(
            look.filterIntensity, look.brightness, look.contrast, look.saturation, look.warmth, look.vignette, look.sharpen,
            look.highlights, look.shadows, look.greenPink, look.fade
        ).forEach(::put)
        look.tint.forEach(::put)
        listOf(
            look.filterContrast, look.filterSaturation, look.filterBrightness, look.effect.toFloat(), look.effectSeconds,
            look.effectStrength
        ).forEach(::put)
        put(transition.toFloat())
        put(progress)
        listOf(uv.a, uv.b, uv.c, uv.d, uv.tx, uv.ty).forEach(::put)
        put(background?.texture?.toFloat() ?: 0f)
        put(background?.width?.toFloat() ?: 0f)
        put(background?.height?.toFloat() ?: 0f)
        put(transfer.toFloat())
        check(at == (index + 1) * STRIDE)
    }

    companion object {
        const val STRIDE = 68
    }
}
