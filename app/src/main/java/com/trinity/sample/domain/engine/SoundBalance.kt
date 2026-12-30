package com.trinity.sample.domain.engine

import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.engine.MixGroup
import com.trinity.sample.engine.Waveform
import com.trinity.sample.engine.group
import com.trinity.sample.engine.groupGain
import kotlin.math.sqrt

/** Ready balances between the rows of the mixer. */
enum class Balance { VOICE, MUSIC, EVEN }

/** How loud the rows of the mixer really are, which depends on the recordings and not only on their settings. */
object SoundBalance {
    /** A comfortable level for what leads, on the scale of [Waveform.level]. */
    private const val LEAD = 0.45f

    /** Loudness of a row at 100 %: of everything in it that is heard, long things counting more. Rows without sound are left out. */
    suspend fun measure(p: EditorSnapshot, load: suspend (String) -> List<Float>): Map<MixGroup, Float> {
        val power = DoubleArray(MixGroup.entries.size)
        val time = LongArray(MixGroup.entries.size)
        suspend fun add(group: MixGroup, path: String, sourceMs: Long, fromMs: Long, toMs: Long, volume: Float) {
            if (volume <= 0f || sourceMs <= 0 || toMs <= fromMs) return
            val levels = load(path)
            val loud = loudness(Waveform.slice(levels, fromMs / sourceMs.toFloat(), toMs / sourceMs.toFloat(), minOf(200, levels.size))) * volume
            power[group.ordinal] += loud.toDouble() * loud * (toMs - fromMs)
            time[group.ordinal] += toMs - fromMs
        }
        p.clips.filter { !it.isFreezeFrame && !it.isMuted }
            .forEach { add(MixGroup.VIDEO, it.path, it.durationMs, it.safeTrimStartMs, it.safeTrimEndMs, it.volume) }
        p.pipOverlays.filter { it.isVideo }
            .forEach { add(MixGroup.VIDEO, it.path, it.sourceDurationMs, it.trimStartMs, it.trimStartMs + it.endMs - it.startMs, it.volume) }
        p.sounds.filter { !it.isMuted }.forEach { add(it.kind.group, it.path, it.sourceDurationMs, it.trimStartMs, it.trimEndMs, it.volume) }
        return MixGroup.entries.filter { power[it.ordinal] > 0 }.associateWith { sqrt(power[it.ordinal] / time[it.ordinal]).toFloat() }
    }

    /** Pauses between words do not make a voice quieter, so only the louder parts count. */
    fun loudness(levels: List<Float>): Float {
        val top = levels.maxOrNull() ?: return 0f
        val heard = levels.filter { it > top * 0.25f }
        return if (heard.isEmpty()) 0f else sqrt(heard.sumOf { it.toDouble() * it } / heard.size).toFloat()
    }

    /** The row that is loudest as it is set now, or null when there is nothing to compare. */
    fun loudest(p: EditorSnapshot, measured: Map<MixGroup, Float>): MixGroup? {
        val now = measured.mapValues { (group, loud) -> loud * p.groupGain(group) }.filterValues { it > 0f }
        return if (now.size < 2) null else now.maxBy { it.value }.key
    }

    /** Sets the volumes so that the rows really sound like [balance]. Effects and rows without sound stay as they are. */
    fun apply(p: EditorSnapshot, balance: Balance, measured: Map<MixGroup, Float>): EditorSnapshot {
        // Without a recorded voice the people in the video are the voice.
        val hasVoice = MixGroup.VOICE in measured
        val wanted = when (balance) {
            Balance.VOICE -> mapOf(MixGroup.VOICE to 1f, MixGroup.VIDEO to if (hasVoice) 0.4f else 1f, MixGroup.MUSIC to 0.22f)
            Balance.MUSIC -> mapOf(MixGroup.VOICE to 0.45f, MixGroup.VIDEO to 0.35f, MixGroup.MUSIC to 1f)
            Balance.EVEN -> mapOf(MixGroup.VOICE to 0.7f, MixGroup.VIDEO to 0.7f, MixGroup.MUSIC to 0.7f)
        }.filterKeys { it in measured }
        val volumes = wanted.mapValues { (group, share) -> LEAD * share / measured.getValue(group) }
        // When one cannot get loud enough, the others come down to it.
        val most = volumes.values.maxOrNull() ?: return p
        val fit = if (most > MixLimits.TRACK) MixLimits.TRACK / most else 1f
        return volumes.entries.fold(p) { out, (group, volume) -> out.withGroup(group, volume * fit, false) }
    }
}

/** A row of the mixer with a new volume, turned on or off. */
fun EditorSnapshot.withGroup(group: MixGroup, volume: Float, muted: Boolean): EditorSnapshot {
    val v = volume.coerceIn(0f, MixLimits.TRACK)
    return when (group) {
        MixGroup.VIDEO -> copy(originalVolume = v, isVideoMuted = muted)
        MixGroup.MUSIC -> copy(musicVolume = v, isMusicMuted = muted)
        MixGroup.VOICE -> copy(voiceVolume = v, isVoiceMuted = muted)
        MixGroup.EFFECTS -> copy(effectVolume = v, isEffectsMuted = muted)
    }
}

/** The rows that have something in them. */
fun EditorSnapshot.mixGroups(): List<MixGroup> = MixGroup.entries.filter { group ->
    sounds.any { it.kind.group == group } || group == MixGroup.VIDEO && (clips.any { !it.isFreezeFrame } || pipOverlays.any { it.isVideo })
}
