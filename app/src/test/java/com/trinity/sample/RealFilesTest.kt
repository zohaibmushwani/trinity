package com.trinity.sample

import android.graphics.Bitmap
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.domain.engine.Balance
import com.trinity.sample.domain.engine.SoundBalance
import com.trinity.sample.engine.MediaImages
import com.trinity.sample.engine.MixGroup
import com.trinity.sample.engine.PcmCache
import com.trinity.sample.engine.groupGain
import java.io.File
import kotlin.math.log10
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Files from outside, see SOURCES.md next to them. Skipped where they are not. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RealFilesTest {
    private val samples = File("/work/samples")

    private fun levels(file: File): List<Float> {
        val decoder = ProcessBuilder("ffmpeg", "-v", "error", "-i", file.path, "-ar", "48000", "-ac", "2", "-f", "s16le", "-").start()
        val meter = PcmCache.LevelMeter { }
        decoder.inputStream.use { it.copyTo(meter) }
        return meter.finish()
    }

    @Test
    fun `photos of every kind become still clips`() {
        assumeTrue(samples.exists())
        val sizes = mapOf(
            "ultraHDR.jpg" to (3072 to 4080), "london.jpg" to null, "tokyo.jpg" to (600 to 800), "white-1x1.jpg" to (1 to 1),
            "portrait_selfie_segmentation_expected_category_mask.jpg" to (820 to 1024), "business-person.png" to (958 to 1358)
        )
        for ((name, size) in sizes) {
            val path = File(samples, "photo/$name").path
            val clip = MediaUtils.photoClip(path, name) ?: throw AssertionError("$name cannot be read")
            size?.let { assertEquals(name, it, clip.width to clip.height) }
            val picture = MediaImages.load(path, 1080, 2_000_000) ?: throw AssertionError("$name cannot be drawn")
            assertEquals(name, Bitmap.Config.ARGB_8888, picture.config)
            assertEquals(name, clip.width / clip.height.toDouble(), picture.width / picture.height.toDouble(), 0.01)
            assertTrue("$name is ${picture.width} x ${picture.height}", maxOf(picture.width, picture.height) <= 1080)
        }
    }

    @Test
    fun `a quiet voice is clearly louder than the music when the voice leads`() {
        assumeTrue(samples.exists() && runCatching { ProcessBuilder("ffmpeg", "-version").start().waitFor() }.getOrNull() == 0)
        val voice = File(samples, "sound/198-209-0000.hq.ogg")
        val song = File(samples, "sound/Kevin_MacLeod_-_Vibe_Ace.hq.ogg")
        val project = EditorSnapshot(
            sounds = listOf(
                SoundItem(kind = SoundKind.VOICE, path = voice.path, sourceDurationMs = 13_910), SoundItem(kind = SoundKind.MUSIC, path = song.path, sourceDurationMs = 61_450)
            )
        )
        val measured = runBlocking { SoundBalance.measure(project) { levels(File(it)) } }
        println("measured $measured")
        assertTrue("the voice was recorded more quietly", measured.getValue(MixGroup.VOICE) < measured.getValue(MixGroup.MUSIC))
        fun ahead(balance: Balance) = SoundBalance.apply(project, balance, measured).let { p ->
            20 * log10(measured.getValue(MixGroup.VOICE) * p.groupGain(MixGroup.VOICE) / (measured.getValue(MixGroup.MUSIC) * p.groupGain(MixGroup.MUSIC)))
        }
        assertEquals(13f, ahead(Balance.VOICE), 1f)
        assertEquals(0f, ahead(Balance.EVEN), 0.5f)
        assertTrue(ahead(Balance.MUSIC) < -5f)
    }
}
