package com.trinity.sample

import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.KeyframeItem
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.ProjectDraft
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.data.model.SpeedCurvePreset
import com.trinity.sample.data.model.VolumePoint
import com.trinity.sample.domain.engine.ClipTimeMap
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.JsonDraftRepository
import com.trinity.sample.domain.engine.TimelineEditor
import com.trinity.sample.domain.engine.TrimEdge
import com.trinity.sample.domain.engine.takeOutSound
import com.trinity.sample.engine.MixClip
import com.trinity.sample.engine.MixGroup
import com.trinity.sample.engine.mixClips
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.math.abs

class SoundTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val clip = MediaClip(id = "a", path = "/a", durationMs = 20_000, trimStartMs = 2000, trimEndMs = 12_000)
    private val music = SoundItem(id = "m", kind = SoundKind.MUSIC, path = "/m", sourceDurationMs = 30_000)
    private val voice = SoundItem(id = "v", kind = SoundKind.VOICE, path = "/v", sourceDurationMs = 2000, startMs = 1000)
    private val pop = SoundItem(id = "e", kind = SoundKind.EFFECT, path = "/e", sourceDurationMs = 300, startMs = 500)
    private val project = EditorSnapshot(clips = listOf(clip), sounds = listOf(music, voice, pop), formatVersion = EditorSnapshot.CURRENT_FORMAT)

    private fun EditorSnapshot.mix() = mixClips().associateBy { it.id }

    @Test
    fun `only a voice lowers the music`() {
        val mix = project.copy(duckLevel = 0.1f).mix()
        assertEquals(MixClip.DUCKED, mix.getValue("m").role)
        assertEquals(0.1f, mix.getValue("m").duckedLevel, 0f)
        assertEquals(MixClip.LEADING, mix.getValue("v").role)
        assertEquals(MixClip.PLAIN, mix.getValue("e").role)
        assertEquals(MixClip.PLAIN, mix.getValue("a").role)
        assertTrue(project.copy(duckMusic = false).mixClips().all { it.role == MixClip.PLAIN })
    }

    @Test
    fun `each row of the mixer has its own volume and can be turned off`() {
        val set = project.copy(originalVolume = 0.5f, musicVolume = 2f, voiceVolume = 1.5f, effectVolume = 0.25f)
        assertEquals(listOf(0.5f, 2f, 1.5f, 0.25f), listOf("a", "m", "v", "e").map { set.mix().getValue(it).gain })
        assertEquals(setOf("a", "v", "e"), set.copy(isMusicMuted = true).mix().keys)
        assertEquals(setOf("m"), set.copy(isVideoMuted = true, isVoiceMuted = true, isEffectsMuted = true).mix().keys)
        assertEquals(MixGroup.VIDEO, set.copy(sounds = listOf(pop.copy(kind = SoundKind.ORIGINAL))).mix().getValue("e").group)
    }

    @Test
    fun `volume pins and pitch reach the mixer`() {
        val pins = listOf(KeyframeItem(timeOffsetMs = 4000, volume = 0f), KeyframeItem(timeOffsetMs = 1000, volume = 0.5f))
        val mix = project.copy(clips = listOf(clip.copy(keyframes = pins, keepPitch = false))).mix().getValue("a")
        assertEquals(listOf(VolumePoint(1000, 0.5f), VolumePoint(4000, 0f)), mix.envelope)
        assertEquals(false, mix.keepPitch)
        assertTrue(project.copy(clips = listOf(clip.copy(keyframes = listOf(KeyframeItem())))).mix().getValue("a").envelope.isEmpty())
    }

    @Test
    fun `sound taken out of a clip is mixed exactly like the clip`() {
        val pins = listOf(KeyframeItem(timeOffsetMs = 0, volume = 0.5f), KeyframeItem(timeOffsetMs = 900, volume = 1f))
        for (source in listOf(
            clip, clip.copy(speed = 2f, volume = 3f, fadeInMs = 200), clip.copy(speedCurve = SpeedCurvePreset.HERO, keepPitch = false, keyframes = pins),
            clip.copy(speedCurve = SpeedCurvePreset.MONTAGE, curveFrom = 0.2f, curveTo = 0.7f)
        )) {
            val before = EditorSnapshot(clips = listOf(source)).mix().getValue("a")
            val sound = source.takeOutSound(0, "").copy(id = "a")
            assertEquals(source.effectiveDurationMs, sound.lengthMs)
            val after = EditorSnapshot(clips = listOf(source.copy(isMuted = true)), sounds = listOf(sound)).mix().getValue("a")
            assertEquals(before, after.copy(duckedLevel = before.duckedLevel, speed = before.speed))
            before.speed.zip(after.speed).forEach { (a, b) ->
                assertEquals(a.first, b.first, 1e-4f)
                assertEquals(a.second, b.second, 1e-4f)
            }
        }
    }

    /** Source time that is heard at a moment of the timeline. */
    private fun EditorSnapshot.heardAt(ms: Long): Double {
        val sound = sounds.first { ms >= it.startMs && ms < it.endMs }
        return sound.trimStartMs + ClipTimeMap((sound.trimEndMs - sound.trimStartMs).toDouble(), sound.partSpeed).toSourceMs((ms - sound.startMs).toDouble())
    }

    @Test
    fun `trimming and splitting a sound with its own speed keeps it in time`() {
        val sound = clip.copy(speedCurve = SpeedCurvePreset.HERO).takeOutSound(0, "").copy(id = "s", envelope = listOf(VolumePoint(3000, 1f)))
        val before = EditorSnapshot(clips = listOf(clip.copy(speed = 0.5f)), sounds = listOf(sound))
        val ref = ItemRef(ItemKind.SOUND, "s")
        val cut = TimelineEditor.split(before, ref, 4000, "s2")
        val trimmed = TimelineEditor.trim(TimelineEditor.trim(before, ref, TrimEdge.START, 2500), ref, TrimEdge.END, -3000)
        assertEquals(2500L, trimmed.sounds.single().startMs)
        assertEquals((sound.endMs - 3000).toDouble(), trimmed.sounds.single().endMs.toDouble(), 4.0)
        assertEquals(500L, trimmed.sounds.single().envelope.single().atMs)
        for (ms in 0 until sound.lengthMs - 5 step 100) {
            assertTrue("cut at $ms", abs(cut.heardAt(ms) - before.heardAt(ms)) < 4)
            if (ms in 2500 until sound.endMs - 3005) assertTrue("trim at $ms", abs(trimmed.heardAt(ms) - before.heardAt(ms)) < 4)
        }
        // Pulled out again, it goes on past the clip it came from.
        val back = TimelineEditor.trim(trimmed, ref, TrimEdge.START, -2500)
        assertTrue(abs(back.heardAt(1000) - before.heardAt(1000)) < 4)
        assertTrue(abs(TimelineEditor.trim(before, ref, TrimEdge.END, 60_000).sounds.single().trimEndMs - 20_000) < 3)
    }

    @Test
    fun `a plain sound is trimmed to the millisecond`() {
        val p = project.copy(sounds = listOf(music.copy(trimEndMs = 8000)))
        val after = TimelineEditor.trim(p, ItemRef(ItemKind.SOUND, "m"), TrimEdge.START, 1234).sounds.single()
        assertEquals(listOf(1234L, 1234L, 8000L), listOf(after.startMs, after.trimStartMs, after.trimEndMs))
    }

    @Test
    fun `older and damaged projects open with safe levels`() = runBlocking {
        val repo = JsonDraftRepository(folder.newFolder("drafts"), folder.newFolder("exports"))
        File(folder.root, "drafts/p.json").writeText(
            """{"id":"p","title":"P","snapshot":{"formatVersion":2,"originalVolume":9,"clips":[{"id":"c","path":"/c","volume":7}],
              "sounds":[{"id":"s","kind":"VOICE","path":"/s","volume":2.5,"speedPoints":null,"envelope":[null]}]}}"""
        )
        val p = repo.listDrafts().single().snapshot
        assertEquals(listOf(2f, 0.7f, 1f, 1f, 0.25f), listOf(p.originalVolume, p.musicVolume, p.voiceVolume, p.effectVolume, p.duckLevel))
        assertEquals(3f, p.clips.single().volume, 0f)
        assertEquals(2.5f, p.sounds.single().volume, 0f)
        assertTrue(p.sounds.single().run { speedPoints.isEmpty() && envelope.isEmpty() && keepPitch })
        val sound = clip.copy(speedCurve = SpeedCurvePreset.HERO).takeOutSound(0, "x")
        repo.saveDraft(ProjectDraft(id = "q", title = "Q", snapshot = p.copy(sounds = listOf(sound)))).getOrThrow()
        assertEquals(sound, repo.listDrafts().first { it.id == "q" }.snapshot.sounds.single())
    }
}
