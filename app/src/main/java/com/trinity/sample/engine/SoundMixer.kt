package com.trinity.sample.engine

import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.data.model.VolumePoint
import com.trinity.sample.domain.engine.volumeEnvelope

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
    val role: Int = PLAIN,
    /** False makes the pitch follow the speed, as on a tape. */
    val keepPitch: Boolean = true,
    val duckedLevel: Float = 1f,
    val group: MixGroup = MixGroup.VIDEO,
    val envelope: List<VolumePoint> = emptyList()
) {
    companion object {
        const val PLAIN = 0
        const val DUCKED = 1
        const val LEADING = 2
    }
}

/** The rows of the mixer. The sound taken out of a clip still belongs to the video. */
enum class MixGroup { VIDEO, MUSIC, VOICE, EFFECTS }

val SoundKind.group: MixGroup
    get() = when (this) {
        SoundKind.MUSIC -> MixGroup.MUSIC
        SoundKind.VOICE -> MixGroup.VOICE
        SoundKind.EFFECT -> MixGroup.EFFECTS
        SoundKind.ORIGINAL -> MixGroup.VIDEO
    }

/** Everything that can be heard in a project: clip sound, overlay sound, music and voice. */
fun EditorSnapshot.mixClips(): List<MixClip> = buildList {
    val video = groupGain(MixGroup.VIDEO)
    var at = 0L
    clips.forEach { clip ->
        val gain = clip.volume * video
        if (!clip.isFreezeFrame && !clip.isMuted && gain > 0f) {
            add(
                MixClip(
                    clip.id, clip.path, at, clip.safeTrimStartMs, clip.safeTrimEndMs - clip.safeTrimStartMs,
                    gain, clip.fadeInMs, clip.fadeOutMs, clip.speedPoints, keepPitch = clip.keepPitch, envelope = clip.volumeEnvelope()
                )
            )
        }
        at += clip.effectiveDurationMs
    }
    pipOverlays.filter { it.isVideo && it.volume * video > 0f }.forEach {
        add(MixClip(it.id, it.path, it.startMs, it.trimStartMs, it.endMs - it.startMs, it.volume * video))
    }
    sounds.forEach {
        val gain = if (it.isMuted) 0f else it.volume * groupGain(it.kind.group)
        val role = when {
            !duckMusic -> MixClip.PLAIN
            it.kind == SoundKind.MUSIC -> MixClip.DUCKED
            it.kind == SoundKind.VOICE -> MixClip.LEADING
            else -> MixClip.PLAIN
        }
        if (gain > 0f) add(
            MixClip(
                it.id, it.path, it.startMs, it.trimStartMs, it.trimEndMs - it.trimStartMs, gain, it.fadeInMs, it.fadeOutMs,
                it.partSpeed, role, it.keepPitch, duckLevel, it.kind.group, it.envelope
            )
        )
    }
}

/** How loud a whole row of the mixer is. 0 when it is turned off. */
fun EditorSnapshot.groupGain(group: MixGroup): Float = if (isGroupMuted(group)) 0f else groupVolume(group)

fun EditorSnapshot.groupVolume(group: MixGroup): Float = when (group) {
    MixGroup.VIDEO -> originalVolume
    MixGroup.MUSIC -> musicVolume
    MixGroup.VOICE -> voiceVolume
    MixGroup.EFFECTS -> effectVolume
}

fun EditorSnapshot.isGroupMuted(group: MixGroup): Boolean = when (group) {
    MixGroup.VIDEO -> isVideoMuted
    MixGroup.MUSIC -> isMusicMuted
    MixGroup.VOICE -> isVoiceMuted
    MixGroup.EFFECTS -> isEffectsMuted
}

/** Mixes the sound of a project in C++. The preview and the saved video use the same mix. */
class SoundMixer : AutoCloseable {
    private var handle = NativeEngine.mixerCreate()

    /**
     * [pcm] maps a media path to its decoded sound. Clips without one are silent. Returns how many are
     * silent because their decoded sound is gone or could not be opened.
     */
    @Synchronized
    fun setClips(clips: List<MixClip>, pcm: Map<String, String>): Int {
        if (handle == 0L) return 0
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
            numbers[i * CLIP_STRIDE + 7] = if (clip.keepPitch) 1.0 else 0.0
            numbers[i * CLIP_STRIDE + 8] = clip.duckedLevel.toDouble()
            numbers[i * CLIP_STRIDE + 9] = clip.group.ordinal.toDouble()
        }
        return NativeEngine.mixerSetClips(
            handle,
            Array(ready.size) { ready[it].id },
            Array(ready.size) { pcm.getValue(ready[it].path) },
            numbers,
            Array(ready.size) { i -> ready[i].speed.flatMap { listOf(it.first, it.second) }.toFloatArray() },
            Array(ready.size) { i -> ready[i].envelope.flatMap { listOf(it.atMs.toFloat(), it.volume) }.toFloatArray() }
        )
    }

    /** Fills [out] with [frames] stereo frames starting at frame [position]. */
    @Synchronized
    fun render(position: Long, out: ShortArray, frames: Int) {
        if (handle != 0L) NativeEngine.mixerRender(handle, position, out, frames) else out.fill(0)
    }

    /** Loudness of each [MixGroup] in the last block, for the level bars. */
    @Synchronized
    fun levels(): FloatArray = FloatArray(MixGroup.entries.size).also { if (handle != 0L) NativeEngine.mixerLevels(handle, it) }

    @Synchronized
    override fun close() {
        if (handle != 0L) NativeEngine.mixerDestroy(handle)
        handle = 0L
    }

    companion object {
        const val CLIP_STRIDE = 10
        const val SAMPLE_RATE = 48_000
        const val CHANNELS = 2
        const val FRAMES_PER_MS = SAMPLE_RATE / 1000L
    }
}
