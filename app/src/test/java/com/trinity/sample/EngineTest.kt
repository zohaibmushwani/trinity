package com.trinity.sample

import com.trinity.sample.data.model.CaptionItem
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.PipOverlayItem
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.data.model.TextOverlayItem
import com.trinity.sample.engine.ExportPlan
import com.trinity.sample.engine.Picture
import com.trinity.sample.engine.Resampler
import com.trinity.sample.engine.Scene
import com.trinity.sample.engine.SoundDelay
import com.trinity.sample.engine.Waveform
import com.trinity.sample.engine.mixClips
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class EngineTest {
    private fun clip(id: String, path: String, from: Long, to: Long, speed: Float = 1f) = MediaClip(
        id = id, path = path, displayName = id, durationMs = 20_000, trimStartMs = from, trimEndMs = to, speed = speed
    )

    private fun Scene.video(ms: Double) = at(ms).first().picture as Picture.Video

    @Test
    fun `the scene shows the right moment of the right clip`() {
        val scene = Scene(EditorSnapshot(clips = listOf(clip("a", "/a", 1000, 5000, 2f), clip("b", "/b", 500, 3500))), emptyList())
        assertEquals(5000L, scene.durationMs)
        assertEquals("/a" to 2_000_000L, scene.video(500.0).let { it.path to it.timeUs })
        assertEquals("/b" to 500_000L, scene.video(2000.0).let { it.path to it.timeUs })
        assertEquals("/b" to 3_499_000L, scene.video(99_999.0).let { it.path to it.timeUs })
    }

    @Test
    fun `parts of one take share a decoder and a jump gets the other one`() {
        val scene = Scene(
            EditorSnapshot(clips = listOf(clip("a", "/a", 0, 1000), clip("b", "/a", 1000, 2000), clip("c", "/a", 9000, 9900))), emptyList()
        )
        assertEquals(scene.video(500.0).decoder, scene.video(1500.0).decoder)
        assertNotEquals(scene.video(1500.0).decoder, scene.video(2500.0).decoder)
        assertEquals(listOf(9_000_000L), scene.upcoming(1500.0, 1000).map { it.timeUs })
    }

    @Test
    fun `turned text is drawn turned`() {
        val text = TextOverlayItem(text = "T", rotationDeg = 30f, startMs = 0, endMs = 2000)
        val scene = Scene(EditorSnapshot(clips = listOf(clip("a", "/a", 0, 9000)), textOverlays = listOf(text)), emptyList())
        assertEquals(30f, scene.at(500.0).last().layer.rotation, 0f)
    }

    @Test
    fun `text captions and overlays are part of the picture while they last`() {
        val scene = Scene(
            EditorSnapshot(
                clips = listOf(clip("a", "/a", 0, 9000)),
                textOverlays = listOf(TextOverlayItem(text = "T", startMs = 1000, endMs = 2000)),
                captions = listOf(CaptionItem(text = "C", startMs = 1500, endMs = 3000)),
                pipOverlays = listOf(PipOverlayItem(path = "/p", isVideo = true, startMs = 1200, endMs = 4000, trimStartMs = 700))
            ),
            emptyList()
        )
        assertEquals(1, scene.at(999.0).size)
        assertEquals(4, scene.at(1600.0).size)
        assertEquals(3, scene.at(2000.0).size)
        assertEquals(1_100_000L, (scene.at(1600.0)[1].picture as Picture.Video).timeUs)
    }

    @Test
    fun `every sound is mixed at its own place and volume`() {
        val mix = EditorSnapshot(
            clips = listOf(clip("a", "/a", 0, 2000, 2f), clip("b", "/b", 100, 1100).copy(isMuted = true), clip("c", "/c", 0, 900)),
            sounds = listOf(
                SoundItem(id = "m", kind = SoundKind.MUSIC, path = "/m", title = "", sourceDurationMs = 5000, volume = 0.5f),
                SoundItem(id = "v", kind = SoundKind.VOICE, path = "/v", title = "", sourceDurationMs = 1000, startMs = 700)
            ),
            musicVolume = 0.4f, originalVolume = 0.8f
        ).mixClips().associateBy { it.id }
        assertEquals(setOf("a", "c", "m", "v"), mix.keys)
        assertEquals(2000L, mix.getValue("c").startMs)
        assertEquals(0.2f, mix.getValue("m").gain, 0.001f)
        assertEquals(1f, mix.getValue("v").gain, 0.001f)
        assertEquals(700L, mix.getValue("v").startMs)
    }

    @Test
    fun `the saved size matches the chosen shape and quality`() {
        val portrait = ExportPlan.of(EditorSnapshot(clips = listOf(clip("a", "/a", 0, 1001))), 720, 30)
        assertEquals(720 to 1280, portrait.width to portrait.height)
        assertEquals(31L, portrait.videoFrames)
        assertEquals(48_048L, portrait.soundUntil(portrait.videoFrames - 1))
        assertEquals(1000.0, portrait.frameMs(30), 0.0)
    }

    @Test
    fun `resampling keeps pitch loudness and length in pieces of any size`() {
        for (rate in listOf(44_100, 22_050, 96_000, 48_000)) {
            val input = ShortArray(rate) { (sin(2 * PI * 440 * it / rate) * 10_000).toInt().toShort() }
            val resampler = Resampler(rate, 1)
            val out = mutableListOf<Short>()
            var at = 0
            var piece = 1
            while (at < input.size) {
                val n = minOf(piece, input.size - at)
                out += resampler.process(input.copyOfRange(at, at + n), n).toList()
                at += n
                piece = piece * 3 % 4099 + 1
            }
            out += resampler.finish().toList()
            assertEquals("length at $rate", 48_000.0, out.size / 2.0, 2.0)
            for (i in 200 until 47_800) {
                val wanted = sin(2 * PI * 440 * i / 48_000) * 10_000
                assertTrue("sample $i at $rate: ${out[i * 2]} is not $wanted", abs(out[i * 2] - wanted) < 60)
                assertEquals(out[i * 2], out[i * 2 + 1])
            }
        }
    }

    @Test
    fun `beats are found on the hits`() {
        val levels = List(200) { if (it % 10 == 3) 0.8f else if (it % 10 == 4) 0.4f else 0.05f }
        assertEquals(List(20) { it * 500L + 150 }, Waveform.findBeats(levels))
        assertTrue(Waveform.findBeats(List(200) { 0.5f }.toMutableList().also { it[0] = 0f }.map { 0.5f }).size <= 1)
    }

    @Test
    fun `a file delay in milliseconds becomes samples again`() {
        assertEquals(1024, SoundDelay.fileDelay(45158, 44100))
        assertEquals(1024, SoundDelay.fileDelay(49152, 48000))
        assertEquals(2112, SoundDelay.fileDelay(2112, 44100))
        assertEquals(0, SoundDelay.fileDelay(0, 48000))
    }

    @Test
    fun `a delayed noise is found where it is`() {
        val random = kotlin.random.Random(1)
        val signal = ShortArray(512) { random.nextInt(-9000, 9000).toShort() }
        val sound = ShortArray(4000) { i -> ((signal.getOrElse(i - 1300) { 0 }) * 0.7 + random.nextInt(-900, 900)).toInt().toShort() }
        assertEquals(1300, SoundDelay.find(signal, sound, 0, 3000))
        assertEquals(null, SoundDelay.find(signal, ShortArray(4000), 0, 3000))
    }
}
