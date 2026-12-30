package com.trinity.sample

import com.trinity.sample.data.model.ClipLook
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.PipOverlayItem
import com.trinity.sample.data.model.ProjectDraft
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.data.model.StickerOverlayItem
import com.trinity.sample.data.model.TextOverlayItem
import com.trinity.sample.domain.engine.FirstVideoGuide
import com.trinity.sample.domain.engine.GuideStep
import com.trinity.sample.domain.engine.GuideStore
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.JsonDraftRepository
import com.trinity.sample.domain.engine.RecycleBin
import com.trinity.sample.domain.engine.TimelineEditor
import com.trinity.sample.ui.components.Lane
import com.trinity.sample.ui.components.forVisible
import com.trinity.sample.ui.components.lanesOf
import com.trinity.sample.ui.screens.GuidePlace
import com.trinity.sample.ui.screens.Tool
import com.trinity.sample.ui.screens.guideHint
import com.trinity.sample.ui.screens.whyNot
import com.trinity.sample.ui.viewmodel.StudioUiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class ShellLogicTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun clip(id: String, ms: Long = 4000) = MediaClip(id = id, path = "/$id.mp4", durationMs = ms)
    private fun still(id: String, ms: Long = FirstVideoGuide.STILL_MS) = MediaClip(id = id, path = "/$id.jpg", durationMs = ms, isFreezeFrame = true, freezeImagePath = "/$id.jpg", isMuted = true)
    private fun overlay(id: String, from: Long, to: Long) = PipOverlayItem(id = id, path = "/$id", startMs = from, endMs = to)
    private fun EditorSnapshot.order() = pipOverlays.map { it.id }
    private fun ref(id: String) = ItemRef(ItemKind.VIDEO_OVERLAY, id)

    // --- Layers ---

    @Test
    fun `what lies in front has the higher row on the timeline`() {
        val p = EditorSnapshot(clips = listOf(clip("a", 20_000)), pipOverlays = listOf(overlay("back", 0, 5000), overlay("front", 2000, 6000), overlay("alone", 7000, 9000)))
        val rows = lanesOf(p).first { it.lane == Lane.VIDEO }.rows.drop(1).map { row -> row.map { it.ref.id } }
        assertEquals(listOf(listOf("front"), listOf("back", "alone")), rows)
    }

    @Test
    fun `stickers and titles share rows, with titles in front as in the picture`() {
        val p = EditorSnapshot(
            clips = listOf(clip("a", 20_000)), textOverlays = listOf(TextOverlayItem(id = "words", startMs = 0, endMs = 4000)),
            stickers = listOf(StickerOverlayItem(id = "smile", startMs = 1000, endMs = 3000))
        )
        assertEquals(listOf(listOf("words"), listOf("smile")), lanesOf(p).first { it.lane == Lane.TEXT }.rows.map { row -> row.map { it.ref.id } })
    }

    @Test
    fun `an item passes only what it overlaps`() {
        val p = EditorSnapshot(pipOverlays = listOf(overlay("a", 0, 5000), overlay("far", 9000, 9500), overlay("b", 1000, 5000), overlay("c", 2000, 5000)))
        assertEquals(listOf("far", "b", "a", "c"), TimelineEditor.restack(p, ref("a"), 1).order())
        assertEquals(listOf("far", "b", "c", "a"), TimelineEditor.restack(p, ref("a"), 9).order())
        assertEquals(listOf("c", "a", "far", "b"), TimelineEditor.restack(p, ref("c"), -2).order())
        assertEquals("nothing overlaps it", p, TimelineEditor.restack(p, ref("far"), 1))
        assertEquals("already in front", p, TimelineEditor.restack(p, ref("c"), 1))
        assertSame(p, TimelineEditor.restack(p, ItemRef(ItemKind.SOUND, "a"), 1))
        assertEquals(p, TimelineEditor.restack(p, ref("missing"), 1))
    }

    // --- Sound of all clips and snapping ---

    @Test
    fun `all clips are muted together and pictures do not count`() {
        val p = EditorSnapshot(clips = listOf(clip("a"), still("s"), clip("b").copy(isMuted = true)))
        assertFalse(TimelineEditor.areClipsMuted(p))
        val quiet = TimelineEditor.muteClips(p, true)
        assertTrue(TimelineEditor.areClipsMuted(quiet))
        assertFalse(TimelineEditor.areClipsMuted(TimelineEditor.muteClips(quiet, false)))
        assertFalse("only pictures", TimelineEditor.areClipsMuted(EditorSnapshot(clips = listOf(still("s")))))
        val silent = p.copy(originalVolume = 0f)
        assertTrue(TimelineEditor.areClipsMuted(silent))
        assertEquals(1f, TimelineEditor.muteClips(silent, false).originalVolume)
    }

    @Test
    fun `a trimmed clip does not stick to clips that move along with it`() {
        val p = EditorSnapshot(clips = listOf(clip("a"), clip("b")), sounds = listOf(SoundItem(id = "m", path = "/m", sourceDurationMs = 9000, startMs = 500, trimEndMs = 2500)), beatMarkersMs = listOf(1234))
        assertEquals(listOf(0L, 500L, 700L, 1234L, 3000L), TimelineEditor.snapPoints(p, 700, ItemRef(ItemKind.CLIP, "a")))
        assertTrue(4000L in TimelineEditor.snapPoints(p, 700, ItemRef(ItemKind.SOUND, "m")))
    }

    @Test
    fun `the nearest place wins and far ones do not pull`() {
        assertEquals(-3L, TimelineEditor.snapShift(listOf(103, 220), listOf(100, 230), 10))
        assertNull(TimelineEditor.snapShift(listOf(150), listOf(100, 200), 10))
        assertNull(TimelineEditor.snapShift(emptyList(), listOf(1), 10))
        assertEquals(0L, TimelineEditor.snapShift(listOf(100), listOf(100), 10))
    }

    @Test
    fun `only beats on the screen are drawn`() {
        val seen = mutableListOf<Long>()
        val beats = List(100) { it * 500L }
        forVisible(beats, 990f, 2000f) { seen += it }
        assertEquals(listOf(1000L, 1500L, 2000L), seen)
        forVisible(beats, 90_000f, 99_000f) { error("none") }
        forVisible(emptyList(), 0f, 1f) { error("none") }
    }

    @Test
    fun `a project with everything opens again as it was`() = runTest {
        val repo = JsonDraftRepository(folder.newFolder("d"), folder.newFolder("e"))
        val p = EditorSnapshot(
            clips = listOf(clip("a").copy(look = ClipLook("tea"), isMuted = true, speed = 2f), still("s")), formatVersion = EditorSnapshot.CURRENT_FORMAT,
            pipOverlays = listOf(overlay("front", 0, 2000), overlay("back", 0, 2000)), textOverlays = listOf(TextOverlayItem(id = "t", text = "سلام")),
            sounds = listOf(SoundItem(id = "m", path = "/m", sourceDurationMs = 9000)), beatMarkersMs = listOf(5, 10)
        )
        repo.saveDraft(ProjectDraft(id = "x", title = "Mine", snapshot = p)).getOrThrow()
        assertEquals(p, repo.listDrafts().single().snapshot)
    }

    // --- Tools that cannot work now ---

    @Test
    fun `a tool says what it waits for`() {
        val empty = StudioUiState()
        assertEquals(R.string.why_no_clip, whyNot(Tool.FILTERS, empty, 0))
        assertNull(whyNot(Tool.ADD_CLIP, empty, 0))
        val one = StudioUiState(project = EditorSnapshot(clips = listOf(clip("a"))), selection = ItemRef(ItemKind.CLIP, "a"))
        assertEquals(R.string.why_one_clip, whyNot(Tool.TRANSITION, one, 0))
        assertEquals(R.string.why_first, whyNot(Tool.EARLIER, one, 0))
        assertEquals(R.string.why_last, whyNot(Tool.LATER, one, 0))
        assertEquals(R.string.message_split_too_close, whyNot(Tool.SPLIT, one, 100))
        assertNull(whyNot(Tool.SPLIT, one, 2000))
        val two = StudioUiState(project = EditorSnapshot(clips = listOf(clip("a"), still("s"))), selection = ItemRef(ItemKind.CLIP, "s"))
        assertEquals(R.string.why_line_outside, whyNot(Tool.SPLIT, two, 1000))
        assertEquals(R.string.why_picture, whyNot(Tool.SPEED, two, 1000))
        assertNull(whyNot(Tool.EARLIER, two, 1000))
        assertNull(whyNot(Tool.TRANSITION, two, 1000))
        assertNull(whyNot(Tool.DELETE, two, 1000))
    }

    @Test
    fun `freezing and taking the sound say why they cannot`() {
        val p = EditorSnapshot(clips = listOf(clip("a"), clip("b")))
        fun state(of: EditorSnapshot, id: String) = StudioUiState(project = of, selection = ItemRef(ItemKind.CLIP, id))
        assertNull(whyNot(Tool.FREEZE, state(p, "a"), 1000))
        // Another clip is on screen, and its picture would have stopped.
        assertEquals(R.string.why_line_not_on_clip, whyNot(Tool.FREEZE, state(p, "b"), 1000))
        assertNull("the last picture belongs to the last clip", whyNot(Tool.FREEZE, state(p, "b"), p.totalDurationMs))
        assertNull(whyNot(Tool.TAKE_SOUND, state(p, "a"), 1000))
        val taken = p.copy(
            clips = p.clips.map { if (it.id == "a") it.copy(isMuted = true) else it },
            sounds = listOf(SoundItem(id = "t", kind = SoundKind.ORIGINAL, path = clip("a").path, sourceDurationMs = 5000, trimEndMs = 5000))
        )
        assertEquals(R.string.why_sound_taken, whyNot(Tool.TAKE_SOUND, state(taken, "a"), 1000))
        // Its sound was deleted since, so it can be taken again.
        assertNull(whyNot(Tool.TAKE_SOUND, state(taken.copy(sounds = emptyList()), "a"), 1000))
    }

    @Test
    fun `without a clip nothing opens, but what is left can be deleted`() {
        val left = StudioUiState(project = EditorSnapshot(textOverlays = listOf(TextOverlayItem(id = "t", text = "Hi"))), selection = ItemRef(ItemKind.TEXT, "t"))
        assertNull(whyNot(Tool.DELETE, left, 0))
        assertNull(whyNot(Tool.DUPLICATE, left, 0))
        assertEquals(R.string.why_no_clip, whyNot(Tool.EDIT_TEXT, left, 0))
        assertEquals(R.string.why_no_clip, whyNot(Tool.ADD_TEXT, left, 0))
        assertEquals(R.string.why_no_clip, whyNot(Tool.SOUND, left, 0))
    }

    // --- Deleting ---

    private fun TestScope.bin(erased: MutableList<String>) = RecycleBin(backgroundScope, 6000) { erased += it.key }

    @Test
    fun `nothing is erased while it can be undone`() = runTest {
        val erased = mutableListOf<String>()
        val bin = bin(erased)
        bin.put(RecycleBin.Item("a", "A"))
        advanceTimeBy(5900)
        assertEquals(setOf("a"), bin.hidden.value)
        assertTrue(erased.isEmpty())
        bin.undo()
        advanceTimeBy(60_000)
        assertTrue(erased.isEmpty())
        assertTrue(bin.hidden.value.isEmpty())
        assertNull(bin.last.value)
    }

    @Test
    fun `it is erased once the moment is over, and undo then does nothing`() = runTest {
        val erased = mutableListOf<String>()
        val bin = bin(erased)
        bin.put(RecycleBin.Item("a", "A"))
        advanceTimeBy(6100)
        bin.undo()
        assertEquals(listOf("a"), erased)
        assertTrue(bin.hidden.value.isEmpty())
    }

    @Test
    fun `deleting two in a row brings back only the second`() = runTest {
        val erased = mutableListOf<String>()
        val bin = bin(erased)
        bin.put(RecycleBin.Item("a", "A"))
        advanceTimeBy(1000)
        bin.put(RecycleBin.Item("b", "B"))
        runCurrent()
        bin.undo()
        advanceTimeBy(20_000)
        assertEquals(listOf("a"), erased)
    }

    // --- The guided first video ---

    private class Memory(override var isOver: Boolean = false, override var projectId: String? = null) : GuideStore

    @Test
    fun `each step waits for the real thing`() {
        var p = EditorSnapshot()
        fun step(isSaved: Boolean = false) = FirstVideoGuide.stepOf(p, isSaved)
        assertEquals(GuideStep.PICK, step())
        p = p.copy(clips = listOf(clip("a"), still("s")))
        assertEquals(GuideStep.TRIM, step())
        val whole = p
        p = p.copy(clips = listOf(clip("a").copy(trimStartMs = 500), still("s")))
        assertEquals(GuideStep.WORDS, step())
        p = p.copy(textOverlays = listOf(TextOverlayItem(text = "Hi")))
        assertEquals(GuideStep.MUSIC, step())
        p = p.copy(sounds = listOf(SoundItem(path = "/m", sourceDurationMs = 1000)))
        assertEquals(GuideStep.SAVE, step())
        assertEquals(GuideStep.DONE, step(isSaved = true))
        // Undo goes back with the project.
        p = whole
        assertEquals(GuideStep.TRIM, step())
        p = p.copy(clips = listOf(still("s", ms = 2400)))
        assertEquals("a shorter picture counts too", GuideStep.WORDS, step())
    }

    @Test
    fun `the guide belongs to one project, survives a restart and never offers itself again`() {
        val memory = Memory()
        val guide = FirstVideoGuide(memory)
        assertTrue(guide.isOffered)
        assertNull(guide.step("x", EditorSnapshot(), false))
        guide.start("x")
        assertEquals(GuideStep.PICK, guide.step("x", EditorSnapshot(), false))
        assertNull("another project", guide.step("y", EditorSnapshot(), false))
        val later = FirstVideoGuide(memory)
        assertEquals(GuideStep.TRIM, later.step("x", EditorSnapshot(clips = listOf(clip("a"))), false))
        later.end()
        assertFalse(FirstVideoGuide(memory).isOffered)
        assertNull(later.step("x", EditorSnapshot(), false))
        later.start("z")
        assertEquals("started again by hand", GuideStep.PICK, later.step("z", EditorSnapshot(), false))
        assertFalse(later.isOffered)
    }

    @Test
    fun `the hint follows what is on the screen`() {
        fun hint(step: GuideStep, vararg onScreen: String, place: GuidePlace = GuidePlace.EDITOR) = guideHint(step, place) { keys -> keys.firstOrNull { it in onScreen } }
        assertEquals("trim_start", hint(GuideStep.TRIM, "timeline", "trim_start").target)
        assertEquals("timeline", hint(GuideStep.TRIM, "timeline").target)
        assertEquals("tool_text", hint(GuideStep.WORDS, "tool_text", "tool_sound").target)
        assertEquals("tool_add_text", hint(GuideStep.WORDS, "tool_add_text", "tool_back").target)
        assertEquals("tool_back", hint(GuideStep.WORDS, "tool_back").target)
        assertNull("nothing is covered while typing", hint(GuideStep.WORDS, "panel_text").target)
        assertEquals(R.string.guide_music_use, hint(GuideStep.MUSIC, place = GuidePlace.MUSIC).text)
        assertEquals(R.string.guide_save_start, hint(GuideStep.SAVE, place = GuidePlace.SAVE).text)
        assertNull(hint(GuideStep.SAVE).target)
    }
}
