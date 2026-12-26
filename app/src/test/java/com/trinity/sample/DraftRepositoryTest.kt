package com.trinity.sample

import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.ProjectDraft
import com.trinity.sample.domain.engine.DefaultMediaImportValidator
import com.trinity.sample.domain.engine.JsonDraftRepository
import com.trinity.sample.domain.engine.MediaValidationResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DraftRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `save list duplicate and delete drafts round trip safely`() = runTest {
        val draftsDir = tempFolder.newFolder("drafts")
        val exportsDir = tempFolder.newFolder("exports")
        val repo = JsonDraftRepository(draftsDir, exportsDir)

        val saved = repo.saveDraft(
            ProjectDraft(
                id = "draft/../unsafe id",
                title = "  ",
                snapshot = EditorSnapshot(
                    clips = listOf(
                        MediaClip(path = "/tmp/sample.mp4", displayName = "Clip 1", durationMs = 2000L)
                    )
                )
            )
        ).getOrThrow()

        assertEquals("Untitled Edit", saved.title)
        assertEquals(1, repo.listDrafts().size)

        val copy = repo.duplicateDraft(saved.id).getOrThrow()
        assertEquals("Untitled Edit (Copy)", copy.title)
        assertEquals(2, repo.listDrafts().size)

        repo.deleteDraft(saved.id).getOrThrow()
        assertEquals(1, repo.listDrafts().size)
    }

    @Test
    fun `corrupted draft json file is ignored without crashing`() = runTest {
        val draftsDir = tempFolder.newFolder("drafts_bad")
        val exportsDir = tempFolder.newFolder("exports_bad")
        File(draftsDir, "corrupt.json").writeText("{ not valid json !!!")

        val repo = JsonDraftRepository(draftsDir, exportsDir)
        assertTrue(repo.listDrafts().isEmpty())
    }

    @Test
    fun `legacy v1 draft json missing speedCurve and canvasConfig loads safely`() = runTest {
        val draftsDir = tempFolder.newFolder("drafts_v1")
        val exportsDir = tempFolder.newFolder("exports_v1")
        val legacyJson = """
            {
              "id": "legacy_1",
              "title": "Old Project",
              "updatedAtMs": 1700000000000,
              "snapshot": {
                "clips": [
                  {
                    "id": "c1",
                    "path": "/tmp/old.mp4",
                    "displayName": "Clip 1",
                    "durationMs": 4000,
                    "trimStartMs": 0,
                    "trimEndMs": 4000,
                    "speed": 1.0
                  }
                ],
                "aspectRatio": "SQUARE_1_1"
              }
            }
        """.trimIndent()
        File(draftsDir, "legacy_1.json").writeText(legacyJson)

        val repo = JsonDraftRepository(draftsDir, exportsDir)
        val loaded = repo.listDrafts().single()
        assertEquals("Old Project", loaded.title)
        assertEquals(4000L, loaded.snapshot.clips.single().effectiveDurationMs)
        assertEquals(com.trinity.sample.data.model.SpeedCurvePreset.NONE, loaded.snapshot.clips.single().speedCurve)
        assertEquals(com.trinity.sample.data.model.AspectRatioPreset.SQUARE_1_1, loaded.snapshot.canvasConfig.aspectRatio)
        assertEquals(com.trinity.sample.data.model.CanvasScaleMode.FILL, loaded.snapshot.canvasConfig.scaleMode)
        assertTrue(loaded.snapshot.clips.single().keyframes.isEmpty())
        assertTrue(loaded.snapshot.captions.isEmpty())
        assertTrue(loaded.snapshot.stickers.isEmpty())
        assertTrue(loaded.snapshot.pipOverlays.isEmpty())
        assertTrue(loaded.snapshot.voiceovers.isEmpty())
        assertTrue(loaded.snapshot.beatMarkersMs.isEmpty())
        assertTrue(loaded.snapshot.bgmPeaks.isEmpty())
    }

    @Test
    fun `deleteExport blocks paths outside exports directory`() = runTest {
        val draftsDir = tempFolder.newFolder("d")
        val exportsDir = tempFolder.newFolder("e")
        val outsideFile = tempFolder.newFile("secret.mp4").apply { writeBytes(byteArrayOf(1, 2, 3)) }

        val repo = JsonDraftRepository(draftsDir, exportsDir)
        assertFalse(repo.deleteExport(outsideFile.absolutePath))
        assertTrue(outsideFile.exists())
    }

    @Test
    fun `media validator rejects empty missing zero-byte and invalid duration clips`() {
        val validator = DefaultMediaImportValidator()
        val emptyFile = tempFolder.newFile("empty.mp4")
        val goodFile = tempFolder.newFile("good.mp4").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }

        assertTrue(validator.validateTimeline(emptyList()) is MediaValidationResult.Invalid)
        assertTrue(
            validator.validateClip(MediaClip(path = "", displayName = "NoPath", durationMs = 1000L)) is MediaValidationResult.Invalid
        )
        assertTrue(
            validator.validateClip(MediaClip(path = "/no/such/file.mp4", displayName = "Missing", durationMs = 1000L)) is MediaValidationResult.Invalid
        )
        assertTrue(
            validator.validateClip(MediaClip(path = emptyFile.absolutePath, displayName = "Zero", durationMs = 1000L)) is MediaValidationResult.Invalid
        )
        assertTrue(
            validator.validateClip(MediaClip(path = goodFile.absolutePath, displayName = "BadDur", durationMs = 0L)) is MediaValidationResult.Invalid
        )
        assertTrue(
            validator.validateClip(MediaClip(path = goodFile.absolutePath, displayName = "Good", durationMs = 1500L)) is MediaValidationResult.Valid
        )
    }
}
