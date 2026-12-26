package com.trinity.sample.ui.components

import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.opengl.GLSurfaceView
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.domain.gl.RenderFrameParams
import com.trinity.sample.domain.gl.TrinityGlRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Live OpenGL ES 2.0 video preview backed by [GLSurfaceView] + [SurfaceTexture] + [MediaPlayer].
 * Completely replaces VideoView so Canvas aspect ratios (FILL/FIT/BLUR_BG), 512x512 RGB LUTs,
 * color grading, keyframes, and GLSL FX shaders render accurately on every video orientation.
 */
@Composable
fun GlVideoPreview(
    clip: MediaClip?,
    params: RenderFrameParams,
    isPlaying: Boolean,
    effectivePlaybackSpeed: Float,
    volume: Float,
    seekRequestMs: Long?,
    onSeekConsumed: () -> Unit,
    onPositionUpdateMs: (Long) -> Unit,
    onClipEnded: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var surfaceReady by remember { mutableStateOf(false) }
    var glSurfaceRef by remember { mutableStateOf<Surface?>(null) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var preparedPath by remember { mutableStateOf<String?>(null) }

    val glViewRef = remember { mutableStateOf<GLSurfaceView?>(null) }

    val renderer = remember(context) {
        TrinityGlRenderer(context) { st ->
            st.setOnFrameAvailableListener {
                glViewRef.value?.requestRender()
            }
            glSurfaceRef?.release()
            glSurfaceRef = Surface(st)
            surfaceReady = true
        }
    }

    // Push latest shader/canvas/LUT/FX/keyframe parameters immediately
    LaunchedEffect(params) {
        renderer.updateParams(params)
        glViewRef.value?.requestRender()
    }

    // Handle freeze-frame still image texture mode
    LaunchedEffect(clip?.id, clip?.isFreezeFrame, clip?.freezeImagePath) {
        if (clip?.isFreezeFrame == true && !clip.freezeImagePath.isNullOrBlank()) {
            val bmp = withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(clip.freezeImagePath) }.getOrNull()
            }
            renderer.setStillFrameBitmap(bmp)
            glViewRef.value?.requestRender()
        } else {
            renderer.setStillFrameBitmap(null)
        }
    }

    // Prepare / swap MediaPlayer when active video clip changes
    LaunchedEffect(clip?.id, clip?.path, clip?.isFreezeFrame, surfaceReady) {
        if (clip == null || clip.isFreezeFrame || !surfaceReady) {
            runCatching { mediaPlayerRef?.pause() }
            return@LaunchedEffect
        }
        val targetSurface = glSurfaceRef ?: return@LaunchedEffect
        if (preparedPath == clip.path && mediaPlayerRef != null) {
            runCatching {
                mediaPlayerRef?.seekTo(clip.safeTrimStartMs.toInt())
                if (isPlaying) mediaPlayerRef?.start()
            }
            return@LaunchedEffect
        }

        // Release old player safely
        runCatching {
            mediaPlayerRef?.stop()
            mediaPlayerRef?.release()
        }
        mediaPlayerRef = null
        preparedPath = null

        val player = MediaPlayer()
        runCatching {
            player.setDataSource(clip.path)
            player.setSurface(targetSurface)
            player.setVolume(volume, volume)
            player.setOnPreparedListener { mp ->
                preparedPath = clip.path
                runCatching {
                    val pp = mp.playbackParams
                    pp.speed = effectivePlaybackSpeed.coerceIn(0.25f, 4.0f)
                    mp.playbackParams = pp
                }
                mp.seekTo(clip.safeTrimStartMs.toInt())
                if (isPlaying) mp.start() else {
                    mp.start()
                    mp.pause()
                }
                glViewRef.value?.requestRender()
            }
            player.setOnCompletionListener {
                onClipEnded()
            }
            player.setOnErrorListener { _, _, _ -> true }
            player.prepareAsync()
            mediaPlayerRef = player
        }.onFailure {
            runCatching { player.release() }
        }
    }

    // Play / pause toggle
    LaunchedEffect(isPlaying, clip?.isFreezeFrame, preparedPath) {
        if (clip == null || clip.isFreezeFrame) return@LaunchedEffect
        val mp = mediaPlayerRef ?: return@LaunchedEffect
        runCatching {
            if (isPlaying && !mp.isPlaying) {
                mp.start()
            } else if (!isPlaying && mp.isPlaying) {
                mp.pause()
            }
        }
    }

    // Dynamic speed (constant or evaluated speed curve!)
    LaunchedEffect(effectivePlaybackSpeed, preparedPath, isPlaying) {
        if (clip == null || clip.isFreezeFrame) return@LaunchedEffect
        val mp = mediaPlayerRef ?: return@LaunchedEffect
        runCatching {
            if (mp.isPlaying) {
                val pp = mp.playbackParams
                val clamped = effectivePlaybackSpeed.coerceIn(0.25f, 4.0f)
                if (kotlin.math.abs(pp.speed - clamped) > 0.04f) {
                    pp.speed = clamped
                    mp.playbackParams = pp
                }
            }
        }
    }

    // Volume sync
    LaunchedEffect(volume, clip?.isMuted, preparedPath) {
        val v = if (clip?.isMuted == true) 0f else volume.coerceIn(0f, 1f)
        runCatching { mediaPlayerRef?.setVolume(v, v) }
    }

    // Scrubbing seek request
    LaunchedEffect(seekRequestMs, preparedPath) {
        val target = seekRequestMs ?: return@LaunchedEffect
        val mp = mediaPlayerRef
        if (clip != null && !clip.isFreezeFrame && mp != null) {
            runCatching {
                val clamped = target.coerceIn(clip.safeTrimStartMs, clip.safeTrimEndMs)
                mp.seekTo(clamped.toInt())
                glViewRef.value?.requestRender()
            }
        }
        onSeekConsumed()
    }

    // Poll playhead & drive continuous animated shaders while playing or when FX active
    LaunchedEffect(isPlaying, clip?.id, params.effectType) {
        while (true) {
            if (isPlaying && clip != null && !clip.isFreezeFrame) {
                val mp = mediaPlayerRef
                if (mp != null) {
                    val pos = runCatching { mp.currentPosition.toLong() }.getOrDefault(clip.safeTrimStartMs)
                    if (pos >= clip.safeTrimEndMs) {
                        onClipEnded()
                    } else {
                        onPositionUpdateMs(pos)
                    }
                }
            }
            if (isPlaying || params.effectType.ordinal > 0) {
                glViewRef.value?.requestRender()
                delay(33L)
            } else {
                delay(140L)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { mediaPlayerRef?.stop() }
            runCatching { mediaPlayerRef?.release() }
            mediaPlayerRef = null
            runCatching { glSurfaceRef?.release() }
            glSurfaceRef = null
            glViewRef.value?.queueEvent { renderer.release() }
        }
    }

    AndroidView(
        factory = { ctx ->
            GLSurfaceView(ctx).apply {
                setEGLContextClientVersion(2)
                preserveEGLContextOnPause = true
                setRenderer(renderer)
                renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
                glViewRef.value = this
            }
        },
        update = { view ->
            glViewRef.value = view
            view.requestRender()
        },
        modifier = modifier
    )
}
