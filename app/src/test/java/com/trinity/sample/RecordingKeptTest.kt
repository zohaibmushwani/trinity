package com.trinity.sample

import android.app.Application
import android.media.MediaMetadataRetriever
import android.os.Looper
import androidx.camera.video.Quality
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.trinity.sample.camera.CameraSession
import com.trinity.sample.camera.Recorded
import com.trinity.sample.camera.RecordingEnd
import com.trinity.sample.camera.SongPlan
import com.trinity.sample.camera.SongTake
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.JsonDraftRepository
import com.trinity.sample.domain.engine.TimelineEditor
import com.trinity.sample.ui.viewmodel.StudioViewModel
import com.trinity.sample.ui.viewmodel.addRecording
import com.trinity.sample.ui.viewmodel.needsMicAnswer
import com.trinity.sample.ui.viewmodel.openDraft
import com.trinity.sample.ui.viewmodel.tapMic
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowMediaMetadataRetriever
import org.robolectric.shadows.util.DataSource

/** What was recorded gets into its project, whatever the person does right after the stop button. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], shadows = [NoEngine::class], instrumentedPackages = ["com.trinity.sample.engine"])
class RecordingKeptTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val model = StudioViewModel(app)

    @After
    fun close() = model.player.close()

    private fun recording(name: String, ms: Long, end: RecordingEnd = RecordingEnd.DONE, song: SongTake? = null): Recorded {
        val file = File(app.cacheDir, "$name.mp4").apply { writeText("video") }
        val source = DataSource.toDataSource(file.path)
        for ((key, value) in listOf(
            MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO to "yes", MediaMetadataRetriever.METADATA_KEY_DURATION to "$ms",
            MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH to "1080", MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT to "1920"
        )) ShadowMediaMetadataRetriever.addMetadata(source, key, value)
        return Recorded(file, end, 1f, song, 60_000L)
    }

    private fun waitFor(what: String, isTrue: () -> Boolean) {
        val until = System.currentTimeMillis() + 10_000
        while (!isTrue()) {
            assertTrue("in time: $what", System.currentTimeMillis() < until)
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
    }

    private fun settle() = waitFor("nothing is on its way") { model.uiState.value.recordingsOnTheWay == 0 }

    private fun onPhone(id: String) = runBlocking { JsonDraftRepository(app).listDrafts() }.find { it.id == id }

    private val shown get() = model.uiState.value

    // --- Another project ---

    @Test
    fun `the first clip of a project is kept when another one is opened before it is ready`() {
        val made = model.openDraft()
        model.addRecording(recording("first", 4_000L), made)
        model.startNewProject()
        settle()
        assertTrue("it does not get into the project that is open now", shown.clips.isEmpty())
        val card = shown.drafts.single { it.id == made.id }
        assertEquals(listOf(4_000L), card.snapshot.clips.map { it.durationMs })
        assertEquals(made.title, card.title)
        waitFor("it is on the phone") { onPhone(made.id)?.snapshot?.clips?.size == 1 }
        model.loadDraft(card)
        assertEquals(1, shown.clips.size)
    }

    @Test
    fun `it goes after what was changed since it began`() {
        model.addClip(MediaClip(id = "a", path = "/a.mp4", durationMs = 1_000L, trimEndMs = 1_000L))
        val made = model.openDraft()
        model.addClip(MediaClip(id = "b", path = "/b.mp4", durationMs = 2_000L, trimEndMs = 2_000L))
        model.addRecording(recording("third", 3_000L), made)
        model.startNewProject()
        settle()
        assertEquals(listOf(1_000L, 2_000L, 3_000L), shown.drafts.single { it.id == made.id }.snapshot.clips.map { it.durationMs })
    }

    // --- The app is closed ---

    @Test
    fun `it is kept when the app is closed before it is ready`() {
        val store = ViewModelStore().apply { put("studio", model) }
        val made = model.openDraft()
        val recorded = recording("closed", 5_000L, RecordingEnd.CUT_SHORT)
        // The camera needs a moment to finish the file, and by then the screen is gone.
        store.clear()
        model.addRecording(recorded, made)
        waitFor("it is on the phone") { onPhone(made.id)?.snapshot?.clips?.singleOrNull()?.durationMs == 5_000L }
    }

    // --- The next clip ---

    @Test
    fun `nobody goes on before the clip is in, because the song would begin at the wrong place`() {
        model.edit { it.copy(sounds = listOf(SoundItem(path = "/s.mp3", title = "Song", kind = SoundKind.MUSIC, sourceDurationMs = 90_000L, trimEndMs = 90_000L))) }
        fun next() = SongPlan.of(shown.project, 1f, 60_000L)!!.fromMs
        assertEquals(0L, next())
        model.addRecording(recording("song", 4_000L, song = SongTake(0L, LongArray(0), 0L)), model.openDraft())
        waitFor("nothing is on its way") {
            // It must never look ready while the song would still begin where the last clip began.
            shown.recordingsOnTheWay.also { assertEquals(if (it > 0) 0L else 4_000L, next()) } == 0
        }
        assertEquals(4_000L, next())
    }

    @Test
    fun `a clip that comes while a finger drags is not lost`() {
        for (id in listOf("a", "b")) model.addClip(MediaClip(id = id, path = "/$id.mp4", durationMs = 4_000L, trimEndMs = 4_000L))
        model.addRecording(recording("late", 3_000L), model.openDraft())
        model.startDrag()
        model.drag { TimelineEditor.reorder(it, "a", 1) }
        settle()
        model.drag { TimelineEditor.reorder(it, "a", 1) }
        model.endDrag()
        assertEquals(listOf(4_000L, 4_000L, 3_000L), shown.clips.map { it.durationMs })
        assertEquals(listOf("b", "a"), shown.clips.take(2).map { it.id })
        model.undo()
        assertEquals("the drag", listOf("a", "b"), shown.clips.take(2).map { it.id })
        assertEquals(3, shown.clips.size)
        model.undo()
        assertEquals("the recording", listOf("a", "b"), shown.clips.map { it.id })
    }

    // --- What is said ---

    @Test
    fun `only what is kept is said to be kept`() {
        model.addRecording(recording("cut", 2_000L, RecordingEnd.CUT_SHORT), model.openDraft())
        settle()
        assertEquals(app.getString(R.string.camera_cut_short), shown.statusToast)
        assertEquals(1, shown.clips.size)
        model.clearToast()
        val empty = File(app.cacheDir, "empty.mp4").apply { writeText("") }
        model.addRecording(Recorded(empty, RecordingEnd.CUT_SHORT, 1f), model.openDraft())
        settle()
        assertEquals(app.getString(R.string.message_recording_failed), shown.statusToast)
        assertEquals(1, shown.clips.size)
    }

    @Test
    fun `a button that says Allow mic asks for it`() {
        assertTrue("without a song", model.tapMic(hasSong = false, mayUseMic = false))
        assertTrue("with a song it goes on first", model.tapMic(hasSong = true, mayUseMic = false))
        assertTrue(shown.isMicOnWithSong)
        // The person said no. The button says Allow mic, so it asks again and does not turn itself off.
        assertTrue(shown.needsMicAnswer(hasSong = true, mayUseMic = false))
        assertTrue(model.tapMic(hasSong = true, mayUseMic = false))
        assertTrue(shown.isMicOnWithSong)
        assertFalse(model.tapMic(hasSong = true, mayUseMic = true))
        assertFalse(shown.isMicOnWithSong)
        assertFalse(shown.needsMicAnswer(hasSong = true, mayUseMic = false))
    }

    @Test
    fun `files are not written on the thread of the screen`() = assertNull(CameraSession.newRecorder(Quality.FHD).executor)
}
