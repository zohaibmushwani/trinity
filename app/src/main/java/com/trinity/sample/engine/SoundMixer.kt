package com.trinity.sample.engine

import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.SoundKind

/** One sound to mix. Times are timeline milliseconds, or source milliseconds where named so. */
data class MixClip(
    val id: String,
    val path: String,
    val startMs: Long,
    val sourceStartMs: Long,
    val sourceLengthMs: Long,
    val gain: Float,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val speed: List<Pair<Float, Float>> = listOf(0f to 1f, 1f to 1f),
    /** [DUCKED] sounds get quieter while a [LEADING] one plays. The numbers match audio_mixer.h. */
    val role: Int = PLAIN
) {
    companion object {
        const val PLAIN = 0
        const val DUCKED = 1
        const val LEADING = 2
    }
}

/** Everything that can be heard in a project: clip sound, overlay sound, music and voice. */
fun EditorSnapshot.mixClips(): List<MixClip> = buildList {
    var at = 0L
    clips.forEach { clip ->
        val gain = clip.volume * originalVolume
        if (!clip.isFreezeFrame && !clip.isMuted && gain > 0f) {
            add(
                MixClip(
                    clip.id, clip.path, at, clip.safeTrimStartMs, clip.safeTrimEndMs - clip.safeTrimStartMs,
                    gain, clip.fadeInMs, clip.fadeOutMs, clip.speedPoints
                )
            )
        }
        at += clip.effectiveDurationMs
    }
    pipOverlays.filter { it.isVideo && it.volume > 0f }.forEach {
        add(MixClip(it.id, it.path, it.startMs, it.trimStartMs, it.endMs - it.startMs, it.volume * originalVolume))
    }
    sounds.forEach {
        val gain = it.volume * if (it.kind == SoundKind.MUSIC) musicVolume else 1f
        val role = when {
            !duckMusic -> MixClip.PLAIN
            it.kind == SoundKind.MUSIC -> MixClip.DUCKED
            else -> MixClip.LEADING
        }
        if (gain > 0f) add(MixClip(it.id, it.path, it.startMs, it.trimStartMs, it.lengthMs, gain, it.fadeInMs, it.fadeOutMs, role = role))
    }
}

/** Mixes the sound of a project in C++. The preview and the saved video use the same mix. */
class SoundMixer : AutoCloseable {
    private var handle = NativeEngine.mixerCreate()

    /** [pcm] maps a media path to its decoded sound. Clips without one are silent. */
    @Synchronized
    fun setClips(clips: List<MixClip>, pcm: Map<String, String>) {
        if (handle == 0L) return
        val ready = clips.filter { it.path in pcm }
        val numbers = DoubleArray(ready.size * CLIP_STRIDE)
        ready.forEachIndexed { i, clip ->
            listOf(
                clip.startMs, clip.sourceStartMs, clip.sourceLengthMs
            ).forEachIndexed { n, ms -> numbers[i * CLIP_STRIDE + n] = (ms * FRAMES_PER_MS).toDouble() }
            numbers[i * CLIP_STRIDE + 3] = clip.gain.toDouble()
            numbers[i * CLIP_STRIDE + 4] = (clip.fadeInMs * FRAMES_PER_MS).toDouble()
            numbers[i * CLIP_STRIDE + 5] = (clip.fadeOutMs * FRAMES_PER_MS).toDouble()
            numbers[i * CLIP_STRIDE + 6] = clip.role.toDouble()
        }
        NativeEngine.mixerSetClips(
            handle,
            Array(ready.size) { ready[it].id },
            Array(ready.size) { pcm.getValue(ready[it].path) },
            numbers,
            Array(ready.size) { i -> ready[i].speed.flatMap { listOf(it.first, it.second) }.toFloatArray() }
        )
    }

    /** Fills [out] with [frames] stereo frames starting at frame [position]. */
    @Synchronized
    fun render(position: Long, out: ShortArray, frames: Int) {
        if (handle != 0L) NativeEngine.mixerRender(handle, position, out, frames) else out.fill(0)
    }

    @Synchronized
    override fun close() {
        if (handle != 0L) NativeEngine.mixerDestroy(handle)
        handle = 0L
    }

    companion object {
        const val CLIP_STRIDE = 7
        const val SAMPLE_RATE = 48_000
        const val CHANNELS = 2
        const val FRAMES_PER_MS = SAMPLE_RATE / 1000L
    }
}
