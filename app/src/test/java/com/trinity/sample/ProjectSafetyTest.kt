package com.trinity.sample

import android.graphics.Bitmap
import android.net.Uri
import android.os.Looper
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.trinity.sample.data.model.EffectPreset
import com.trinity.sample.data.model.GlEffectType
import com.trinity.sample.data.model.KeyframeItem
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.ProjectDraft
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.TrimEdge
import com.trinity.sample.ui.screens.addSamples
import com.trinity.sample.ui.screens.copyDraft
import com.trinity.sample.ui.viewmodel.StudioViewModel
import com.trinity.sample.ui.viewmodel.addCaptionLine
import com.trinity.sample.ui.viewmodel.chooseEffect
import com.trinity.sample.ui.viewmodel.effectAt
import com.trinity.sample.ui.viewmodel.endCaptionTyping
import com.trinity.sample.ui.viewmodel.finishCaption
import com.trinity.sample.ui.viewmodel.finishTitle
import com.trinity.sample.ui.viewmodel.importMedia
import com.trinity.sample.ui.viewmodel.moveCaptions
import com.trinity.sample.ui.viewmodel.removeEffectHere
import com.trinity.sample.ui.viewmodel.replaceClip
import com.trinity.sample.ui.viewmodel.setCaptionEdge
import com.trinity.sample.ui.viewmodel.startTitle
import com.trinity.sample.ui.viewmodel.typeCaption
import com.trinity.sample.ui.viewmodel.typeTitle
import java.time.Duration
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowContentResolver

/** Work is never lost, doubled or put into another project, whatever the user does right after it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TrinityApp::class, shadows = [NoEngine::class], instrumentedPackages = ["com.trinity.sample.engine"])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProjectSafetyTest {
    private val app: TrinityApp = ApplicationProvider.getApplicationContext()
    private val kept = SavedStateHandle()
    private var model = StudioViewModel(app, kept)
    private val project get() = model.uiState.value.project
    private val drafts get() = model.uiState.value.drafts

    @After
    fun close() = model.player.close()

    private object Types : android.content.ContentProvider() {
        override fun onCreate() = true
        override fun getType(uri: Uri) = "image/jpeg"
        override fun query(uri: Uri, p: Array<String>?, s: String?, a: Array<String>?, o: String?) = null
        override fun insert(uri: Uri, v: android.content.ContentValues?) = null
        override fun delete(uri: Uri, s: String?, a: Array<String>?) = 0
        override fun update(uri: Uri, v: android.content.ContentValues?, s: String?, a: Array<String>?) = 0
    }

    private fun photo(name: String, width: Int): Uri {
        val bytes = java.io.ByteArrayOutputStream().also { Bitmap.createBitmap(width, 30, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 90, it) }
        val uri = Uri.parse("content://media/$name")
        shadowOf(app.contentResolver).registerInputStreamSupplier(uri) { bytes.toByteArray().inputStream() }
        ShadowContentResolver.registerProviderInternal("media", Types)
        return uri
    }

    private fun pump(ms: Long) = repeat((ms / 20).toInt()) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20))
        Thread.sleep(2)
    }

    private fun waitFor(what: () -> Boolean) {
        repeat(300) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(5))
            if (what()) return
            Thread.sleep(10)
        }
        throw AssertionError("Did not happen: ${model.uiState.value}")
    }

    private fun onPhone(id: String): ProjectDraft? = runBlocking { app.container.draftRepository.listDrafts() }.find { it.id == id }

    /** A project that has been on the phone for a while. */
    private fun savedProject(): String {
        model.addClip(MediaClip(id = "c", path = "/c.mp4", durationMs = 10_000L))
        model.addSticker("🔥", "Fire")
        val id = model.uiState.value.activeDraftId
        model.saveNow()
        waitFor { onPhone(id)?.snapshot?.stickers?.size == 1 }
        pump(200)
        return id
    }

    // --- Leaving and opening again ---

    @Test
    fun `a project opened again at once has the last change, also on the phone`() {
        val id = savedProject()
        val card = drafts.first { it.id == id }
        model.addSticker("🌊", "Wave")
        model.saveNow()
        // Even the card from before the change opens what was made last.
        model.loadDraft(card)
        assertEquals(2, project.stickers.size)
        assertNull(model.uiState.value.selection)
        pump(3000)
        assertEquals(2, project.stickers.size)
        assertEquals(2, onPhone(id)?.snapshot?.stickers?.size)
        model.undo()
        assertEquals("leaving does not take away Undo", 1, project.stickers.size)
    }

    @Test
    fun `cards show the last change right after leaving`() {
        val id = savedProject()
        model.addSticker("🌊", "Wave")
        model.saveNow()
        assertEquals(2, drafts.first { it.id == id }.snapshot.stickers.size)
        // Over to another project and back, before anything reached the phone.
        model.startNewProject()
        assertEquals(0, project.clips.size)
        model.loadDraft(drafts.first { it.id == id })
        assertEquals(2, project.stickers.size)
        pump(3000)
        assertEquals(2, onPhone(id)?.snapshot?.stickers?.size)
    }

    @Test
    fun `a copy made at once has the last change`() {
        val id = savedProject()
        val card = drafts.first { it.id == id }
        model.addSticker("🌊", "Wave")
        model.copyDraft(card)
        waitFor { drafts.size == 2 }
        assertEquals(2, drafts.first { it.id != id }.snapshot.stickers.size)
    }

    @Test
    fun `opening a project without a change does not write it again`() {
        val id = savedProject()
        model.startNewProject()
        pump(2000)
        val before = onPhone(id)!!.updatedAtMs
        model.loadDraft(drafts.first { it.id == id })
        pump(2500)
        assertEquals(before, onPhone(id)!!.updatedAtMs)
    }

    // --- Closed by Android while a file is picked ---

    /** The app starts again with what Android kept. Its project is mostly not read from the phone yet, but a fast phone can have done it: both must work. */
    private fun restart() {
        model.player.close()
        model = StudioViewModel(app, SavedStateHandle(kept.keys().associateWith { kept.get<Any>(it) }))
    }

    @Test
    fun `clips picked before the app was closed go into their project`() {
        val id = savedProject()
        restart()
        model.importMedia(listOf(photo("a", 40)))
        waitFor { project.clips.size == 2 }
        assertEquals(id, model.uiState.value.activeDraftId)
        assertEquals(1, project.stickers.size)
        assertFalse(model.uiState.value.isImporting)
    }

    @Test
    fun `an overlay and a replaced clip wait for their project too`() {
        savedProject()
        restart()
        model.replaceClip("c", photo("a", 44))
        model.importPipMedia(photo("b", 55))
        waitFor { project.pipOverlays.isNotEmpty() && project.clips.single().width == 44 }
        assertEquals("c", project.clips.single().id)
    }

    @Test
    fun `a new project started first is not replaced by the old one`() {
        savedProject()
        restart()
        model.startNewProject()
        val new = model.uiState.value.activeDraftId
        pump(500)
        assertEquals(new, model.uiState.value.activeDraftId)
        assertEquals(0, project.clips.size)
    }

    // --- Slow work for another project ---

    @Test
    fun `an overlay that arrives late stays out of another project`() {
        savedProject()
        model.importPipMedia(photo("late", 40))
        assertTrue("the user sees that something is going on", model.uiState.value.isImporting)
        model.startNewProject()
        waitFor { !model.uiState.value.isImporting }
        pump(100)
        assertEquals(0, project.pipOverlays.size)
    }

    @Test
    fun `two quick taps add our own pictures once`() {
        model.addSamples()
        model.addSamples()
        waitFor { project.clips.isNotEmpty() && !model.uiState.value.isImporting }
        model.addSamples()
        pump(500)
        assertEquals(3, project.clips.size)
    }

    // --- Words that were never typed ---

    private fun withClip() = model.addClip(MediaClip(id = "c", path = "/c.mp4", durationMs = 10_000L))

    @Test
    fun `an empty title does not come back with Redo`() {
        withClip()
        model.startTitle()
        model.undo()
        assertTrue(project.textOverlays.isEmpty())
        assertEquals("only the title went", 1, project.clips.size)
        model.redo()
        assertTrue(project.textOverlays.isEmpty())
        model.undo()
        assertEquals(0, project.clips.size)
    }

    @Test
    fun `an empty title does not come back past other changes either`() {
        withClip()
        val id = model.startTitle()
        model.moveCaptions(-0.1f)
        model.endGesture()
        model.finishTitle(id)
        val moved = project.captionStyle
        model.undo()
        assertNotEquals(moved, project.captionStyle)
        assertTrue(project.textOverlays.isEmpty())
        model.redo()
        assertEquals(moved, project.captionStyle)
        assertTrue(project.textOverlays.isEmpty())
    }

    @Test
    fun `Undo and Redo of a cleared title`() {
        withClip()
        val id = model.startTitle()
        model.typeTitle(id, "Hello")
        model.finishTitle(id)
        model.typeTitle(id, "")
        model.undo()
        assertEquals("Hello", project.textOverlays.single().text)
        model.redo()
        assertTrue("the cleared title is gone, not blank", project.textOverlays.isEmpty())
        model.undo()
        assertEquals("Hello", project.textOverlays.single().text)
    }

    @Test
    fun `adding and typing a caption is one Undo`() {
        withClip()
        val id = model.addCaptionLine()
        model.setCaptionEdge(id, TrimEdge.END, 5000L)
        model.typeCaption(id, "H")
        model.typeCaption(id, "Hi")
        model.endCaptionTyping(id)
        model.finishCaption(id)
        assertEquals("Hi" to 5000L, project.captions.single().let { it.text to it.endMs })
        model.undo()
        assertTrue(project.captions.isEmpty())
        model.redo()
        assertEquals("Hi", project.captions.single().text)
    }

    @Test
    fun `a caption without words leaves no trace`() {
        withClip()
        val id = model.addCaptionLine()
        // The keyboard goes away first, then the panel.
        model.endCaptionTyping(id)
        model.finishCaption(id)
        assertTrue(project.captions.isEmpty())
        model.undo()
        assertEquals("only the clip was there to undo", 0, project.clips.size)
    }

    @Test
    fun `leaving one line does not cut the typing of the next in two`() {
        withClip()
        val one = model.addCaptionLine()
        model.typeCaption(one, "One")
        val two = model.addCaptionLine()
        model.finishCaption(one)
        model.typeCaption(two, "Two")
        model.finishCaption(two)
        model.undo()
        assertEquals(listOf("One"), project.captions.map { it.text })
    }

    // --- The end of the video ---

    private fun effect(type: GlEffectType) = EffectPreset(type.ordinal, type.name, type.name, type.folderKey, "", effectType = type)

    @Test
    fun `an effect chosen at the end of the video can be changed and removed`() {
        withClip()
        model.player.setProject(project, emptyList())
        model.player.seekTo(10_000L)
        model.chooseEffect(effect(GlEffectType.GLITCH))
        model.player.seekTo(10_000L)
        model.chooseEffect(effect(GlEffectType.RAIN))
        assertEquals(GlEffectType.RAIN, project.appliedEffects.single().preset.effectType)
        model.player.seekTo(10_000L)
        assertEquals(project.appliedEffects.single(), model.uiState.value.effectAt(model.player.positionMs.value))
        model.removeEffectHere()
        assertTrue(project.appliedEffects.isEmpty())
    }

    @Test
    fun `going to the end while it plays stays there`() {
        withClip()
        model.player.setProject(project, emptyList())
        for (i in 1..20) {
            model.player.seekTo(4_000L)
            model.player.play()
            // The pictures come from another thread, which must not move the playhead any more.
            Thread.sleep(i % 4 * 7L)
            model.player.seekTo(10_000L)
            assertFalse("it must not begin again", model.player.isPlaying.value)
            pump(60)
            assertEquals(10_000L, model.player.positionMs.value)
        }
        model.player.play()
        assertTrue("play still begins again from there", model.player.isPlaying.value)
        model.player.seekTo(4_000L)
        assertTrue("and goes on from anywhere else", model.player.isPlaying.value)
        assertTrue(model.player.positionMs.value >= 4_000L)
    }

    // --- Movement and speed ---

    @Test
    fun `movement stays with its picture through any speed and is one Undo`() {
        model.addClip(MediaClip(id = "c", path = "/c.mp4", durationMs = 10_000L, keyframes = listOf(KeyframeItem("a", 0L), KeyframeItem("b", 8_123L, scale = 2f))))
        for (speed in listOf(1.5f, 3f, 40f, 100f, 0.1f, 2f)) model.setClipSpeed("c", speed)
        assertEquals(listOf(0L, 4_062L), project.clips.single().keyframes.map { it.timeOffsetMs })
        for (speed in listOf(100f, 1f)) model.setClipSpeed("c", speed)
        assertEquals("nothing is lost on the way", 8_123L, project.clips.single().keyframes.last().timeOffsetMs)
        model.setClipSpeed("c", 4f)
        model.endGesture()
        model.undo()
        assertEquals(1f, project.clips.single().speed)
        assertEquals(8_123L, project.clips.single().keyframes.last().timeOffsetMs)
    }

    @Test
    fun `a selected effect is the one that changes, wherever the line is`() {
        withClip()
        model.player.setProject(project, emptyList())
        model.player.seekTo(0L)
        model.chooseEffect(effect(GlEffectType.GLITCH))
        val first = project.appliedEffects.single().id
        model.player.seekTo(6000L)
        model.chooseEffect(effect(GlEffectType.RAIN))
        model.select(ItemRef(ItemKind.EFFECT, first))
        model.player.seekTo(6000L)
        model.chooseEffect(effect(GlEffectType.SNOW))
        assertEquals(listOf(GlEffectType.SNOW, GlEffectType.RAIN), project.appliedEffects.map { it.preset.effectType })
    }
}
