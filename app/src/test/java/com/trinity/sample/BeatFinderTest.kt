package com.trinity.sample

import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.SpeedPoint
import com.trinity.sample.domain.engine.SoundPlacing
import com.trinity.sample.engine.BeatFinder
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class BeatFinderTest {
    /** Drums at a pace, from [fromS] on: a low drum on each beat, a hiss half way between, and noise all the time. */
    private fun drums(beatS: Double, seconds: Int, fromS: Double = 0.0, loud: Double = 0.5): ByteArray {
        val random = Random(4)
        val hiss = DoubleArray(48_000) { random.nextDouble(-1.0, 1.0) }
        return pcm(seconds) { i ->
            val t = i / 48_000.0 - fromS
            if (t < 0) return@pcm 0.0
            val low = t % beatS
            val high = (t + beatS / 2) % beatS
            loud * (sin(2 * PI * 90 * low) * exp(-low * 18) + 0.1 * hiss[i % 48_000] * exp(-high * 60) + 0.02 * hiss[(i * 7) % 48_000])
        }
    }

    private fun pcm(seconds: Int, sample: (Int) -> Double): ByteArray {
        val data = ByteBuffer.allocate(seconds * 48_000 * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until seconds * 48_000) {
            val value = (sample(i) * 32_000).toInt().toShort()
            data.putShort(value).putShort(value)
        }
        return data.array()
    }

    private fun check(beats: List<Long>, beatMs: Double, fromMs: Double, untilMs: Double) {
        for (beat in beats) {
            val off = (beat - fromMs + beatMs / 2).mod(beatMs) - beatMs / 2
            assertTrue("a beat at $beat is $off ms away from the drum", abs(off) <= 25)
        }
        val wanted = (untilMs - fromMs) / beatMs
        assertTrue("${beats.size} beats instead of $wanted", abs(beats.size - wanted) <= 2)
        assertEquals("each beat once", beats.size, beats.distinct().size)
    }

    @Test
    fun `every drum of a steady song is a beat`() {
        for (perMinute in listOf(80, 97, 120, 140, 160)) {
            val beatMs = 60_000.0 / perMinute
            check(BeatFinder.find(drums(beatMs / 1000, 20).inputStream()), beatMs, 0.0, 20_000.0)
        }
    }

    @Test
    fun `a quiet song and one that starts late have their beats at the right place`() {
        check(BeatFinder.find(drums(0.5, 20, loud = 0.02).inputStream()), 500.0, 0.0, 20_000.0)
        check(BeatFinder.find(drums(0.6, 20, fromS = 5.2).inputStream()), 600.0, 5_200.0, 20_000.0)
    }

    @Test
    fun `sound without a beat has none`() {
        val random = Random(2)
        assertEquals(emptyList<Long>(), BeatFinder.find(ByteArray(0).inputStream()))
        assertEquals(emptyList<Long>(), BeatFinder.find(ByteArray(48_000 * 4 * 10).inputStream()))
        assertEquals(emptyList<Long>(), BeatFinder.find(pcm(20) { random.nextDouble(-0.5, 0.5) }.inputStream()))
        assertEquals(emptyList<Long>(), BeatFinder.find(pcm(20) { 0.5 * sin(2 * PI * 440 * it / 48_000) }.inputStream()))
        assertEquals("too short to say", emptyList<Long>(), BeatFinder.find(drums(0.5, 1).inputStream()))
    }

    @Test
    fun `beats follow the part and the speed of the song`() {
        val beats = listOf(0L, 500L, 1_000L, 1_500L, 2_000L, 2_500L)
        val song = SoundItem(sourceDurationMs = 3_000, startMs = 4_000, trimStartMs = 600, trimEndMs = 2_500)
        assertEquals(listOf(4_400L, 4_900L, 5_400L), SoundPlacing.heardAt(song, beats))
        val fast = song.copy(speedPoints = listOf(SpeedPoint(0f, 2f), SpeedPoint(1f, 2f)), speedToMs = 3_000)
        assertEquals(listOf(4_200L, 4_450L, 4_700L), SoundPlacing.heardAt(fast, beats))
    }

    /** Beats a minute as librosa finds them, or as the song was made. */
    @Test
    fun `real songs`() {
        val samples = File("/work/samples/sound")
        val own = File("src/main/assets/sounds")
        assumeTrue(samples.exists() && runCatching { ProcessBuilder("ffmpeg", "-version").start().waitFor() }.getOrNull() == 0)
        val songs = mapOf(
            File(samples, "Kevin_MacLeod_-_Vibe_Ace.hq.ogg") to 129.2, File(own, "upbeat.ogg") to 120.0, File(own, "acoustic.ogg") to 100.0,
            File(own, "cinematic.ogg") to 80.0, File(own, "lofi.ogg") to 75.0, File(own, "ambient.ogg") to null,
            File(samples, "198-209-0000.hq.ogg") to null, File(samples, "3436-172162-0000.hq.ogg") to null,
            File(samples, "456440__inspectorj__bird-whistling-robin-single-13.hq.ogg") to null
        )
        val out = File("build/reports/real_sounds").apply { mkdirs() }
        for ((song, perMinute) in songs) {
            val decoder = ProcessBuilder("ffmpeg", "-v", "error", "-i", song.path, "-ar", "48000", "-ac", "2", "-f", "s16le", "-").start()
            val start = System.nanoTime()
            val beats = decoder.inputStream.buffered(1 shl 16).use { BeatFinder.find(it) }
            println("${song.name}: ${beats.size} beats in ${(System.nanoTime() - start) / 1_000_000} ms")
            File(out, "${song.name}.beats").writeText(beats.joinToString("\n"))
            if (perMinute == null) assertEquals(song.name, emptyList<Long>(), beats)
            else assertEquals(song.name, perMinute, 60_000.0 * (beats.size - 1) / (beats.last() - beats.first()), 1.5)
        }
    }
}
