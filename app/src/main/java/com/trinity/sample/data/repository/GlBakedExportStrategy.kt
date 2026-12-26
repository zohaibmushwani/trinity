package com.trinity.sample.data.repository

import android.content.ContentValues
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.SurfaceTexture
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.provider.MediaStore
import android.view.Surface
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.ExportProfile
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.data.model.GlEffectType
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.domain.engine.DefaultMediaImportValidator
import com.trinity.sample.domain.engine.ExportStrategy
import com.trinity.sample.domain.engine.InterpolationEngine
import com.trinity.sample.domain.engine.MediaImportValidator
import com.trinity.sample.domain.engine.MediaValidationResult
import com.trinity.sample.domain.gl.RenderFrameParams
import com.trinity.sample.domain.gl.TrinityGlRenderer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt

/**
 * Baked OpenGL ES 2.0 export strategy using offscreen EGL14 + MediaCodec H.264 + MediaMuxer.
 * Reuses the exact [TrinityGlRenderer] shaders from live preview so exported MP4s preserve
 * Canvas aspect ratios (FILL/FIT/BLUR_BG), 512x512 RGB LUTs, color grading, keyframes,
 * freeze-frame stills, and animated GLSL FX segments.
 */
class GlBakedExportStrategy(
    private val context: Context,
    private val validator: MediaImportValidator = DefaultMediaImportValidator()
) : ExportStrategy {

    override val id: String = "gl_baked_mp4"
    override val displayName: String = "Baked Shader MP4 (H.264)"
    override val supportsVariableResolution: Boolean = true

    override suspend fun export(
        clips: List<MediaClip>,
        profile: ExportProfile,
        onProgress: (Float, String) -> Unit
    ): Result<ExportResult> {
        return exportWithSnapshot(
            snapshot = EditorSnapshot(clips = clips),
            activeFilter = null,
            profile = profile,
            onProgress = onProgress
        )
    }

    suspend fun exportWithSnapshot(
        snapshot: EditorSnapshot,
        activeFilter: FilterPreset?,
        profile: ExportProfile,
        onProgress: (Float, String) -> Unit
    ): Result<ExportResult> = withContext(Dispatchers.IO) {
        val clips = snapshot.clips
        val validation = validator.validateTimeline(clips)
        if (validation is MediaValidationResult.Invalid) {
            return@withContext Result.failure(IllegalArgumentException(validation.reason))
        }

        val exportDir = File(context.filesDir, "exports").apply { mkdirs() }
        val outputFile = File(exportDir, "trinity_baked_${System.currentTimeMillis()}.mp4")
        val warnings = mutableListOf<String>()

        val (outW, outH) = resolveOutputDimensions(snapshot, profile)
        val fps = profile.frameRate.coerceIn(15, 60)
        val bitRate = (profile.videoBitRateKbps.coerceIn(800, 18_000)) * 1000
        val totalEffDurationMs = clips.sumOf { it.effectiveDurationMs }.coerceAtLeast(100L)

        var encoder: MediaCodec? = null
        var encoderInputSurface: Surface? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var muxerVideoTrack = -1
        var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
        var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
        var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
        var renderer: TrinityGlRenderer? = null
        var decoderSurface: Surface? = null
        var callbackThread: HandlerThread? = null

        try {
            onProgress(0.05f, "Configuring H.264 shader pipeline (${outW}×${outH})…")

            val encFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, outW, outH).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            encoder.configure(encFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoderInputSurface = encoder.createInputSurface()
            encoder.start()

            // Set up offscreen EGL14 context bound to encoder's input Surface
            eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (eglDisplay == EGL14.EGL_NO_DISPLAY) {
                throw IllegalStateException("Unable to acquire EGL14 display.")
            }
            val version = IntArray(2)
            if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) {
                throw IllegalStateException("Unable to initialize EGL14.")
            }
            val attribList = intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGLExt.EGL_RECORDABLE_ANDROID, 1,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            EGL14.eglChooseConfig(eglDisplay, attribList, 0, configs, 0, 1, numConfigs, 0)
            val eglConfig = configs[0] ?: throw IllegalStateException("No compatible EGL14 config found.")

            val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            eglContext = EGL14.eglCreateContext(eglDisplay, eglConfig, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
            val surfaceAttribs = intArrayOf(EGL14.EGL_NONE)
            eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, eglConfig, encoderInputSurface, surfaceAttribs, 0)
            if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
                throw IllegalStateException("Failed to make EGL14 surface current.")
            }

            // Prepare background thread for SurfaceTexture frame-available callbacks
            callbackThread = HandlerThread("TrinityExportFrameCb").apply { start() }
            val callbackHandler = Handler(callbackThread.looper)
            val frameSync = Object()
            var frameAvailable = false

            val glRenderer = TrinityGlRenderer(context)
            glRenderer.setViewportSize(outW, outH)
            glRenderer.initGl()
            renderer = glRenderer

            val st = glRenderer.getSurfaceTexture()
                ?: throw IllegalStateException("Failed to allocate OpenGL SurfaceTexture.")
            st.setOnFrameAvailableListener({
                synchronized(frameSync) {
                    frameAvailable = true
                    frameSync.notifyAll()
                }
            }, callbackHandler)
            decoderSurface = Surface(st)

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val bufferInfo = MediaCodec.BufferInfo()
            var globalPtsUs = 0L
            val frameStepUs = (1_000_000L / fps)

            fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) {
                    encoder?.signalEndOfInputStream()
                }
                while (true) {
                    val outIdx = encoder?.dequeueOutputBuffer(bufferInfo, if (endOfStream) 10_000L else 0L) ?: break
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxerStarted) {
                                val fmt = encoder!!.outputFormat
                                muxerVideoTrack = muxer!!.addTrack(fmt)
                                muxer!!.start()
                                muxerStarted = true
                            }
                        }
                        outIdx >= 0 -> {
                            val encBuf = encoder!!.getOutputBuffer(outIdx)
                            if (encBuf != null && bufferInfo.size > 0 && muxerStarted) {
                                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                    encBuf.position(bufferInfo.offset)
                                    encBuf.limit(bufferInfo.offset + bufferInfo.size)
                                    muxer!!.writeSampleData(muxerVideoTrack, encBuf, bufferInfo)
                                }
                            }
                            encoder!!.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                break
                            }
                        }
                    }
                }
            }

            // Render every clip frame-by-frame through TrinityGlRenderer
            var timelineOffsetMs = 0L
            for ((clipIndex, clip) in clips.withIndex()) {
                coroutineContext.ensureActive()
                onProgress(
                    0.08f + 0.78f * (clipIndex.toFloat() / clips.size),
                    "Baking shaders: clip ${clipIndex + 1} of ${clips.size}…"
                )

                if (clip.isFreezeFrame && !clip.freezeImagePath.isNullOrBlank()) {
                    val bmp = BitmapFactory.decodeFile(clip.freezeImagePath)
                    if (bmp == null) {
                        warnings.add("Freeze frame skipped (image missing).")
                        continue
                    }
                    glRenderer.setStillFrameBitmap(bmp)
                    val totalFrames = ((clip.effectiveDurationMs * fps) / 1000L).toInt().coerceAtLeast(1)
                    for (f in 0 until totalFrames) {
                        if (f % 6 == 0) coroutineContext.ensureActive()
                        val localMs = (f * 1000L) / fps
                        val globalMs = timelineOffsetMs + localMs
                        val activeFx = snapshot.appliedEffects.lastOrNull { globalMs in it.startMs..it.endMs }
                        val kf = InterpolationEngine.evaluateKeyframes(clip.keyframes, localMs)

                        glRenderer.updateParams(
                            buildParams(snapshot, activeFilter, clip, activeFx?.preset?.effectType, globalMs, kf, flipVertical = false)
                        )
                        glRenderer.drawFrame(updateSurfaceTex = false)
                        EGLExt.eglPresentationTimeANDROID(eglDisplay, eglSurface, globalPtsUs * 1000L)
                        EGL14.eglSwapBuffers(eglDisplay, eglSurface)
                        drainEncoder(endOfStream = false)
                        globalPtsUs += frameStepUs
                        val prog = (globalPtsUs / 1000f) / totalEffDurationMs
                        onProgress((0.08f + prog * 0.78f).coerceIn(0.08f, 0.88f), "Baking freeze frame…")
                    }
                    glRenderer.setStillFrameBitmap(null)
                    bmp.recycle()
                    timelineOffsetMs += clip.effectiveDurationMs
                    continue
                }

                // Regular video clip decode -> GLSL -> encode
                val extractor = MediaExtractor()
                var decoder: MediaCodec? = null
                try {
                    extractor.setDataSource(clip.path)
                    var videoTrack = -1
                    var videoFormat: MediaFormat? = null
                    for (i in 0 until extractor.trackCount) {
                        val fmt = extractor.getTrackFormat(i)
                        val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                        if (mime.startsWith("video/")) {
                            videoTrack = i
                            videoFormat = fmt
                            break
                        }
                    }
                    if (videoTrack < 0 || videoFormat == null) {
                        warnings.add("${clip.displayName} skipped (no video track).")
                        continue
                    }

                    extractor.selectTrack(videoTrack)
                    val trimStartUs = clip.safeTrimStartMs * 1000L
                    val trimEndUs = clip.safeTrimEndMs * 1000L
                    extractor.seekTo(trimStartUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)

                    val mime = videoFormat.getString(MediaFormat.KEY_MIME)!!
                    decoder = MediaCodec.createDecoderByType(mime)
                    decoder.configure(videoFormat, decoderSurface, null, 0)
                    decoder.start()

                    val decInfo = MediaCodec.BufferInfo()
                    var inputDone = false
                    var outputDone = false
                    var clipStartOutPtsUs = -1L
                    var lastEmittedOutPtsUs = -1L
                    var loopCount = 0

                    while (!outputDone && loopCount++ < 30_000) {
                        if (loopCount % 12 == 0) coroutineContext.ensureActive()

                        if (!inputDone) {
                            val inIdx = decoder.dequeueInputBuffer(5_000L)
                            if (inIdx >= 0) {
                                val inBuf = decoder.getInputBuffer(inIdx) ?: continue
                                val size = extractor.readSampleData(inBuf, 0)
                                val sampleTime = extractor.sampleTime
                                if (size < 0 || sampleTime > trimEndUs + 200_000L) {
                                    decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    inputDone = true
                                } else {
                                    decoder.queueInputBuffer(inIdx, 0, size, sampleTime, 0)
                                    extractor.advance()
                                }
                            }
                        }

                        val outIdx = decoder.dequeueOutputBuffer(decInfo, 10_000L)
                        if (outIdx >= 0) {
                            val ptsUs = decInfo.presentationTimeUs
                            val isEos = (decInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                            val shouldRender = decInfo.size > 0 && ptsUs >= trimStartUs && ptsUs <= trimEndUs

                            if (shouldRender) {
                                synchronized(frameSync) { frameAvailable = false }
                                decoder.releaseOutputBuffer(outIdx, true)

                                synchronized(frameSync) {
                                    val deadline = System.currentTimeMillis() + 600L
                                    while (!frameAvailable && System.currentTimeMillis() < deadline) {
                                        frameSync.wait(25L)
                                    }
                                }

                                if (clipStartOutPtsUs < 0L) clipStartOutPtsUs = ptsUs
                                val relSrcUs = (ptsUs - clipStartOutPtsUs).coerceAtLeast(0L)
                                val speedFactor = clip.speed.coerceIn(0.25f, 4.0f)
                                val mappedOutPtsUs = globalPtsUs + (relSrcUs / speedFactor).toLong()

                                // Guarantee strictly monotonic PTS for MediaMuxer
                                val safeOutPtsUs = if (mappedOutPtsUs <= lastEmittedOutPtsUs) {
                                    lastEmittedOutPtsUs + frameStepUs
                                } else {
                                    mappedOutPtsUs
                                }
                                lastEmittedOutPtsUs = safeOutPtsUs

                                val localMs = (relSrcUs / 1000L)
                                val globalMs = timelineOffsetMs + ((relSrcUs / 1000f) / speedFactor).toLong()
                                val activeFx = snapshot.appliedEffects.lastOrNull { globalMs in it.startMs..it.endMs }
                                val kf = InterpolationEngine.evaluateKeyframes(clip.keyframes, localMs)

                                glRenderer.updateParams(
                                    buildParams(snapshot, activeFilter, clip, activeFx?.preset?.effectType, globalMs, kf, flipVertical = false)
                                )
                                glRenderer.drawFrame(updateSurfaceTex = true)
                                EGLExt.eglPresentationTimeANDROID(eglDisplay, eglSurface, safeOutPtsUs * 1000L)
                                EGL14.eglSwapBuffers(eglDisplay, eglSurface)
                                drainEncoder(endOfStream = false)

                                val prog = (safeOutPtsUs / 1000f) / totalEffDurationMs
                                onProgress((0.08f + prog * 0.78f).coerceIn(0.08f, 0.88f), "Baking clip ${clipIndex + 1} of ${clips.size}…")
                            } else {
                                decoder.releaseOutputBuffer(outIdx, false)
                            }

                            if (isEos || ptsUs > trimEndUs + 200_000L) {
                                outputDone = true
                            }
                        }
                    }

                    globalPtsUs = if (lastEmittedOutPtsUs >= 0L) lastEmittedOutPtsUs + frameStepUs else globalPtsUs
                    timelineOffsetMs += clip.effectiveDurationMs
                } finally {
                    runCatching { decoder?.stop() }
                    runCatching { decoder?.release() }
                    runCatching { extractor.release() }
                }
            }

            if (globalPtsUs == 0L) {
                throw IllegalStateException("No video frames could be rendered into the output MP4.")
            }

            onProgress(0.90f, "Finalizing H.264 stream…")
            drainEncoder(endOfStream = true)

            if (muxerStarted) {
                runCatching { muxer.stop() }
            }
            muxer.release()
            muxer = null

            // Optional secondary audio note when original audio or BGM is present
            if (snapshot.selectedMusic != null) {
                warnings.add("Visual shaders & canvas baked cleanly. Mixdown BGM audio preview remains inside editor.")
            } else if (clips.any { !it.isMuted && !it.isFreezeFrame } && snapshot.originalVolume > 0.01f) {
                val audioAdded = muxOriginalAudioIfPossible(outputFile, clips, warnings)
                if (!audioAdded) {
                    warnings.add("Video shaders baked cleanly; original audio track was omitted for codec compatibility.")
                }
            }

            if (!outputFile.exists() || outputFile.length() == 0L) {
                throw IllegalStateException("Baked export output file was empty.")
            }

            var savedToGallery = false
            if (profile.saveCopyToGallery) {
                onProgress(0.96f, "Saving copy to Gallery…")
                savedToGallery = saveToMediaStore(outputFile)
                if (!savedToGallery) {
                    warnings.add("Saved inside app storage; Gallery copy could not be created.")
                }
            }

            onProgress(1.0f, "Baked export complete")
            Result.success(
                ExportResult(
                    outputPath = outputFile.absolutePath,
                    fileSizeBytes = outputFile.length(),
                    durationMs = (globalPtsUs / 1000L).coerceAtLeast(100L),
                    savedToGallery = savedToGallery,
                    warnings = warnings
                )
            )
        } catch (cancel: CancellationException) {
            if (outputFile.exists()) outputFile.delete()
            throw cancel
        } catch (e: Exception) {
            if (outputFile.exists()) outputFile.delete()
            Result.failure(e)
        } finally {
            runCatching { decoderSurface?.release() }
            runCatching { renderer?.release() }
            runCatching { callbackThread?.quitSafely() }
            if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface)
                if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
                EGL14.eglTerminate(eglDisplay)
            }
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            runCatching { encoderInputSurface?.release() }
            if (muxer != null) {
                if (muxerStarted) runCatching { muxer.stop() }
                runCatching { muxer.release() }
            }
        }
    }

    private fun buildParams(
        snapshot: EditorSnapshot,
        filter: FilterPreset?,
        clip: MediaClip,
        effectType: GlEffectType?,
        globalMs: Long,
        keyframe: com.trinity.sample.domain.engine.EvaluatedKeyframe,
        flipVertical: Boolean
    ): RenderFrameParams {
        return RenderFrameParams(
            canvasConfig = snapshot.effectiveCanvasConfig,
            videoWidth = clip.displayWidth,
            videoHeight = clip.displayHeight,
            lutAssetPath = filter?.lutAssetPath,
            filterIntensity = if (filter == null || filter.id == "original") 0f else snapshot.filterIntensity,
            adjustments = snapshot.adjustments,
            fallbackContrast = filter?.contrast ?: 1f,
            fallbackSaturation = filter?.saturation ?: 1f,
            fallbackBrightness = filter?.brightness ?: 0f,
            fallbackTintR = filter?.tintRed ?: 1f,
            fallbackTintG = filter?.tintGreen ?: 1f,
            fallbackTintB = filter?.tintBlue ?: 1f,
            effectType = effectType ?: GlEffectType.NONE,
            effectElapsedSec = globalMs / 1000f,
            keyframe = keyframe,
            flipVertical = flipVertical
        )
    }

    private fun resolveOutputDimensions(snapshot: EditorSnapshot, profile: ExportProfile): Pair<Int, Int> {
        val shortEdge = profile.resolution.width.coerceAtLeast(480)
        val ratio = snapshot.canvasConfig.aspectRatio.ratio ?: run {
            val first = snapshot.clips.firstOrNull()
            if (first != null && first.displayHeight > 0) {
                first.displayWidth.toFloat() / first.displayHeight.toFloat()
            } else {
                9f / 16f
            }
        }
        val rawW: Int
        val rawH: Int
        if (ratio <= 1f) {
            rawW = shortEdge
            rawH = (shortEdge / ratio).roundToInt()
        } else {
            rawH = shortEdge
            rawW = (shortEdge * ratio).roundToInt()
        }
        // Round to even multiples of 16 for universal hardware H.264 encoder compatibility
        val evenW = ((rawW + 8) / 16 * 16).coerceIn(320, 1920)
        val evenH = ((rawH + 8) / 16 * 16).coerceIn(320, 1920)
        return evenW to evenH
    }

    private fun muxOriginalAudioIfPossible(
        videoOnlyFile: File,
        clips: List<MediaClip>,
        warnings: MutableList<String>
    ): Boolean {
        val primaryAudioClip = clips.firstOrNull { !it.isMuted && !it.isFreezeFrame } ?: return true
        val tmpMuxFile = File(videoOnlyFile.parentFile, "${videoOnlyFile.nameWithoutExtension}_mux.mp4")
        val vExt = MediaExtractor()
        val aExt = MediaExtractor()
        var muxer: MediaMuxer? = null
        return try {
            vExt.setDataSource(videoOnlyFile.absolutePath)
            var vTrack = -1
            var vFmt: MediaFormat? = null
            for (i in 0 until vExt.trackCount) {
                val f = vExt.getTrackFormat(i)
                if (f.getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true) {
                    vTrack = i; vFmt = f; break
                }
            }
            aExt.setDataSource(primaryAudioClip.path)
            var aTrack = -1
            var aFmt: MediaFormat? = null
            for (i in 0 until aExt.trackCount) {
                val f = aExt.getTrackFormat(i)
                if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                    aTrack = i; aFmt = f; break
                }
            }
            if (vTrack < 0 || vFmt == null || aTrack < 0 || aFmt == null) {
                return true
            }

            muxer = MediaMuxer(tmpMuxFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val mv = muxer.addTrack(vFmt)
            val ma = muxer.addTrack(aFmt)
            muxer.start()

            val buf = ByteBuffer.allocate(512 * 1024)
            val info = MediaCodec.BufferInfo()
            vExt.selectTrack(vTrack)
            while (true) {
                buf.clear()
                val sz = vExt.readSampleData(buf, 0)
                if (sz < 0) break
                info.offset = 0; info.size = sz
                info.presentationTimeUs = vExt.sampleTime
                info.flags = if ((vExt.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                muxer.writeSampleData(mv, buf, info)
                vExt.advance()
            }

            aExt.selectTrack(aTrack)
            val trimStartUs = primaryAudioClip.safeTrimStartMs * 1000L
            val trimEndUs = primaryAudioClip.safeTrimEndMs * 1000L
            aExt.seekTo(trimStartUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            var firstPts = -1L
            while (true) {
                buf.clear()
                val sz = aExt.readSampleData(buf, 0)
                if (sz < 0) break
                val t = aExt.sampleTime
                if (t > trimEndUs) break
                if (t >= trimStartUs) {
                    if (firstPts < 0L) firstPts = t
                    info.offset = 0; info.size = sz
                    info.presentationTimeUs = (t - firstPts).coerceAtLeast(0L)
                    info.flags = 0
                    muxer.writeSampleData(ma, buf, info)
                }
                aExt.advance()
            }

            muxer.stop()
            muxer.release()
            muxer = null

            if (tmpMuxFile.exists() && tmpMuxFile.length() > 0L) {
                videoOnlyFile.delete()
                tmpMuxFile.renameTo(videoOnlyFile)
                true
            } else {
                tmpMuxFile.delete()
                false
            }
        } catch (e: Exception) {
            warnings.add("Audio mux skipped: ${e.localizedMessage ?: "unsupported format"}")
            runCatching { tmpMuxFile.delete() }
            false
        } finally {
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { vExt.release() }
            runCatching { aExt.release() }
        }
    }

    private fun saveToMediaStore(file: File): Boolean {
        return runCatching {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Trinity")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            resolver.openOutputStream(uri)?.use { output ->
                file.inputStream().use { input -> input.copyTo(output) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
            }
            true
        }.getOrDefault(false)
    }
}
