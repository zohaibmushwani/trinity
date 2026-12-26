package com.trinity.sample.domain.gl

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import com.trinity.sample.data.model.CanvasScaleMode
import com.trinity.sample.domain.engine.InterpolationEngine
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.atomic.AtomicReference
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Shared OpenGL ES 2.0 renderer used by both:
 * 1) Live [GLSurfaceView] preview in EditorScreen
 * 2) Offscreen EGL14 encoder surface in GlBakedExportStrategy
 *
 * Manages LUT texture caching (512x512 PNG), OES video SurfaceTexture, freeze-frame 2D texture,
 * 2-pass BLUR_BG / gradient FIT canvas framing, keyframes, color grading, and FX shaders.
 */
class TrinityGlRenderer(
    private val context: Context,
    private val onSurfaceTextureReady: ((SurfaceTexture) -> Unit)? = null
) : GLSurfaceView.Renderer {

    private val frameParamsRef = AtomicReference(RenderFrameParams())
    private val pendingStillBitmap = AtomicReference<Bitmap?>(null)

    private var viewportWidth = 720
    private var viewportHeight = 1280

    private var oesProgram = 0
    private var tex2dProgram = 0
    private var bgProgram = 0

    private var oesTextureId = 0
    private var stillTextureId = 0
    private var surfaceTexture: SurfaceTexture? = null
    private val texMatrix = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
    private val mvpMatrix = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
    private val identityMatrix = FloatArray(16).also { Matrix.setIdentityM(it, 0) }

    private var useStillTexture = false
    private var hasStillUploaded = false

    private val lutCache = LinkedHashMap<String, Int>(12, 0.75f, true)
    private var dummyLutTextureId = 0

    private val quadVertices: FloatBuffer = createFloatBuffer(
        floatArrayOf(
            -1f, -1f, 0f,
            1f, -1f, 0f,
            -1f, 1f, 0f,
            1f, 1f, 0f
        )
    )

    private val quadTexCoords: FloatBuffer = createFloatBuffer(
        floatArrayOf(
            0f, 0f,
            1f, 0f,
            0f, 1f,
            1f, 1f
        )
    )

    private val flippedTexCoords: FloatBuffer = createFloatBuffer(
        floatArrayOf(
            0f, 1f,
            1f, 1f,
            0f, 0f,
            1f, 0f
        )
    )

    fun updateParams(params: RenderFrameParams) {
        frameParamsRef.set(params)
    }

    fun setStillFrameBitmap(bitmap: Bitmap?) {
        useStillTexture = bitmap != null
        pendingStillBitmap.set(bitmap)
        if (bitmap == null) {
            hasStillUploaded = false
        }
    }

    fun getSurfaceTexture(): SurfaceTexture? = surfaceTexture

    fun setViewportSize(width: Int, height: Int) {
        viewportWidth = width.coerceAtLeast(1)
        viewportHeight = height.coerceAtLeast(1)
    }

    /** Explicit GL initialization for offscreen EGL14 export. */
    fun initGl() {
        oesProgram = buildProgram(TrinityShaders.VERTEX_SHADER, TrinityShaders.buildMainFragment(isOes = true))
        tex2dProgram = buildProgram(TrinityShaders.VERTEX_SHADER, TrinityShaders.buildMainFragment(isOes = false))
        bgProgram = buildProgram(TrinityShaders.VERTEX_SHADER, TrinityShaders.BG_GRADIENT_FRAGMENT)

        oesTextureId = createExternalOesTexture()
        stillTextureId = create2dTexture()
        dummyLutTextureId = createDummyLutTexture()

        surfaceTexture?.release()
        val st = SurfaceTexture(oesTextureId)
        surfaceTexture = st
        Matrix.setIdentityM(texMatrix, 0)
        onSurfaceTextureReady?.invoke(st)
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.03f, 0.035f, 0.05f, 1f)
        initGl()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportWidth = width.coerceAtLeast(1)
        viewportHeight = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewportWidth, viewportHeight)
    }

    override fun onDrawFrame(gl: GL10?) {
        val st = surfaceTexture
        if (!useStillTexture && st != null) {
            runCatching {
                st.updateTexImage()
                st.getTransformMatrix(texMatrix)
            }
        }
        drawFrame(updateSurfaceTex = false)
    }

    /** Draws one frame into the currently bound EGL surface using latest [RenderFrameParams]. */
    fun drawFrame(updateSurfaceTex: Boolean = false) {
        if (updateSurfaceTex && !useStillTexture) {
            surfaceTexture?.let { st ->
                runCatching {
                    st.updateTexImage()
                    st.getTransformMatrix(texMatrix)
                }
            }
        }

        val incomingBitmap = pendingStillBitmap.getAndSet(null)
        if (incomingBitmap != null && !incomingBitmap.isRecycled) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, stillTextureId)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, incomingBitmap, 0)
            hasStillUploaded = true
        }

        val params = frameParamsRef.get()
        GLES20.glViewport(0, 0, viewportWidth, viewportHeight)
        GLES20.glClearColor(0.031f, 0.035f, 0.047f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        val use2d = useStillTexture && hasStillUploaded
        val program = if (use2d) tex2dProgram else oesProgram
        val activeTexId = if (use2d) stillTextureId else oesTextureId
        val activeTexTarget = if (use2d) GLES20.GL_TEXTURE_2D else GLES11Ext.GL_TEXTURE_EXTERNAL_OES
        val activeTexMatrix = if (use2d) identityMatrix else texMatrix
        val texCoords = if (use2d || params.flipVertical) flippedTexCoords else quadTexCoords

        val lutTexId = resolveLutTexture(params.lutAssetPath)
        val hasLut = lutTexId != 0

        // Pass 1: Background layer (BLUR_BG zoomed blurred video or gradient/solid color)
        when (params.canvasConfig.scaleMode) {
            CanvasScaleMode.BLUR_BG -> {
                val fillTransform = InterpolationEngine.computeCanvasFitTransform(
                    videoWidth = params.videoWidth,
                    videoHeight = params.videoHeight,
                    canvasWidth = viewportWidth,
                    canvasHeight = viewportHeight,
                    mode = CanvasScaleMode.FILL
                )
                Matrix.setIdentityM(mvpMatrix, 0)
                Matrix.scaleM(mvpMatrix, 0, fillTransform.scaleX, fillTransform.scaleY, 1f)
                drawVideoPass(
                    program = program,
                    activeTexId = activeTexId,
                    activeTexTarget = activeTexTarget,
                    activeTexMatrix = activeTexMatrix,
                    texCoords = texCoords,
                    lutTexId = lutTexId,
                    hasLut = hasLut,
                    params = params,
                    isBlurPass = true
                )
            }
            CanvasScaleMode.FIT -> {
                drawBackgroundGradient(
                    topHex = params.canvasConfig.backgroundColorHex,
                    bottomHex = params.canvasConfig.gradientEndHex ?: params.canvasConfig.backgroundColorHex
                )
            }
            CanvasScaleMode.FILL -> Unit
        }

        // Pass 2: Foreground crisp video/freeze frame with canvas scaling + keyframe transform + LUT + FX
        val fitTransform = InterpolationEngine.computeCanvasFitTransform(
            videoWidth = params.videoWidth,
            videoHeight = params.videoHeight,
            canvasWidth = viewportWidth,
            canvasHeight = viewportHeight,
            mode = params.canvasConfig.scaleMode
        )

        val kf = params.keyframe
        Matrix.setIdentityM(mvpMatrix, 0)
        // Offset in normalized screen coordinates (-0.5..0.5 -> -1..1)
        Matrix.translateM(mvpMatrix, 0, kf.offsetX * 2f, -kf.offsetY * 2f, 0f)
        if (kotlin.math.abs(kf.rotationDeg) > 0.01f) {
            val aspect = viewportWidth.toFloat() / viewportHeight.coerceAtLeast(1).toFloat()
            Matrix.scaleM(mvpMatrix, 0, 1f / aspect, 1f, 1f)
            Matrix.rotateM(mvpMatrix, 0, -kf.rotationDeg, 0f, 0f, 1f)
            Matrix.scaleM(mvpMatrix, 0, aspect, 1f, 1f)
        }
        val kfScale = kf.scale.coerceIn(0.3f, 3.0f)
        Matrix.scaleM(mvpMatrix, 0, fitTransform.scaleX * kfScale, fitTransform.scaleY * kfScale, 1f)

        drawVideoPass(
            program = program,
            activeTexId = activeTexId,
            activeTexTarget = activeTexTarget,
            activeTexMatrix = activeTexMatrix,
            texCoords = texCoords,
            lutTexId = lutTexId,
            hasLut = hasLut,
            params = params,
            isBlurPass = false
        )
    }

    private fun drawBackgroundGradient(topHex: String, bottomHex: String) {
        if (bgProgram == 0) return
        val top = parseColorRgb(topHex)
        val bottom = parseColorRgb(bottomHex)
        GLES20.glUseProgram(bgProgram)
        val posLoc = GLES20.glGetAttribLocation(bgProgram, "aPosition")
        val texLoc = GLES20.glGetAttribLocation(bgProgram, "aTexCoord")
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(bgProgram, "uMvpMatrix"), 1, false, identityMatrix, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(bgProgram, "uTexMatrix"), 1, false, identityMatrix, 0)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(bgProgram, "uColorTop"), top[0], top[1], top[2])
        GLES20.glUniform3f(GLES20.glGetUniformLocation(bgProgram, "uColorBottom"), bottom[0], bottom[1], bottom[2])

        quadVertices.position(0)
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, 0, quadVertices)

        quadTexCoords.position(0)
        GLES20.glEnableVertexAttribArray(texLoc)
        GLES20.glVertexAttribPointer(texLoc, 2, GLES20.GL_FLOAT, false, 0, quadTexCoords)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(posLoc)
        GLES20.glDisableVertexAttribArray(texLoc)
    }

    private fun drawVideoPass(
        program: Int,
        activeTexId: Int,
        activeTexTarget: Int,
        activeTexMatrix: FloatArray,
        texCoords: FloatBuffer,
        lutTexId: Int,
        hasLut: Boolean,
        params: RenderFrameParams,
        isBlurPass: Boolean
    ) {
        if (program == 0) return
        GLES20.glUseProgram(program)

        val posLoc = GLES20.glGetAttribLocation(program, "aPosition")
        val texLoc = GLES20.glGetAttribLocation(program, "aTexCoord")

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(activeTexTarget, activeTexId)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uTexture"), 0)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, if (hasLut) lutTexId else dummyLutTextureId)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uLutTexture"), 1)

        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program, "uMvpMatrix"), 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program, "uTexMatrix"), 1, false, activeTexMatrix, 0)

        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uHasLut"), if (hasLut) 1f else 0f)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uFilterIntensity"), params.filterIntensity)

        val adj = params.adjustments
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uBrightness"), adj.brightness)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uContrast"), adj.contrast)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uSaturation"), adj.saturation)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uWarmth"), adj.warmth)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uVignette"), adj.vignette)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uSharpen"), adj.sharpen)

        GLES20.glUniform3f(
            GLES20.glGetUniformLocation(program, "uFallbackTint"),
            params.fallbackTintR,
            params.fallbackTintG,
            params.fallbackTintB
        )
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uFallbackContrast"), params.fallbackContrast)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uFallbackSaturation"), params.fallbackSaturation)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uFallbackBrightness"), params.fallbackBrightness)

        GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uEffectType"), params.effectType.ordinal)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uTime"), params.effectElapsedSec)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uOpacity"), params.keyframe.opacity.coerceIn(0f, 1f))
        GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uIsBlurPass"), if (isBlurPass) 1f else 0f)
        GLES20.glUniform1f(
            GLES20.glGetUniformLocation(program, "uBlurRadius"),
            (2.5f + params.canvasConfig.blurIntensity.coerceIn(0.1f, 1f) * 11f)
        )
        GLES20.glUniform2f(
            GLES20.glGetUniformLocation(program, "uTexelSize"),
            1f / params.videoWidth.coerceAtLeast(1),
            1f / params.videoHeight.coerceAtLeast(1)
        )

        quadVertices.position(0)
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, 0, quadVertices)

        texCoords.position(0)
        GLES20.glEnableVertexAttribArray(texLoc)
        GLES20.glVertexAttribPointer(texLoc, 2, GLES20.GL_FLOAT, false, 0, texCoords)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(posLoc)
        GLES20.glDisableVertexAttribArray(texLoc)
    }

    private fun resolveLutTexture(assetPath: String?): Int {
        if (assetPath.isNullOrBlank()) return 0
        lutCache[assetPath]?.let { return it }
        val bitmap = runCatching {
            context.assets.open(assetPath).use { BitmapFactory.decodeStream(it) }
        }.getOrNull() ?: return 0

        val texId = create2dTexture()
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        bitmap.recycle()

        // Cap LUT cache to avoid excessive GPU RAM on older devices
        if (lutCache.size >= 8) {
            val eldest = lutCache.entries.firstOrNull()
            if (eldest != null) {
                GLES20.glDeleteTextures(1, intArrayOf(eldest.value), 0)
                lutCache.remove(eldest.key)
            }
        }
        lutCache[assetPath] = texId
        return texId
    }

    fun release() {
        runCatching { surfaceTexture?.release() }
        surfaceTexture = null

        val textures = mutableListOf<Int>()
        if (oesTextureId != 0) textures += oesTextureId
        if (stillTextureId != 0) textures += stillTextureId
        if (dummyLutTextureId != 0) textures += dummyLutTextureId
        textures.addAll(lutCache.values)
        lutCache.clear()
        if (textures.isNotEmpty()) {
            GLES20.glDeleteTextures(textures.size, textures.toIntArray(), 0)
        }
        oesTextureId = 0
        stillTextureId = 0
        dummyLutTextureId = 0

        if (oesProgram != 0) GLES20.glDeleteProgram(oesProgram)
        if (tex2dProgram != 0) GLES20.glDeleteProgram(tex2dProgram)
        if (bgProgram != 0) GLES20.glDeleteProgram(bgProgram)
        oesProgram = 0
        tex2dProgram = 0
        bgProgram = 0
    }

    private fun buildProgram(vertexSrc: String, fragmentSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)
        if (vs == 0 || fs == 0) return 0
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        val status = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, status, 0)
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        if (status[0] == 0) {
            GLES20.glDeleteProgram(prog)
            return 0
        }
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            GLES20.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    private fun createExternalOesTexture(): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, ids[0])
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        return ids[0]
    }

    private fun create2dTexture(): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        return ids[0]
    }

    private fun createDummyLutTexture(): Int {
        val texId = create2dTexture()
        val px = ByteBuffer.allocateDirect(4).apply {
            put(255.toByte()); put(255.toByte()); put(255.toByte()); put(255.toByte())
            position(0)
        }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, 1, 1, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, px)
        return texId
    }

    private fun parseColorRgb(hex: String): FloatArray {
        return try {
            val c = Color.parseColor(hex)
            floatArrayOf(Color.red(c) / 255f, Color.green(c) / 255f, Color.blue(c) / 255f)
        } catch (_: Exception) {
            floatArrayOf(0.03f, 0.035f, 0.047f)
        }
    }

    private fun createFloatBuffer(values: FloatArray): FloatBuffer {
        return ByteBuffer.allocateDirect(values.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(values)
                position(0)
            }
    }
}
