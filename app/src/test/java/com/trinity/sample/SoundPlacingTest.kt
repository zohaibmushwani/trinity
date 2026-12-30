package com.trinity.sample

import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.data.repository.VoiceoverRecorder
import com.trinity.sample.domain.engine.Balance
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.MixLimits
import com.trinity.sample.domain.engine.SoundBalance
import com.trinity.sample.domain.engine.SoundPlace
import com.trinity.sample.domain.engine.SoundPlacing
import com.trinity.sample.domain.engine.TimelineEditor
import com.trinity.sample.domain.engine.mixGroups
import com.trinity.sample.engine.MixGroup
import com.trinity.sample.engine.PcmCache
import com.trinity.sample.engine.Waveform
import com.trinity.sample.engine.groupGain
import com.trinity.sample.engine.mixClips
import com.trinity.sample.ui.viewmodel.PlayStart
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class SoundPlacingTest {
    private val song = SoundItem(kind = SoundKind.MUSIC, path = "/m", sourceDurationMs = 60_000, trimStartMs = 10_000, trimEndMs = 18_000)

    // --- Where a new sound goes ---

    @Test
    fun `at the line it is cut off where the video ends`() {
        val item = SoundPlacing.items(song, SoundPlace.AT_LINE, 20_000, 15_000).single()
        assertEquals(listOf(15_000L, 10_000L, 15_000L, 1000L), listOf(item.startMs, item.trimStartMs, item.trimEndMs, item.fadeOutMs))
    }

    @Test
    fun `with the line at the end it starts at the beginning`() {
        assertEquals(0L, SoundPlacing.items(song, SoundPlace.AT_LINE, 20_000, 20_000).single().startMs)
        assertEquals(0L, SoundPlacing.items(song, SoundPlace.FROM_START, 20_000, 9000).single().startMs)
    }

    @Test
    fun `the whole video is filled without gaps`() {
        val items = SoundPlacing.items(song, SoundPlace.WHOLE_VIDEO, 20_000, 9000)
        assertEquals(listOf(0L, 8000L, 16_000L), items.map { it.startMs })
        assertEquals(20_000L, items.last().endMs)
        assertEquals(listOf(0L, 0L, 1000L), items.map { it.fadeOutMs })
        assertEquals(3, items.map { it.id }.toSet().size)
    }

    @Test
    fun `strange parts and empty projects do not break it`() {
        assertEquals(emptyList<SoundItem>(), SoundPlacing.items(song.copy(trimStartMs = 9000, trimEndMs = 9000), SoundPlace.WHOLE_VIDEO, 20_000, 0))
        assertEquals(60_000L, SoundPlacing.items(song.copy(trimEndMs = 99_000), SoundPlace.AT_LINE, 0, 0).single().trimEndMs)
        assertTrue(SoundPlacing.items(song.copy(trimEndMs = 10_001), SoundPlace.WHOLE_VIDEO, 3_600_000, 0).size <= 300)
        assertEquals(0L, SoundPlacing.items(song.copy(kind = SoundKind.EFFECT), SoundPlace.AT_LINE, 20_000, 0).single().fadeOutMs)
    }

    // --- Cuts on beats ---

    @Test
    fun `cuts move to the nearest beat`() {
        val clips = listOf("a", "b", "c").map { MediaClip(id = it, path = "/$it", durationMs = 10_000, trimEndMs = 4000) }
        val before = EditorSnapshot(clips = clips, beatMarkersMs = (1..30).map { it * 700L })
        val after = SoundPlacing.cutOnBeats(before)
        val ends = clips.map { TimelineEditor.span(after, ItemRef(ItemKind.CLIP, it.id))!!.endMs }
        assertEquals(listOf(4200L, 8400L), ends.take(2).map { (it + 5) / 10 * 10 })
        assertEquals(before.beatMarkersMs, after.beatMarkersMs)
        assertEquals(before, SoundPlacing.cutOnBeats(before.copy(beatMarkersMs = emptyList())).copy(beatMarkersMs = before.beatMarkersMs))
    }

    // --- Balance ---

    private val mix = EditorSnapshot(
        clips = listOf(MediaClip(id = "c", path = "loud", durationMs = 10_000)),
        sounds = listOf(
            SoundItem(kind = SoundKind.MUSIC, path = "loud", sourceDurationMs = 10_000), SoundItem(kind = SoundKind.VOICE, path = "quiet", sourceDurationMs = 5000)
        )
    )

    private fun measure(p: EditorSnapshot) = runBlocking {
        SoundBalance.measure(p) { path -> List(200) { if (path == "loud") 0.6f else if (path == "quiet") 0.15f else 0f } }
    }

    private fun EditorSnapshot.heard(group: MixGroup) = measure(this).getValue(group) * groupGain(group)

    @Test
    fun `a balance goes by what is really heard`() {
        val measured = measure(mix)
        assertEquals(MixGroup.MUSIC, SoundBalance.loudest(mix.copy(originalVolume = 0.5f), measured))
        val voice = SoundBalance.apply(mix, Balance.VOICE, measured)
        assertEquals(MixGroup.VOICE, SoundBalance.loudest(voice, measured))
        val music = SoundBalance.apply(mix, Balance.MUSIC, measured)
        assertEquals(MixGroup.MUSIC, SoundBalance.loudest(music, measured))
        val even = SoundBalance.apply(mix, Balance.EVEN, measured)
        assertEquals(even.heard(MixGroup.VOICE), even.heard(MixGroup.MUSIC), 0.01f)
        assertTrue(listOf(voice, music, even).all { p -> MixGroup.entries.all { p.groupGain(it) <= MixLimits.TRACK } })
    }

    @Test
    fun `rows without sound are left alone`() {
        val silent = mix.copy(sounds = listOf(SoundItem(kind = SoundKind.MUSIC, path = "nothing", sourceDurationMs = 5000)), clips = emptyList())
        assertEquals(emptyMap<MixGroup, Float>(), measure(silent))
        assertEquals(silent, SoundBalance.apply(silent, Balance.EVEN, measure(silent)))
        assertNull(SoundBalance.loudest(silent, measure(silent)))
        assertEquals(listOf(MixGroup.MUSIC), silent.mixGroups())
    }

    @Test
    fun `a muted sound is not mixed and keeps its volume`() {
        val muted = mix.copy(sounds = mix.sounds.map { it.copy(isMuted = true, volume = 1.7f) })
        assertEquals(listOf("c"), muted.mixClips().map { it.id })
        assertTrue(muted.sounds.all { it.volume == 1.7f })
    }

    // --- Recording ---

    private val take = SoundItem(kind = SoundKind.VOICE, path = "/v", sourceDurationMs = 5000)

    @Test
    fun `a recording that began before the video is cut to fit`() {
        val start = PlayStart(2000.0)
        // The clock of the player is late by 0 to 20 ms and says nothing at first.
        start.add(1_000_000_000, 2000.0)
        assertNull(start.atNs)
        for ((ms, late) in listOf(1120 to 20, 1140 to 7, 1160 to 0, 1180 to 15)) start.add(ms * 1_000_000L, 2000.0 + ms - 1100 - late)
        assertEquals(1_100_000_000L, start.atNs)
        val placed = start.place(take, 1_000_000_000)
        assertEquals(2000L to 100L, placed.startMs to placed.trimStartMs)
    }

    @Test
    fun `a recording that began late starts later`() {
        val start = PlayStart(0.0).apply { add(1_050_000_000, 50.0) }
        assertEquals(30L to 0L, start.place(take, 1_030_000_000).let { it.startMs to it.trimStartMs })
        assertEquals(700L, PlayStart(700.0).place(take, 5).startMs)
        assertTrue(start.place(take, -60_000_000_000).trimStartMs < take.sourceDurationMs)
    }

    @Test
    fun `the recording has a correct header`() {
        val header = ByteBuffer.wrap(VoiceoverRecorder.wavHeader(96_000)).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(44, header.capacity())
        assertEquals(96_036, header.getInt(4))
        assertEquals(1, header.getShort(22).toInt())
        assertEquals(header.getInt(24) * 2, header.getInt(28))
        assertEquals(96_000, header.getInt(40))
    }

    // --- The wave of a song ---

    @Test
    fun `loudness is the same in pieces of any size`() {
        val parts = mutableListOf<List<Float>>()
        val bytes = ByteArray(Waveform.WINDOW_FRAMES * 4 * 205 + 100) { (it * 31 % 97).toByte() }
        val whole = PcmCache.LevelMeter {}.run {
            write(bytes)
            finish()
        }
        val pieces = PcmCache.LevelMeter { parts += it }.run {
            for (at in bytes.indices step 777) write(bytes, at, minOf(777, bytes.size - at))
            finish()
        }
        assertEquals(whole, pieces)
        assertEquals(206, whole.size)
        assertEquals(listOf(200), parts.map { it.size })
    }
}
