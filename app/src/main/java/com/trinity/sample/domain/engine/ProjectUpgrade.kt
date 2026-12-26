package com.trinity.sample.domain.engine

import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.SoundKind

/** Brings projects saved by older versions of the app to the current format. */
object ProjectUpgrade {
    private const val OLD_FADE_MS = 1000L
    private const val MAX_REPEATS = 50

    fun upgrade(snapshot: EditorSnapshot): EditorSnapshot {
        if (snapshot.formatVersion >= EditorSnapshot.CURRENT_FORMAT) return snapshot
        return snapshot.copy(
            sounds = snapshot.sounds + oldMusic(snapshot) + oldVoiceovers(snapshot),
            // Fields added in format 2 read as 0 from an older file.
            pipOverlays = snapshot.pipOverlays.map { it.copy(volume = 1f) },
            selectedMusic = null,
            voiceovers = emptyList(),
            bgmPeaks = emptyList(),
            formatVersion = EditorSnapshot.CURRENT_FORMAT
        )
    }

    /** The old editor looped its one song until the video ended. */
    private fun oldMusic(snapshot: EditorSnapshot): List<SoundItem> {
        val music = snapshot.selectedMusic ?: return emptyList()
        val videoMs = snapshot.totalDurationMs
        val span = music.trimmedDurationMs
        val items = mutableListOf<SoundItem>()
        var start = 0L
        while (start < videoMs && items.size < MAX_REPEATS) {
            val length = minOf(span, videoMs - start)
            items += SoundItem(
                kind = SoundKind.MUSIC,
                path = music.path,
                title = music.title,
                sourceDurationMs = music.durationMs,
                startMs = start,
                trimStartMs = music.startMs,
                trimEndMs = music.startMs + length
            )
            start += length
        }
        if (items.isEmpty()) return items
        if (snapshot.musicFadeIn) items[0] = items[0].copy(fadeInMs = OLD_FADE_MS.coerceAtMost(items[0].lengthMs))
        if (snapshot.musicFadeOut) {
            val last = items.last()
            items[items.lastIndex] = last.copy(fadeOutMs = OLD_FADE_MS.coerceAtMost(last.lengthMs))
        }
        return items
    }

    private fun oldVoiceovers(snapshot: EditorSnapshot) = snapshot.voiceovers.map {
        SoundItem(
            id = it.id,
            kind = SoundKind.VOICE,
            path = it.path,
            title = it.label,
            sourceDurationMs = it.durationMs,
            startMs = it.startOffsetMs,
            volume = it.volume
        )
    }
}
