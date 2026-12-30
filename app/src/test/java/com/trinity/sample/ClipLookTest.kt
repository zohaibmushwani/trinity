package com.trinity.sample

import com.trinity.sample.data.model.ClipLook
import com.trinity.sample.data.model.ColorAdjustments
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.domain.engine.ClipLooks
import com.trinity.sample.engine.Scene
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClipLookTest {
    private val project = EditorSnapshot(
        clips = listOf("a", "b").map { MediaClip(id = it, path = "/$it", durationMs = 2000) },
        selectedFilterId = "warm", filterIntensity = 0.8f, adjustments = ColorAdjustments(contrast = 1.2f)
    )
    private val filters = listOf("warm", "cold").map { FilterPreset(it, it, it, "$it.png") }

    private fun lutAt(p: EditorSnapshot, ms: Double) = Scene(p, filters).at(ms).single().layer.look

    @Test
    fun `a filter for one clip leaves the others alone`() {
        val p = ClipLooks.setFilter(project, "b", "cold", 0.5f)
        assertEquals("warm.png", lutAt(p, 500.0).lutAsset)
        assertEquals("cold.png", lutAt(p, 2500.0).lutAsset)
        assertEquals(0.5f, lutAt(p, 2500.0).filterIntensity, 0f)
        // The colours it had with the whole video stay.
        assertEquals(1.2f, lutAt(p, 2500.0).contrast, 0f)
        assertEquals("warm", p.selectedFilterId)
    }

    @Test
    fun `a change for the whole video reaches every clip but keeps the rest of their looks`() {
        val own = ClipLooks.adjust(ClipLooks.setFilter(project, "b", "cold", 1f), "b") { it.copy(warmth = 0.3f) }
        val brighter = ClipLooks.adjust(own, null) { it.copy(brightness = 0.2f) }
        assertEquals(0.2f, brighter.adjustments.brightness, 0f)
        val b = brighter.clips[1].look!!
        assertEquals("cold" to ColorAdjustments(brightness = 0.2f, contrast = 1.2f, warmth = 0.3f), b.filterId to b.adjustments)
        val plain = ClipLooks.setFilter(brighter, null, FilterPreset.NONE, 1f)
        assertNull(lutAt(plain, 500.0).lutAsset)
        assertNull(lutAt(plain, 2500.0).lutAsset)
    }

    @Test
    fun `strength for the whole video does not touch the strength of another filter`() {
        val own = ClipLooks.setFilter(project, "b", "cold", 1f)
        val weak = ClipLooks.setIntensity(own, null, 0.2f)
        assertEquals(0.2f, weak.filterIntensity, 0f)
        assertEquals(1f, weak.clips[1].look!!.filterIntensity, 0f)
        assertEquals(1f, ClipLooks.setIntensity(own, "b", 9f).clips[1].look!!.filterIntensity, 0f)
    }

    @Test
    fun `a clip can go along with the whole video again`() {
        val own = ClipLooks.setFilter(project, "b", "cold", 1f)
        assertEquals(project, ClipLooks.follow(own, "b"))
        // Also by itself, once nothing is different any more.
        assertNull(ClipLooks.setFilter(own, null, "warm", 0.8f).clips[1].look)
    }

    @Test
    fun `an unknown clip changes nothing`() {
        assertEquals(project, ClipLooks.setFilter(project, "gone", "cold", 1f))
        assertEquals(ClipLook("warm", 0.8f, ColorAdjustments(contrast = 1.2f)), ClipLooks.of(project, "gone"))
    }
}
