package com.trinity.sample

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.google.gson.Gson
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.EnterPreset
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.Motion
import com.trinity.sample.data.model.ProjectDraft
import com.trinity.sample.data.model.StickerOverlayItem
import com.trinity.sample.data.model.TextLook
import com.trinity.sample.data.model.TextOverlayItem
import com.trinity.sample.data.model.TextSide
import com.trinity.sample.data.model.TextStylePreset
import com.trinity.sample.data.repository.OwnTitleStyles
import com.trinity.sample.data.repository.StickerCatalog
import com.trinity.sample.data.repository.TitleStyles
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.JsonDraftRepository
import com.trinity.sample.domain.engine.TimelineEditor
import com.trinity.sample.ui.screens.tileWords
import com.trinity.sample.ui.viewmodel.StudioViewModel
import com.trinity.sample.ui.viewmodel.changeSticker
import com.trinity.sample.ui.viewmodel.changeTitle
import com.trinity.sample.ui.viewmodel.endTitleGesture
import com.trinity.sample.ui.viewmodel.finishTitle
import com.trinity.sample.ui.viewmodel.startTitle
import com.trinity.sample.ui.viewmodel.titleStyle
import com.trinity.sample.ui.viewmodel.typeTitle
import com.trinity.sample.ui.viewmodel.withLook
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], shadows = [NoEngine::class], instrumentedPackages = ["com.trinity.sample.engine"])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TitleEditingTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val viewModel = StudioViewModel(ApplicationProvider.getApplicationContext<Application>()).apply { addClip(MediaClip(id = "c", path = "", durationMs = 10_000L)) }
    private val project get() = viewModel.uiState.value.project
    private val titles get() = project.textOverlays

    @After
    fun close() = viewModel.player.close()

    /** Undo until nothing is left, to count the steps. */
    private fun steps(): Int = generateSequence { if (viewModel.uiState.value.canUndo) viewModel.undo() else null }.count()

    @Test
    fun `adding and typing a title is one Undo`() {
        val id = viewModel.startTitle()
        assertEquals(ItemRef(ItemKind.TEXT, id), viewModel.uiState.value.selection)
        assertEquals(0.5f, titles.single().positionY)
        for (n in 1..5) viewModel.typeTitle(id, "Hello".take(n))
        viewModel.finishTitle(id)
        assertEquals("Hello", titles.single().text)
        viewModel.undo()
        assertTrue(titles.isEmpty())
        viewModel.redo()
        assertEquals("Hello", titles.single().text)
    }

    @Test
    fun `a later visit is one more Undo and spaces at the end are dropped`() {
        val id = viewModel.startTitle()
        viewModel.typeTitle(id, "One")
        viewModel.finishTitle(id)
        viewModel.typeTitle(id, "One ")
        viewModel.typeTitle(id, "One two\n")
        viewModel.finishTitle(id)
        assertEquals("One two", titles.single().text)
        viewModel.undo()
        assertEquals("One", titles.single().text)
        viewModel.undo()
        assertTrue(titles.isEmpty())
    }

    @Test
    fun `a new title without words leaves no trace`() {
        val id = viewModel.startTitle()
        viewModel.changeTitle(id, isDragging = false) { it.withLook { look -> look.copy(fontId = "anton") } }
        viewModel.typeTitle(id, "x")
        viewModel.typeTitle(id, "  \n")
        viewModel.finishTitle(id)
        assertTrue(titles.isEmpty())
        assertNull(viewModel.uiState.value.selection)
        // Only the clip is left to undo.
        assertEquals(1, steps())
        // Closing twice, or a title that is gone, is no problem.
        viewModel.finishTitle(id)
        viewModel.typeTitle("no such title", "x")
        viewModel.changeTitle("no such title", false) { it }
    }

    @Test
    fun `clearing an old title removes it and Undo brings the words back`() {
        val id = viewModel.startTitle()
        viewModel.typeTitle(id, "Hello")
        viewModel.finishTitle(id)
        viewModel.typeTitle(id, "")
        viewModel.finishTitle(id)
        assertTrue(titles.isEmpty())
        viewModel.undo()
        assertEquals("Hello", titles.single().text)
    }

    @Test
    fun `a look is its own Undo and a slider is one`() {
        val id = viewModel.startTitle()
        viewModel.typeTitle(id, "Hello")
        val fire = TitleStyles.ready.first { it.id == "fire" }
        viewModel.changeTitle(id, false) { it.copy(colorHex = fire.colorHex, look = fire.look) }
        for (n in 1..9) viewModel.changeTitle(id, true) { it.withLook { look -> look.copy(edge = n / 30f) } }
        viewModel.endTitleGesture(id)
        for (n in 1..9) viewModel.changeTitle(id, true) { it.withLook { look -> look.copy(glow = n / 30f) } }
        viewModel.finishTitle(id)
        assertEquals(0.3f, titles.single().look!!.glow)
        viewModel.undo()
        assertEquals(fire.look.glow, titles.single().look!!.glow)
        viewModel.undo()
        assertEquals(fire.look, titles.single().look)
        viewModel.undo()
        assertEquals("Hello" to TitleStyles.First.look, titles.single().let { it.text to it.look })
        viewModel.undo()
        assertTrue(titles.isEmpty())
    }

    @Test
    fun `a slider that comes back to where it was is no step`() {
        val id = viewModel.startTitle()
        viewModel.typeTitle(id, "Hello")
        viewModel.finishTitle(id)
        viewModel.changeTitle(id, true) { it.copy(scale = 2f) }
        viewModel.changeTitle(id, true) { it.copy(scale = 1.4f) }
        viewModel.endTitleGesture(id)
        assertEquals(2, steps())
    }

    @Test
    fun `a title of an older project keeps its look when one thing changes`() {
        val old = TextOverlayItem(text = "Hi", style = TextStylePreset.NEON, colorHex = "#FF3B5C")
        assertEquals("#FF3B5C", old.titleStyle.look.glowHex)
        val new = old.withLook { it.copy(isItalic = true) }
        assertEquals("#FFFFFF", new.colorHex)
        assertEquals("#FF3B5C", new.look!!.glowHex)
        assertTrue(new.look!!.isItalic)
    }

    @Test
    fun `copies and halves keep every field`() {
        val title = TextOverlayItem("t", "سلام 🎉", TextStylePreset.NEON, "#123456", 0.2f, 0.3f, 1.7f, 33f, 1000L, 5000L, TitleStyles.ready[3].look.copy(side = TextSide.RIGHT, shadowBlur = 0.3f, backFollowsLines = true), Motion(EnterPreset.TYPE))
        val sticker = StickerOverlayItem("s", "shape:arrow", "Arrow", 0.2f, 0.3f, 1.7f, 33f, 1000L, 5000L, "#FF0000", Motion(EnterPreset.POP))
        val p = EditorSnapshot(clips = listOf(MediaClip(id = "c", durationMs = 10_000L)), textOverlays = listOf(title), stickers = listOf(sticker))
        for (ref in listOf(ItemRef(ItemKind.TEXT, "t"), ItemRef(ItemKind.STICKER, "s"))) for (isCut in listOf(false, true)) {
            val q = if (isCut) TimelineEditor.split(p, ref, 3000L, "new") else TimelineEditor.duplicate(p, ref, "new")
            fun plain(t: TextOverlayItem) = t.copy(id = "t", startMs = 1000L, endMs = 5000L, motion = title.motion)
            fun plain(s: StickerOverlayItem) = s.copy(id = "s", startMs = 1000L, endMs = 5000L, motion = sticker.motion)
            if (ref.kind == ItemKind.TEXT) assertEquals(listOf(title, title), q.textOverlays.map(::plain)) else assertEquals(listOf(sticker, sticker), q.stickers.map(::plain))
            // A copy moves the same way; of two halves only the first comes in.
            val enters = if (ref.kind == ItemKind.TEXT) q.textOverlays.map { it.motion.enter } else q.stickers.map { it.motion.enter }
            val own = if (ref.kind == ItemKind.TEXT) title.motion.enter else sticker.motion.enter
            assertEquals(listOf(own, if (isCut) EnterPreset.NONE else own), enters)
        }
    }

    @Test
    fun `a drawn sticker changes its colour with one Undo`() {
        viewModel.addSticker("shape:star", "Star", "#FFE600")
        val id = project.stickers.single().id
        for (hex in listOf("#111111", "#222222", "#333333")) viewModel.changeSticker(id, true) { it.copy(colorHex = hex) }
        viewModel.endGesture()
        assertEquals("#333333", project.stickers.single().colorHex)
        viewModel.undo()
        assertEquals("#FFE600", project.stickers.single().colorHex)
    }

    @Test
    fun `saved projects open again, also damaged and older ones`() = runBlocking {
        val drafts = folder.newFolder()
        val repo = JsonDraftRepository(drafts, folder.newFolder())
        val look = TitleStyles.ready[2].look
        val saved = ProjectDraft(id = "a", snapshot = EditorSnapshot(
            clips = listOf(MediaClip(id = "c", durationMs = 1000L)), textOverlays = listOf(TextOverlayItem(id = "1", text = "Hi", look = look), TextOverlayItem(id = "2", text = " ", look = look)),
            stickers = listOf(StickerOverlayItem(glyph = "🔥"))
        ))
        repo.saveDraft(saved).getOrThrow()
        val back = repo.listDrafts().single().snapshot
        assertEquals(look, back.textOverlays.single().look)
        val json = File(drafts, "a.json")
        json.writeText(json.readText().replace("\"fontId\":\"anton\",", "").replace("\"side\":\"CENTER\"", "\"side\":\"DIAGONAL\"").replace("\"edge\":0.2", "\"edge\":77").replace("\"colorHex\":\"#FFFFFF\",\"motion\"", "\"motion\""))
        val odd = repo.listDrafts().single().snapshot
        assertEquals("system", odd.textOverlays.single().look!!.fontId)
        assertEquals(TextSide.CENTER, odd.textOverlays.single().look!!.side)
        assertEquals(0.3f, odd.textOverlays.single().look!!.edge)
        assertEquals("#FFFFFF", odd.stickers.single().colorHex)
        assertNotNull(Gson().toJson(odd))
    }

    @Test
    fun `own styles stay after a restart, newest first and without doubles`() = runBlocking {
        val file = File(folder.root, "styles.json")
        val styles = OwnTitleStyles(file)
        styles.load()
        assertTrue(styles.all.value.isEmpty())
        styles.save("#FF0000", TextLook("anton"))
        styles.save("#00FF00", TextLook("bebas"))
        styles.save("#FF0000", TextLook("anton"))
        val again = OwnTitleStyles(file).apply { load() }
        assertEquals(listOf("anton", "bebas"), again.all.value.map { it.look.fontId })
        again.remove(again.all.value.first().id)
        assertEquals("bebas", OwnTitleStyles(file).apply { load() }.all.value.single().look.fontId)
        file.writeText("[{\"id\":\"x\"},null,{\"id\":\"y\",\"colorHex\":\"#FFFFFF\",\"look\":{}}]")
        assertEquals(listOf("y"), OwnTitleStyles(file).apply { load() }.all.value.map { it.id })
        file.writeText("not json")
        val broken = OwnTitleStyles(file).apply { save("#FFFFFF", TextLook()) }
        assertEquals(1, broken.all.value.size)
    }

    @Test
    fun `tiles show the first words`() {
        assertEquals("", tileWords("  \n"))
        assertEquals("Hello", tileWords("Hello"))
        assertEquals("My first day", tileWords("My first\nday at the sea"))
        assertTrue(tileWords("Supercalifragilisticexpialidocious").length <= 24)
        assertEquals("👨‍👩‍👧‍👦👨‍👩‍👧‍👦", tileWords("👨‍👩‍👧‍👦".repeat(9)))
    }

    @Test
    fun `there are enough stickers and none twice`() {
        val all = StickerCatalog.emoji.flatMap { it.shown }
        assertTrue("${all.size}", all.size >= 150)
        assertEquals(all.size, all.toSet().size)
        assertFalse(StickerCatalog.emoji.any { it.shown.isEmpty() })
    }
}
