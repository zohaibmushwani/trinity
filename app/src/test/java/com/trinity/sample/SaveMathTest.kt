package com.trinity.sample

import com.trinity.sample.data.model.AspectRatioPreset
import com.trinity.sample.data.model.CanvasConfig
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.ExportProfile
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.PlaceHint
import com.trinity.sample.data.model.Platform
import com.trinity.sample.data.model.VideoCodec
import com.trinity.sample.data.model.VideoResolutionPreset
import com.trinity.sample.data.repository.freeFile
import com.trinity.sample.engine.ExportPlan
import com.trinity.sample.engine.RateKeeper
import com.trinity.sample.engine.SavePart
import com.trinity.sample.engine.SizeEstimate
import com.trinity.sample.engine.SoundShift
import com.trinity.sample.engine.TimeLeft
import com.trinity.sample.ui.components.StripGrip
import com.trinity.sample.ui.components.gripAt
import com.trinity.sample.ui.components.moved
import com.trinity.sample.ui.viewmodel.SaveChoice
import com.trinity.sample.ui.viewmodel.allowed
import com.trinity.sample.ui.viewmodel.planOutputs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class SaveMathTest {
    private fun project(lengthMs: Long = 10_000L, shape: AspectRatioPreset = AspectRatioPreset.PORTRAIT_9_16) =
        EditorSnapshot(clips = listOf(MediaClip(id = "c", durationMs = lengthMs)), aspectRatio = shape, canvasConfig = CanvasConfig(shape))

    // Size

    @Test
    fun `the estimate is bit rate times time`() {
        // 8 Mbit and 192 kbit a second for 10 s are 10.24 MB, and a little for the tables of the file.
        val bytes = SizeEstimate.bytes(project(), ExportProfile(VideoResolutionPreset.FHD_1080P, 30, 8_000, audioBitRateKbps = 192))
        assertEquals(10_240_000.0, bytes.toDouble(), 30_000.0)
    }

    @Test
    fun `a part is as large as its share and nothing has no size`() {
        val profile = ExportProfile()
        val whole = SizeEstimate.bytes(project(), profile)
        assertEquals(whole / 4.0, SizeEstimate.bytes(project(), profile, SavePart(2_000, 4_500)).toDouble(), whole * 0.01)
        assertEquals(0L, SizeEstimate.bytes(EditorSnapshot(), profile))
    }

    @Test
    fun `stepping down needs fewer bits, and never more than a picture can use`() {
        val wish = ExportProfile(VideoResolutionPreset.FHD_1080P, 60, 12_000)
        assertEquals(12_000_000, SizeEstimate.videoBitRate(wish, ExportPlan.of(project(), 1080, 60)))
        assertEquals(8_000_000.0, SizeEstimate.videoBitRate(wish, ExportPlan.of(project(), 1080, 30)).toDouble(), 10.0)
        assertEquals(3_555_555.0, SizeEstimate.videoBitRate(wish, ExportPlan.of(project(), 720, 30)).toDouble(), 10.0)
        val absurd = ExportProfile(VideoResolutionPreset.SD_540P, 30, 100_000)
        assertTrue(SizeEstimate.videoBitRate(absurd, ExportPlan.of(project(), 540, 30)) < 6_000_000)
    }

    /** An encoder in variable mode: makes [appetite] times what it is asked for, with a large first picture. */
    private fun save(seconds: Int, bitRate: Int, isKept: Boolean = true, appetite: (Int) -> Double): Double {
        val keeper = RateKeeper(bitRate)
        var asked = bitRate
        var bytes = 0L
        for (frame in 0 until seconds * 30) {
            bytes += (asked / 8.0 / 30 * appetite(frame / 30) * if (frame % 30 == 0) 4.0 else 26.0 / 29).toLong()
            val next = keeper.next(bytes, (frame + 1) * 1_000_000L / 30)
            if (isKept && next != null) asked = next
        }
        return bytes * 8.0 / seconds / bitRate
    }

    @Test
    fun `encoders that drift are held within 15 percent`() {
        for (appetite in listOf(0.7, 1.0, 1.35)) {
            assertEquals("alone $appetite", appetite, save(12, 8_000_000, isKept = false) { appetite }, 0.03)
            assertEquals("held $appetite", 1.0, save(12, 8_000_000) { appetite }, 0.12)
            assertEquals("held long $appetite", 1.0, save(60, 5_000_000) { appetite }, 0.05)
        }
        for (appetite in listOf(1.2, 1.4, 1.6)) assertEquals("held short $appetite", 1.0, save(6, 5_000_000) { appetite }, 0.12)
        // Quiet and busy scenes take turns.
        assertEquals(1.0, save(40, 8_000_000) { if (it / 5 % 2 == 0) 0.6 else 1.4 }, 0.12)
    }

    @Test
    fun `it leaves a good encoder alone and never asks for something wild`() {
        val good = RateKeeper(8_000_000)
        for (s in 1..20) assertNull(good.next(1_000_000L * s, s * 1_000_000L))
        val still = RateKeeper(8_000_000)
        for (s in 1..60) still.next(0L, s * 1_000_000L)?.let { assertTrue(it in 3_200_000..14_400_000) }
        assertNull("not twice in a second", RateKeeper(8_000_000).next(9_000_000L, 500_000L))
    }

    @Test
    fun `space counts the copy for the gallery and the decoded sound`() {
        val alone = SizeEstimate.spaceNeeded(listOf(100_000_000L), false, 0L)
        assertEquals(110_000_000L + SizeEstimate.RESERVE, alone)
        assertEquals(110_000_000L, SizeEstimate.spaceNeeded(listOf(100_000_000L), true, 0L) - alone)
        assertEquals(192_000L * 60, SizeEstimate.spaceNeeded(listOf(100_000_000L), false, 60_000L) - alone)
    }

    // A part

    @Test
    fun `a part starts and ends exactly, in picture and sound`() {
        val plan = ExportPlan.of(project(), 720, 30, part = SavePart(1_500, 4_000))
        assertEquals(2_500L, plan.durationMs)
        assertEquals(75L, plan.videoFrames)
        assertEquals(1_500.0, plan.frameMs(0), 0.0)
        assertEquals(0L, plan.frameNs(0))
        assertEquals(3_966.7, plan.frameMs(74), 0.1)
        assertEquals(72_000L, plan.soundStart)
        assertEquals(120_000L, plan.soundFrames)
        assertEquals(120_000L, plan.soundUntil(74))
    }

    @Test
    fun `a part that is everything, too short or gone is no part`() {
        assertNull(SavePart(0, 10_000).within(10_000))
        assertNull(SavePart(9_800, 12_000).within(10_000))
        assertNull(SavePart(11_000, 12_000).within(10_000))
        assertEquals(SavePart(5_000, 10_000), SavePart(5_000, 12_000).within(10_000))
        assertEquals(10_000L, ExportPlan.of(project(), 720, 30, part = SavePart(20_000, 30_000)).durationMs)
    }

    @Test
    fun `handles stop at the ends and never cross`() {
        val part = SavePart(2_000, 5_000)
        assertEquals(SavePart(0, 5_000), part.moved(StripGrip.START, -900, 10_000))
        assertEquals(SavePart(4_500, 5_000), part.moved(StripGrip.START, 9_000, 10_000))
        assertEquals(SavePart(2_000, 2_500), part.moved(StripGrip.END, 0, 10_000))
        assertEquals(SavePart(2_000, 10_000), part.moved(StripGrip.END, 99_000, 10_000))
        // Shorter than the shortest part.
        assertEquals(SavePart(0, 300), SavePart(0, 300).moved(StripGrip.END, 100, 300))
        assertEquals(SavePart(0, 300), SavePart(0, 300).moved(StripGrip.START, 100, 300))
    }

    @Test
    fun `a finger takes the nearest handle, or the line`() {
        assertEquals(StripGrip.START, gripAt(95f, 100f, 300f, 40f))
        assertEquals(StripGrip.END, gripAt(330f, 100f, 300f, 40f))
        assertEquals(StripGrip.LINE, gripAt(200f, 100f, 300f, 40f))
        assertEquals(StripGrip.LINE, gripAt(100f, null, null, 40f))
        assertEquals(StripGrip.START, gripAt(90f, 100f, 100f, 40f))
        assertEquals(StripGrip.END, gripAt(110f, 100f, 100f, 40f))
    }

    // Sound in time

    @Test
    fun `sound lands exactly, whatever the encoder's delay`() {
        for (late in listOf(0, 1024, 1600, 2048, 2112)) for (firstAt in listOf(0, -1024, 512)) {
            val shift = SoundShift.of(late, firstAt)
            assertTrue(shift.silence in 0 until SoundShift.PACKET)
            // The real start is heard this much after the first packet, which must be whole packets.
            assertEquals("$late $firstAt", 0, (shift.earlier - firstAt).mod(SoundShift.PACKET))
            assertEquals(late + shift.silence, shift.earlier)
        }
        assertEquals(SoundShift(0, 1024), SoundShift.of(1024))
    }

    // Time left

    @Test
    fun `time left waits, then counts down without jumping, and ends with almost done`() {
        val clock = TimeLeft()
        var last = Int.MAX_VALUE
        var corrections = 0
        for (ms in 0L..100_000L step 200) {
            // A video that is sometimes a little slower.
            val progress = ms / 100_000f + 0.004f * kotlin.math.sin(ms / 3_000f)
            val left = clock.update(progress.coerceIn(0f, 1f).coerceAtLeast(0f), ms)
            if (ms < 4_000) assertNull(left)
            if (left == null) continue
            if (left > last) corrections++
            last = left
            if (left in 1..60) assertEquals(((100_000 - ms) / 1000).toDouble(), left.toDouble(), 12.0)
        }
        assertEquals(0, last)
        assertTrue("$corrections", corrections <= 1)
    }

    @Test
    fun `it is corrected when the rest is much slower, and starts over with another encoder`() {
        val clock = TimeLeft()
        for (ms in 0L..10_000L step 200) clock.update(ms / 20_000f, ms)
        var left: Int? = null
        for (ms in 10_200L..40_000L step 200) left = clock.update(0.5f + (ms - 10_000) / 300_000f, ms)
        assertNotNull(left)
        assertTrue("$left", left!! in 90..180)
        assertNull(clock.update(0f, 41_000))
    }

    @Test
    fun `standing still never divides by nothing`() {
        val clock = TimeLeft()
        for (ms in 0L..20_000L step 500) assertNull(clock.update(0f, ms))
    }

    // Places

    @Test
    fun `places say what does not fit`() {
        assertEquals(emptyList<PlaceHint>(), Platform.TIKTOK.hints(9f / 16, 30_000))
        assertEquals(listOf(PlaceHint.TOO_LONG), Platform.SHORTS.hints(9f / 16, 180_001))
        assertEquals(emptyList<PlaceHint>(), Platform.SHORTS.hints(9f / 16, 180_000))
        assertEquals(listOf(PlaceHint.NOT_A_SHORT), Platform.SHORTS.hints(16f / 9, 60_000))
        assertEquals(listOf(PlaceHint.LEAVES_BANDS), Platform.SHORTS.hints(1f, 60_000))
        assertEquals(listOf(PlaceHint.TOO_LONG, PlaceHint.LEAVES_BANDS), Platform.WHATSAPP.hints(16f / 9, 91_000))
        assertEquals(listOf(PlaceHint.LONG_FOR_REACH), Platform.REELS.hints(9f / 16, 200_000))
        assertEquals(listOf(PlaceHint.BECOMES_A_SHORT), Platform.YOUTUBE.hints(9f / 16, 60_000))
        assertEquals(listOf(PlaceHint.NEEDS_VERIFIED_ACCOUNT, PlaceHint.LEAVES_BANDS), Platform.YOUTUBE.hints(9f / 16, 16 * 60_000))
        assertEquals(emptyList<PlaceHint>(), Platform.GALLERY.hints(2f, 99_999_999))
    }

    @Test
    fun `the offered fixes really fix`() {
        for (place in Platform.entries) for (aspect in listOf(9f / 16, 1f, 16f / 9)) for (minutes in listOf(1, 2, 5, 30, 90)) {
            for (hint in place.hints(aspect, minutes * 60_000L)) {
                if (hint.isFixedByPart) assertFalse(hint in place.hints(aspect, place.goodLengthMs(hint)))
                if (hint.isFixedByShape) assertFalse(hint in place.hints(place.shape!!.ratio!!, minutes * 60_000L))
            }
        }
    }

    @Test
    fun `every place has settings a free user can use, and guides leave room`() {
        for (place in Platform.entries) {
            val profile = place.settings(ExportProfile(videoCodec = VideoCodec.HEVC))
            assertEquals(profile, profile.allowed(false))
            place.covered?.let { assertTrue(it.top + it.bottom < 0.5f && it.left + it.right < 0.4f) }
        }
    }

    // Free and Premium

    @Test
    fun `without Premium the best free quality takes over`() {
        val wish = ExportProfile(VideoResolutionPreset.UHD_2160P, 60, 60_000, videoCodec = VideoCodec.HEVC)
        assertEquals(wish, wish.allowed(true))
        val free = wish.allowed(false)
        assertEquals(VideoResolutionPreset.FHD_1080P, free.resolution)
        assertEquals(VideoCodec.H264, free.videoCodec)
        assertEquals(60, free.frameRate)
        assertEquals(12_000, free.videoBitRateKbps)
        val full = ExportProfile(VideoResolutionPreset.FHD_1080P, 60, 12_000)
        assertEquals(full, full.allowed(false))
    }

    @Test
    fun `several places share a file when they want the same`() {
        val choice = SaveChoice(listOf(Platform.TIKTOK, Platform.REELS, Platform.YOUTUBE), isSeveral = true)
        val files = planOutputs(project(), "Chai", ExportProfile(), choice, true) { it.name }
        assertEquals(listOf(listOf(Platform.TIKTOK, Platform.REELS), listOf(Platform.YOUTUBE)), files.map { it.places })
        assertEquals(AspectRatioPreset.LANDSCAPE_16_9, files[1].project.canvasConfig.aspectRatio)
        assertEquals("Chai - TIKTOK, REELS", files[0].title)
    }

    @Test
    fun `several places need Premium, but the video is still saved`() {
        val choice = SaveChoice(listOf(Platform.TIKTOK, Platform.YOUTUBE), isSeveral = true)
        val files = planOutputs(project(), "Chai", ExportProfile(), choice, false) { it.name }
        assertEquals(1, files.size)
        assertEquals("Chai", files.single().title)
        assertEquals(project(), files.single().project)
    }

    // Files

    @Test
    fun `a file never replaces another one`() {
        val dir = Files.createTempDirectory("save").toFile()
        try {
            val first = freeFile(dir, "Chai").apply { writeText("x") }
            val second = freeFile(dir, "Chai").apply { writeText("x") }
            assertTrue(first.name.endsWith(".mp4"))
            assertFalse(first == second)
            for (bad in listOf("a/b:c?", "", "..", "x".repeat(400))) {
                val file = freeFile(dir, bad)
                assertEquals(dir, file.parentFile)
                assertTrue(bad, runCatching { file.writeText("x") }.isSuccess)
            }
        } finally {
            dir.deleteRecursively()
        }
    }
}
