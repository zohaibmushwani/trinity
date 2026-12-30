package com.trinity.sample

import com.trinity.sample.data.model.AspectRatioPreset
import com.trinity.sample.data.model.CanvasConfig
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.ExportProfile
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.VideoCodec
import com.trinity.sample.data.model.VideoResolutionPreset
import com.trinity.sample.engine.EncoderChoice
import com.trinity.sample.engine.EncoderInfo
import com.trinity.sample.engine.EncoderTry
import com.trinity.sample.engine.ExportPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EncoderChoiceTest {
    private fun project(shape: AspectRatioPreset = AspectRatioPreset.PORTRAIT_9_16) =
        EditorSnapshot(clips = listOf(MediaClip(id = "c", durationMs = 4_000L)), canvasConfig = CanvasConfig(shape))

    private fun encoder(
        name: String, codec: VideoCodec = VideoCodec.H264, step: Int = 2, wide: Int = 1920, high: Int = 1920, bitRates: IntRange = 1..100_000_000
    ) = EncoderInfo(name, codec, step, bitRates, true) { w, h -> w <= wide && h <= high && w % step == 0 && h % step == 0 }

    private fun tries(profile: ExportProfile, vararg encoders: EncoderInfo, shape: AspectRatioPreset = AspectRatioPreset.PORTRAIT_9_16) =
        EncoderChoice.tries(profile, encoders.toList()) { side, fps, step -> ExportPlan.of(project(shape), side, fps, step) }

    private fun EncoderTry.words() = "${encoder.name} ${shortSide}p${plan.fps}${if (isTurned) " turned" else ""}"

    @Test
    fun `an ordinary phone saves what was asked first`() {
        val first = tries(ExportProfile(VideoResolutionPreset.FHD_1080P, 60, 12_000), encoder("good")).first()
        assertEquals("good 1080p60", first.words())
        assertEquals(1080, first.plan.width)
        assertEquals(1920, first.plan.height)
        assertEquals(12_000_000, first.bitRate)
    }

    @Test
    fun `an encoder 1088 high is still asked for tall 720p, upright and then lying down, before anything smaller`() {
        // As on the Android 9 phone that said "This phone cannot save 720p".
        val ways = tries(ExportProfile(VideoResolutionPreset.HD_720P, 30, 5_000), encoder("old", high = 1088)).map { it.words() }
        assertEquals(listOf("old 720p30", "old 720p30 turned", "old 540p30"), ways.take(3))
    }

    @Test
    fun `an encoder that lists the size goes before one that does not`() {
        val ways = tries(ExportProfile(VideoResolutionPreset.HD_720P, 30, 5_000), encoder("small", wide = 640, high = 640), encoder("old", high = 1088), encoder("good"))
        assertEquals(listOf("good 720p30", "old 720p30", "small 720p30"), ways.take(3).map { it.words() })
    }

    @Test
    fun `wide videos are never turned`() {
        assertTrue(tries(ExportProfile(), encoder("good"), shape = AspectRatioPreset.LANDSCAPE_16_9).none { it.isTurned })
    }

    @Test
    fun `it steps down in a fixed order - codec, frames, size`() {
        val ways = tries(
            ExportProfile(VideoResolutionPreset.UHD_2160P, 60, 60_000, videoCodec = VideoCodec.HEVC),
            encoder("avc", wide = 4096, high = 4096), encoder("hevc", VideoCodec.HEVC, wide = 4096, high = 4096)
        ).filter { !it.isTurned }.map { it.words() }
        assertEquals(listOf("hevc 2160p60", "avc 2160p60", "avc 2160p30", "avc 1080p30", "avc 720p30", "avc 540p30", "avc 360p30"), ways)
    }

    @Test
    fun `without a HEVC encoder H264 is used at the same size`() {
        assertEquals("avc 720p30", tries(ExportProfile(videoCodec = VideoCodec.HEVC), encoder("avc")).first().words())
    }

    @Test
    fun `sizes fit the steps of the encoder, also for odd shapes`() {
        tries(ExportProfile(), encoder("blocks", step = 16), shape = AspectRatioPreset.FEED_4_5).forEach {
            assertEquals(0, it.plan.width % 16)
            assertEquals(0, it.plan.height % 16)
        }
    }

    @Test
    fun `the bit rate stays in the range of the encoder and falls with the size`() {
        assertEquals(2_000_000, tries(ExportProfile(), encoder("weak", bitRates = 1..2_000_000)).first().bitRate)
        val ways = tries(ExportProfile(), encoder("good")).filter { !it.isTurned }
        assertTrue(ways.zipWithNext().all { (a, b) -> b.bitRate < a.bitRate })
    }

    @Test
    fun `no encoders means no ways`() = assertTrue(tries(ExportProfile()).isEmpty())

    @Test
    fun `4K is offered only where an encoder lists it, in either direction`() {
        val tall = ExportPlan.of(project(), 2160, 30)
        assertFalse(EncoderChoice.canSave(listOf(encoder("hd")), VideoCodec.H264, tall))
        assertTrue(EncoderChoice.canSave(listOf(encoder("lying", wide = 4096, high = 2176)), VideoCodec.H264, tall))
        assertFalse(EncoderChoice.canSave(listOf(encoder("avc", wide = 4096, high = 4096)), VideoCodec.HEVC, tall))
    }
}
