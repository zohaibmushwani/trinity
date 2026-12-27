package com.trinity.sample

import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.KeyframeItem
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.PipOverlayItem
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.data.model.SpeedCurvePreset
import com.trinity.sample.data.model.TextOverlayItem
import com.trinity.sample.domain.engine.ClipTimeMap
import com.trinity.sample.domain.engine.EditHistory
import com.trinity.sample.domain.engine.InterpolationEngine
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.ItemSpan
import com.trinity.sample.domain.engine.TimelineEditor
import com.trinity.sample.domain.engine.TrimEdge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineEditorTest {
    private fun clip(id: String, ms: Long, speed: Float = 1f) =
        MediaClip(id = id, path = "/v/$id.mp4", displayName = id, durationMs = ms, speed = speed)

    private fun sound(id: String, start: Long, from: Long = 0, to: Long = 4000, source: Long = 10_000) = SoundItem(
        id = id, kind = SoundKind.MUSIC, path = "/a/$id.m4a", title = id,
        sourceDurationMs = source, startMs = start, trimStartMs = from, trimEndMs = to
    )

    private val project = EditorSnapshot(
        clips = listOf(clip("a", 4000), clip("b", 6000)),
        textOverlays = listOf(TextOverlayItem(id = "t", text = "Hi", startMs = 1000, endMs = 3000)),
        pipOverlays = listOf(
            PipOverlayItem(id = "p", path = "/v/p.mp4", displayName = "p", isVideo = true, startMs = 2000, endMs = 5000, sourceDurationMs = 8000, trimStartMs = 1000)
        ),
        sounds = listOf(sound("m", 0, from = 1000, to = 5000), sound("n", 3000))
    )
    private val clipA = ItemRef(ItemKind.CLIP, "a")
    private val clipB = ItemRef(ItemKind.CLIP, "b")
    private val text = ItemRef(ItemKind.TEXT, "t")
    private val overlay = ItemRef(ItemKind.VIDEO_OVERLAY, "p")
    private val music = ItemRef(ItemKind.SOUND, "m")

    private fun EditorSnapshot.at(ref: ItemRef) = TimelineEditor.span(this, ref)!!.let { it.startMs to it.endMs }

    @Test
    fun `trimming a clip closes the gap after it`() {
        val p = TimelineEditor.trim(project, clipA, TrimEdge.END, -1500)
        assertEquals(0L to 2500L, p.at(clipA))
        assertEquals(2500L to 8500L, p.at(clipB))
    }

    @Test
    fun `a clip cannot be trimmed past its source or below the shortest length`() {
        assertEquals(4000L, TimelineEditor.trim(project, clipA, TrimEdge.END, 9000).clips[0].effectiveDurationMs)
        assertEquals(300L, TimelineEditor.trim(project, clipA, TrimEdge.END, -9000).clips[0].effectiveDurationMs)
        assertEquals(300L, TimelineEditor.trim(project, clipA, TrimEdge.START, 9000).clips[0].effectiveDurationMs)
        assertEquals(0L, TimelineEditor.trim(project, clipA, TrimEdge.START, -9000).clips[0].trimStartMs)
    }

    @Test
    fun `trimming a fast clip follows the finger in timeline time`() {
        val p = TimelineEditor.trim(EditorSnapshot(clips = listOf(clip("a", 8000, speed = 2f))), clipA, TrimEdge.END, -1000)
        assertEquals(3000L, p.clips[0].effectiveDurationMs)
        assertEquals(6000L, p.clips[0].trimEndMs)
    }

    @Test
    fun `trimming the start of a sound keeps the rest in sync`() {
        val m = TimelineEditor.trim(project, music, TrimEdge.START, 700).sounds[0]
        assertEquals(700L, m.startMs)
        assertEquals(1700L, m.trimStartMs)
        assertEquals(4000L, m.endMs)
    }

    @Test
    fun `sounds and video overlays stop at the ends of their source`() {
        val sound = TimelineEditor.trim(project, ItemRef(ItemKind.SOUND, "n"), TrimEdge.END, 99_000).sounds[1]
        assertEquals(10_000L, sound.trimEndMs)
        val end = TimelineEditor.trim(project, overlay, TrimEdge.END, 99_000)
        assertEquals(2000L to 9000L, end.at(overlay))
        val start = TimelineEditor.trim(project, overlay, TrimEdge.START, -99_000)
        assertEquals(1000L to 5000L, start.at(overlay))
        assertEquals(0L, start.pipOverlays[0].trimStartMs)
    }

    @Test
    fun `moving keeps the length and stays inside the project`() {
        assertEquals(5000L to 7000L, TimelineEditor.move(project, text, 5000).at(text))
        assertEquals(0L to 2000L, TimelineEditor.move(project, text, -900).at(text))
        assertEquals(9700L to 11_700L, TimelineEditor.move(project, text, 50_000).at(text))
        assertEquals(1000L, TimelineEditor.move(project, music, 2000).sounds[0].trimStartMs)
    }

    @Test
    fun `reorder moves a clip and keeps it selected`() {
        val p = TimelineEditor.reorder(project, "a", 1)
        assertEquals(listOf("b", "a"), p.clips.map { it.id })
        assertEquals(1, p.selectedClipIndex)
        assertSame(project, TimelineEditor.reorder(project, "a", 0))
        assertSame(project, TimelineEditor.reorder(project, "missing", 1))
    }

    @Test
    fun `split keeps the total length and joins without a gap`() {
        for (ref in listOf(clipA, text, overlay, music)) {
            val (start, end) = project.at(ref)
            val p = TimelineEditor.split(project, ref, start + 800, "new")
            assertEquals("$ref", start to start + 800, p.at(ref))
            assertEquals("$ref", start + 800 to end, p.at(ItemRef(ref.kind, "new")))
        }
        assertEquals(1800L, TimelineEditor.split(project, music, 800, "new").sounds.last().trimStartMs)
        assertEquals(1800L, TimelineEditor.split(project, overlay, 2800, "new").pipOverlays.last().trimStartMs)
    }

    @Test
    fun `split close to an edge changes nothing`() {
        assertSame(project, TimelineEditor.split(project, clipA, 200))
        assertSame(project, TimelineEditor.split(project, clipA, 3900))
        assertSame(project, TimelineEditor.split(project, text, 9000))
    }

    @Test
    fun `split leaves a fade only on its own end`() {
        val faded = project.copy(sounds = listOf(sound("m", 0).copy(fadeInMs = 500, fadeOutMs = 600)))
        val (left, right) = TimelineEditor.split(faded, music, 2000, "new").sounds
        assertEquals(500L to 0L, left.fadeInMs to left.fadeOutMs)
        assertEquals(0L to 600L, right.fadeInMs to right.fadeOutMs)
    }

    @Test
    fun `splitting a speed curve plays the same pictures at the same times`() {
        SpeedCurvePreset.entries.filter { it != SpeedCurvePreset.NONE }.forEach { curve ->
            val whole = clip("a", 8000).copy(speedCurve = curve)
            val before = EditorSnapshot(clips = listOf(whole))
            val total = whole.effectiveDurationMs
            val at = total / 3
            val (left, right) = TimelineEditor.split(before, clipA, at, "new").clips
            assertEquals(curve.name, at.toDouble(), left.effectiveDurationMs.toDouble(), 3.0)
            assertEquals(curve.name, total.toDouble(), (left.effectiveDurationMs + right.effectiveDurationMs).toDouble(), 3.0)
            val map = ClipTimeMap.of(whole)
            val rightMap = ClipTimeMap.of(right)
            for (t in at until total step 97) {
                val expected = map.toSourceMs(t.toDouble())
                val actual = right.trimStartMs + rightMap.toSourceMs((t - at).toDouble())
                assertEquals("${curve.name} at $t", expected, actual, 6.0)
            }
        }
    }

    @Test
    fun `clip time map goes there and back`() {
        SpeedCurvePreset.entries.forEach { curve ->
            val map = ClipTimeMap.of(clip("a", 5000).copy(speedCurve = curve))
            for (t in 0..map.timelineMs.toInt() step 61) {
                assertEquals(t.toDouble(), map.toTimelineMs(map.toSourceMs(t.toDouble())), 0.01)
            }
        }
    }

    @Test
    fun `splitting an animated clip keeps the look at the cut`() {
        val animated = clip("a", 4000).copy(
            keyframes = listOf(KeyframeItem(timeOffsetMs = 0, scale = 1f), KeyframeItem(timeOffsetMs = 4000, scale = 2f))
        )
        val before = InterpolationEngine.evaluateKeyframes(animated.keyframes, 1000).scale
        val (left, right) = TimelineEditor.split(EditorSnapshot(clips = listOf(animated)), clipA, 1000, "new").clips
        assertEquals(before, InterpolationEngine.evaluateKeyframes(left.keyframes, 1000).scale, 0.001f)
        assertEquals(before, InterpolationEngine.evaluateKeyframes(right.keyframes, 0).scale, 0.001f)
        assertEquals(2f, InterpolationEngine.evaluateKeyframes(right.keyframes, 3000).scale, 0.001f)
    }

    @Test
    fun `duplicate puts the copy after the original`() {
        val clips = TimelineEditor.duplicate(project, clipA, "copy")
        assertEquals(listOf("a", "copy", "b"), clips.clips.map { it.id })
        assertEquals(3000L to 5000L, TimelineEditor.duplicate(project, text, "copy").at(ItemRef(ItemKind.TEXT, "copy")))
    }

    @Test
    fun `delete removes only the chosen item`() {
        for (ref in TimelineEditor.spans(project).map { it.ref }) {
            val left = TimelineEditor.spans(TimelineEditor.delete(project, ref)).map { it.ref }
            assertEquals(TimelineEditor.spans(project).map { it.ref } - ref, left)
        }
    }

    @Test
    fun `overlapping items go to separate rows and rows are reused`() {
        fun span(id: String, s: Long, e: Long) = ItemSpan(ItemRef(ItemKind.SOUND, id), s, e)
        val rows = TimelineEditor.assignRows(listOf(span("1", 0, 4000), span("2", 3000, 7000), span("3", 4000, 5000)))
        assertEquals(listOf(0, 1, 0), listOf("1", "2", "3").map { rows[ItemRef(ItemKind.SOUND, it)] })
    }

    @Test
    fun `snapping finds edges playhead and beats but not the item itself`() {
        val p = project.copy(beatMarkersMs = listOf(3333))
        val points = TimelineEditor.snapPoints(p, playheadMs = 1234, moving = text)
        assertTrue(points.containsAll(listOf(0L, 1234L, 3333L, 4000L, 10_000L, 2000L)))
        assertFalse(1000L in points)
        assertEquals(-20L, TimelineEditor.snapShift(listOf(4020), points, 60))
        assertEquals(13L, TimelineEditor.snapShift(listOf(2500, 3320), points, 60))
        assertNull(TimelineEditor.snapShift(listOf(2600), points, 60))
    }

    @Test
    fun `one drag is one undo step`() {
        val history = EditHistory<Int>()
        var state = 0
        repeat(20) {
            history.recordGesture("trim", state)
            state++
        }
        history.endGesture()
        history.recordGesture("trim", state)
        state++
        state = history.undo(state)!!
        assertEquals(20, state)
        state = history.undo(state)!!
        assertEquals(0, state)
        assertFalse(history.canUndo)
        assertEquals(20, history.redo(state))
    }

    @Test
    fun theClipOnScreenIsFoundByTime() {
        val p = EditorSnapshot(clips = listOf(clip("a", 4000), clip("b", 6000)))
        assertEquals("a", TimelineEditor.clipAt(p, 0)?.id)
        assertEquals("a", TimelineEditor.clipAt(p, 3999)?.id)
        assertEquals("b", TimelineEditor.clipAt(p, 4000)?.id)
        assertEquals("b", TimelineEditor.clipAt(p, 99_000)?.id)
        assertNull(TimelineEditor.clipAt(EditorSnapshot(), 0))
    }
}
