package com.trinity.sample.ui.viewmodel

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.data.repository.VoiceoverRecorder
import com.trinity.sample.engine.ProjectPlayer
import kotlin.math.roundToLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class VoicePhase { READY, COUNTING, RECORDING, OVERTIME }

/** [count] is what the countdown shows. [levels] is the loudness so far, 20 values for each second. */
data class VoiceState(val phase: VoicePhase = VoicePhase.READY, val count: Int = 0, val levels: List<Float> = emptyList()) {
    val isRecording: Boolean get() = phase == VoicePhase.RECORDING || phase == VoicePhase.OVERTIME
}

/**
 * Finds the moment at which playing really began. The clock of the player moves in small jumps and is
 * late in between, so the earliest answer is the right one.
 */
class PlayStart(private val fromMs: Double) {
    var atNs: Long? = null
        private set

    fun add(nowNs: Long, positionMs: Double) {
        val played = positionMs - fromMs
        if (played <= 0) return
        val start = nowNs - (played * 1_000_000).roundToLong()
        atNs = minOf(atNs ?: start, start)
    }

    /** Puts a recording where its first sample belongs. Sound from before the video began to play is cut off. */
    fun place(voice: SoundItem, firstFrameNs: Long): SoundItem {
        val earlyMs = ((atNs ?: firstFrameNs) - firstFrameNs) / 1_000_000
        return if (earlyMs < 0) voice.copy(startMs = fromMs.roundToLong() - earlyMs)
        else voice.copy(startMs = fromMs.roundToLong(), trimStartMs = earlyMs.coerceAtMost(maxOf(0L, voice.sourceDurationMs - 100)))
    }
}

/**
 * One recording of a voice: a countdown, then the video plays while the microphone listens. It ends with
 * [stop], or when the video is paused. At the end of the video there is time to finish the sentence.
 */
class VoiceSession(
    context: Context, private val player: ProjectPlayer, private val scope: CoroutineScope,
    private val totalMs: () -> Long, private val onTake: (SoundItem) -> Unit, private val onNoMicrophone: () -> Unit, private val onNothing: () -> Unit
) {
    private val recorder = VoiceoverRecorder(context)
    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val _state = MutableStateFlow(VoiceState())
    val state: StateFlow<VoiceState> = _state
    private var job: Job? = null
    private var start = PlayStart(0.0)

    init {
        // Not immediate, so that a jump, which pauses and plays again at once, does not count.
        scope.launch(Dispatchers.Main) {
            player.isPlaying.collect { if (!it && _state.value.phase == VoicePhase.RECORDING) videoStopped() }
        }
    }

    /** With headphones the video can be heard without getting into the recording. */
    fun hasHeadphones(): Boolean = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in HEADPHONES }

    fun record() {
        if (_state.value.phase != VoicePhase.READY) return
        player.pause()
        if (player.positionMs.value >= totalMs() - 50) player.seekTo(0L)
        job = scope.launch {
            for (n in COUNT downTo 1) {
                _state.value = VoiceState(VoicePhase.COUNTING, n)
                delay(COUNT_MS)
            }
            start = PlayStart(player.positionMs.value.toDouble())
            _state.value = VoiceState(VoicePhase.RECORDING)
            recorder.start { level -> _state.update { it.copy(levels = it.levels + level) } }.onFailure {
                _state.value = VoiceState()
                onNoMicrophone()
                return@launch
            }
            player.play(silent = !hasHeadphones())
            repeat(START_TRIES) {
                player.exactMs()?.let { start.add(System.nanoTime(), it) }
                delay(5)
            }
        }
    }

    private fun videoStopped() {
        if (player.positionMs.value < totalMs() - 50) return stop()
        _state.update { it.copy(phase = VoicePhase.OVERTIME) }
        job = scope.launch {
            delay(OVERTIME_MS)
            stop()
        }
    }

    /** Ends the countdown, or the recording, which is then kept. */
    fun stop() {
        val phase = _state.value.phase
        if (phase == VoicePhase.READY) return
        job?.cancel()
        _state.value = VoiceState()
        if (phase == VoicePhase.COUNTING) return
        player.pause()
        val began = start
        scope.launch {
            val take = recorder.stop() ?: return@launch onNothing()
            onTake(began.place(SoundItem(kind = SoundKind.VOICE, path = take.file.path, sourceDurationMs = take.lengthMs), take.firstFrameNs))
        }
    }

    /** Forgets the recording, when its project is closed. */
    fun cancel() {
        job?.cancel()
        _state.value = VoiceState()
        recorder.cancel()
    }

    private companion object {
        const val COUNT = 3
        const val COUNT_MS = 800L
        const val START_TRIES = 200
        const val OVERTIME_MS = 10_000L
        val HEADPHONES = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_HEARING_AID, AudioDeviceInfo.TYPE_BLE_HEADSET
        )
    }
}
