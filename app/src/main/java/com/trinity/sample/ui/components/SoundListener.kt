package com.trinity.sample.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.trinity.sample.data.repository.SoundSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Plays one sound before it is added. Everything is called from the main thread. */
@Stable
class SoundListener(private val context: Context, private val scope: CoroutineScope, private val onFailed: () -> Unit) {
    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val focus = AudioManager.OnAudioFocusChangeListener { if (it < 0) pause() }
    private var player: MediaPlayer? = null
    private var ticks: Job? = null

    /** What is open, playing or paused. */
    var source by mutableStateOf<SoundSource?>(null)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var positionMs by mutableLongStateOf(0L)
        private set

    /** With a part, only this is played, again and again. Without one the sound is played once. */
    var part: LongRange? = null
        private set

    fun play(source: SoundSource, part: LongRange? = null) {
        close()
        this.source = source
        this.part = part
        positionMs = part?.first ?: 0L
        val next = MediaPlayer()
        player = next
        runCatching {
            next.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            source.openIn(context, next)
            next.setOnPreparedListener { if (it === player) begin(it) }
            next.setOnCompletionListener { if (it === player) again(it) }
            next.setOnErrorListener { failed, _, _ ->
                if (failed === player) fail()
                true
            }
            next.prepareAsync()
        }.onFailure { fail() }
    }

    fun toggle(source: SoundSource, part: LongRange? = null) = when {
        this.source != source || player == null -> play(source, part)
        isPlaying -> pause()
        else -> player?.let(::begin) ?: Unit
    }

    /** Changes the part while it plays. It goes on where it is, if that is still inside. */
    fun changePart(part: LongRange) {
        this.part = part
        if (positionMs !in part) seek(part.first)
    }

    private fun begin(player: MediaPlayer) {
        @Suppress("DEPRECATION")
        audio.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        if (positionMs > 0) player.seekTo(positionMs.toInt())
        player.start()
        isPlaying = true
        ticks?.cancel()
        ticks = scope.launch {
            while (isActive && isPlaying) {
                positionMs = runCatching { player.currentPosition.toLong() }.getOrDefault(positionMs)
                part?.let { if (positionMs >= it.last) seek(it.first) }
                delay(33)
            }
        }
    }

    private fun again(player: MediaPlayer) {
        val part = part
        if (part == null) {
            isPlaying = false
            positionMs = 0L
            leaveFocus()
        } else {
            positionMs = part.first
            begin(player)
        }
    }

    private fun seek(ms: Long) {
        positionMs = ms
        runCatching { player?.seekTo(ms.toInt()) }
    }

    fun pause() {
        if (!isPlaying) return
        isPlaying = false
        runCatching { player?.pause() }
        leaveFocus()
    }

    private fun fail() {
        close()
        onFailed()
    }

    fun close() {
        ticks?.cancel()
        val old = player
        player = null
        if (isPlaying) leaveFocus()
        isPlaying = false
        source = null
        old?.release()
    }

    @Suppress("DEPRECATION")
    private fun leaveFocus() {
        audio.abandonAudioFocus(focus)
    }
}

@Composable
fun rememberSoundListener(onFailed: () -> Unit): SoundListener {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val failed by rememberUpdatedState(onFailed)
    val listener = remember { SoundListener(context.applicationContext, scope) { failed() } }
    DisposableEffect(listener) { onDispose { listener.close() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { listener.pause() }
    return listener
}
