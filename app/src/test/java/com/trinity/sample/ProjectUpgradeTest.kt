package com.trinity.sample

import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.ProjectDraft
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.domain.engine.JsonDraftRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ProjectUpgradeTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val repo by lazy { JsonDraftRepository(folder.newFolder("drafts"), folder.newFolder("exports")) }
    private fun load(json: String): EditorSnapshot = runBlocking {
        repo.listDrafts()
        File(folder.root, "drafts/old.json").writeText(json)
        repo.listDrafts().single().snapshot
    }

    @Test
    fun `a project from the single music version keeps its music voice and overlay sound`() {
        val p = load(
            """{"id":"old","title":"Old","updatedAtMs":1,"snapshot":{
              "clips":[{"id":"c","path":"/v.mp4","displayName":"c","durationMs":10000,"trimStartMs":0,"trimEndMs":10000,"speed":1.0}],
              "selectedMusic":{"id":"m","title":"Song","artist":"A","path":"/m.mp3","durationMs":9000,"startMs":1000,"endMs":5000},
              "musicFadeIn":true,"musicFadeOut":true,"musicVolume":0.4,"bgmPeaks":[0.1,0.9],
              "voiceovers":[{"id":"v","path":"/v.m4a","label":"Voice 1","startOffsetMs":2500,"durationMs":3000,"volume":0.8}],
              "pipOverlays":[{"id":"p","path":"/p.mp4","displayName":"p","isVideo":true,"startMs":0,"endMs":3000,"scale":0.4,"opacity":1.0}]}}"""
        )
        val music = p.sounds.filter { it.kind == SoundKind.MUSIC }
        assertEquals(listOf(0L, 4000L, 8000L), music.map { it.startMs })
        assertEquals(10_000L, music.last().endMs)
        assertTrue(music.all { it.trimStartMs == 1000L })
        assertEquals(1000L, music.first().fadeInMs)
        assertEquals(1000L, music.last().fadeOutMs)
        assertEquals(0L, music.first().fadeOutMs)
        assertEquals(0.4f, p.musicVolume, 0.001f)

        val voice = p.sounds.single { it.kind == SoundKind.VOICE }
        assertEquals(2500L to 5500L, voice.startMs to voice.endMs)
        assertEquals(0.8f, voice.volume, 0.001f)
        assertEquals(1f, p.pipOverlays.single().volume, 0f)
        assertNull(p.selectedMusic)
        assertEquals(EditorSnapshot.CURRENT_FORMAT, p.formatVersion)
    }

    @Test
    fun `a new project loads exactly as it was saved`() = runBlocking {
        val snapshot = EditorSnapshot(
            clips = listOf(MediaClip(id = "c", path = "/v.mp4", displayName = "c", durationMs = 5000, curveFrom = 0.25f, curveTo = 0.5f)),
            sounds = listOf(
                SoundItem(id = "1", kind = SoundKind.MUSIC, path = "/m.mp3", title = "m", sourceDurationMs = 5000, volume = 0f),
                SoundItem(id = "2", kind = SoundKind.VOICE, path = "/v.m4a", title = "v", sourceDurationMs = 3000, startMs = 900)
            ),
            formatVersion = EditorSnapshot.CURRENT_FORMAT
        )
        repo.saveDraft(ProjectDraft(id = "x", title = "New", snapshot = snapshot)).getOrThrow()
        assertEquals(snapshot, repo.listDrafts().single().snapshot)
    }
}
