package com.trinity.sample

import com.trinity.sample.data.model.ColorAdjustments
import com.trinity.sample.data.model.ClipLook
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.SpeedCurvePreset
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.Reversal
import com.trinity.sample.domain.engine.ReversePlan
import com.trinity.sample.domain.engine.ReversedSound
import com.trinity.sample.domain.engine.TimelineEditor
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ReversalTest {
    private val clip = MediaClip(
        id = "c", path = "/v.mp4", displayName = "c", durationMs = 10_000, trimStartMs = 2000, trimEndMs = 8000, speed = 2f,
        volume = 0.4f, look = ClipLook("moka", 0.5f, ColorAdjustments(fade = 0.2f))
    )

    // --- The clip ---

    @Test
    fun `a turned clip keeps its length, speed and look, and goes back to what it was`() {
        val turned = Reversal.turned(clip, "/r.mp4")
        assertEquals("/r.mp4", turned.path)
        assertEquals("/v.mp4", turned.reversedFrom)
        assertEquals(clip.effectiveDurationMs, turned.effectiveDurationMs)
        assertEquals(listOf(clip.speed, clip.volume, clip.look), listOf(turned.speed, turned.volume, turned.look))
        assertEquals(clip, Reversal.back(turned))
    }

    @Test
    fun `after a cut each half goes back to its own part`() {
        val turned = EditorSnapshot(clips = listOf(Reversal.turned(clip, "/r.mp4")))
        // One second of the timeline is two seconds of the file.
        val cut = TimelineEditor.split(turned, ItemRef(ItemKind.CLIP, "c"), 1000, "d")
        val (first, second) = cut.clips.map(Reversal::back)
        assertEquals(6000L to 8000L, first.trimStartMs to first.trimEndMs)
        assertEquals(2000L to 6000L, second.trimStartMs to second.trimEndMs)
        assertEquals(10_000L, second.durationMs)
    }

    @Test
    fun `a clip with a speed curve and one that was never turned`() {
        val curved = clip.copy(speedCurve = SpeedCurvePreset.HERO)
        assertEquals(curved.effectiveDurationMs, Reversal.turned(curved, "/r.mp4").effectiveDurationMs)
        assertSame(clip, Reversal.back(clip))
    }

    // --- The order of the pictures ---

    private fun every(ms: Int, count: Int) = List(count) { it * ms * 1000L }
    private fun plan(times: List<Long>, keys: Set<Long> = setOf(0L), fromMs: Long, untilMs: Long, atOnce: Int = 8) =
        ReversePlan.of(times, keys, fromMs * 1000, untilMs * 1000, atOnce)

    @Test
    fun `the last picture comes first and every picture lasts as long as before`() {
        // 40, 40, 100 and 20 ms long.
        val plan = plan(listOf(0L, 40_000, 80_000, 180_000), fromMs = 0, untilMs = 200)
        assertEquals(listOf(180_000L to 0L, 80_000L to 20_000L, 40_000L to 120_000L, 0L to 160_000L), plan.pieces.flatten().map { it.sourceUs to it.atUs })
    }

    @Test
    fun `only the part that plays is turned, with the picture that was on screen at its start`() {
        val pictures = plan(every(40, 100), fromMs = 1010, untilMs = 2010).pieces.flatten()
        assertEquals(2_000_000L, pictures.first().sourceUs)
        assertEquals(1_000_000L, pictures.last().sourceUs)
        assertEquals(0L, pictures.first().atUs)
        assertEquals(26, pictures.size)
        assertTrue(pictures.zipWithNext().all { (a, b) -> a.atUs < b.atUs && a.sourceUs > b.sourceUs })
        assertTrue(pictures.all { it.atUs in 0 until 1_000_000 })
    }

    @Test
    fun `pieces fit in memory and start at key pictures`() {
        val keys = every(400, 10).toSet()
        val plan = plan(every(40, 100), keys, 0, 4000, atOnce = 12)
        assertEquals(100, plan.count)
        assertTrue(plan.pieces.all { it.size <= 12 })
        assertTrue(plan.pieces.all { piece -> piece.last().sourceUs in keys })
        // Only one key picture for all: it has to be read again for every piece.
        assertEquals(listOf(12, 12, 6), plan(every(40, 30), fromMs = 0, untilMs = 1200, atOnce = 12).pieces.map { it.size })
    }

    @Test
    fun `pictures in the order of decoding, twice, or far too many are put right`() {
        val mixed = plan(listOf(0L, 120_000, 40_000, 80_000, 80_000), fromMs = 0, untilMs = 160)
        assertEquals(listOf(120_000L, 80_000L, 40_000L, 0L), mixed.pieces.flatten().map { it.sourceUs })
        val slowMotion = plan(List(480) { it * 1_000_000L / 240 }, fromMs = 0, untilMs = 2000)
        assertTrue(slowMotion.count in 100..124)
    }

    @Test
    fun `no pictures, an empty part and a part after the last picture`() {
        assertEquals(0, plan(emptyList(), fromMs = 0, untilMs = 100).count)
        assertEquals(0, plan(every(40, 5), fromMs = 100, untilMs = 100).count)
        assertEquals(listOf(160_000L to 0L), plan(every(40, 5), fromMs = 500, untilMs = 700).pieces.flatten().map { it.sourceUs to it.atUs })
        // A file whose first picture comes late.
        assertEquals(listOf(90_000L to 0L, 50_000L to 10_000L), plan(listOf(50_000L, 90_000L), fromMs = 0, untilMs = 100).pieces.flatten().map { it.sourceUs to it.atUs })
    }

    @Test
    fun `memory decides how many pictures are kept`() {
        val gb = 1L shl 30
        assertEquals(12, ReversePlan.atOnce(1920, 1080, gb))
        assertTrue(ReversePlan.atOnce(3840, 2160, 8 * gb) in 8..12)
        assertEquals(60, ReversePlan.atOnce(320, 240, gb))
        assertEquals(2, ReversePlan.atOnce(16_000, 9_000, gb))
    }

    // --- Sound ---

    @Test
    fun `sound is read from its end, block by block, and left stays left`() {
        // Frame n is (n, -n). The part is 100 to 110.
        val sound = ReversedSound(100, 10, 2)
        val out = mutableListOf<Short>()
        var at = 0L
        for (count in listOf(4, 4, 2)) {
            val start = sound.sourceOf(at, count)
            val block = ShortArray(count * 2) { i -> (start + i / 2).toInt().let { if (i % 2 == 0) it else -it }.toShort() }
            sound.turn(block)
            out += block.toList()
            at += count
        }
        assertEquals((109 downTo 100).flatMap { listOf(it.toShort(), (-it).toShort()) }, out)
    }

    @Test
    fun `odd, single and empty blocks`() {
        val sound = ReversedSound(0, 3, 2)
        assertArrayEquals(shortArrayOf(5, 6, 3, 4, 1, 2), shortArrayOf(1, 2, 3, 4, 5, 6).also(sound::turn))
        assertArrayEquals(shortArrayOf(1, 2), shortArrayOf(1, 2).also(sound::turn))
        assertArrayEquals(shortArrayOf(), shortArrayOf().also(sound::turn))
    }
}
