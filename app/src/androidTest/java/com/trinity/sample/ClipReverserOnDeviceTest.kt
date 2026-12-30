package com.trinity.sample

import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.opengl.GLES20
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.engine.ClipReverser
import com.trinity.sample.engine.CodedSound
import com.trinity.sample.engine.EglCore
import com.trinity.sample.engine.PcmCache
import com.trinity.sample.engine.PictureEncoder
import com.trinity.sample.engine.SmallMp4
import com.trinity.sample.engine.SoundMixer
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Turns a small video around on a phone or emulator. The video is made here: red, green, blue and
 * yellow for half a second each, with a white bar at the top, silent at first and then with a tone.
 */
@RunWith(AndroidJUnit4::class)
class ClipReverserOnDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val pcmCache = PcmCache(context)
    private val reverser = ClipReverser(context, pcmCache)
    private val source = File(context.cacheDir, "reverse_source.mp4")
    private val colours = listOf(Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW)
    private lateinit var clip: MediaClip
    private val made = mutableSetOf<File>()

    @Before
    fun makeVideo() = runBlocking {
        val sound = CodedSound.of(2000L * SoundMixer.FRAMES_PER_MS) { at, count ->
            ShortArray(count * SoundMixer.CHANNELS) { i ->
                val frame = at + i / SoundMixer.CHANNELS
                if (frame < 1000L * SoundMixer.FRAMES_PER_MS) 0 else (sin(frame * 0.0576) * 12_000).toInt().toShort()
            }
        }
        val encoder = PictureEncoder.create(320, 480, FPS, 2_000_000)
        val input = encoder.codec.createInputSurface()
        encoder.codec.start()
        val egl = EglCore().apply { setWindow(input) }
        SmallMp4(source, sound).use { file ->
            for (frame in 0 until 2 * FPS) {
                GLES20.glDisable(GLES20.GL_SCISSOR_TEST)
                fill(colours[frame * 2 / FPS])
                GLES20.glEnable(GLES20.GL_SCISSOR_TEST)
                GLES20.glScissor(0, encoder.height * 3 / 4, encoder.width, encoder.height)
                fill(Color.WHITE)
                egl.swap(frame * 1_000_000_000L / FPS)
                file.drain(encoder.codec, untilEnd = false)
            }
            encoder.codec.signalEndOfInputStream()
            file.drain(encoder.codec, untilEnd = true)
            file.finish()
        }
        egl.close()
        encoder.codec.release()
        clip = MediaUtils.inspectVideoFile(source.path, "colours", isFromCamera = false)!!.copy(durationMs = 2000, trimEndMs = 2000)
    }

    private fun fill(colour: Int) {
        GLES20.glClearColor(Color.red(colour) / 255f, Color.green(colour) / 255f, Color.blue(colour) / 255f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
    }

    @After
    fun cleanUp() {
        source.delete()
        made.forEach { it.delete() }
    }

    private fun mediaFiles(): Set<File> = MediaUtils.mediaDir(context).listFiles().orEmpty().toSet()

    private fun turn(clip: MediaClip): File = runBlocking { reverser.reverse(clip) {} }.getOrThrow().also { made += it }

    private fun picture(file: File, atMs: Long): Bitmap {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.path)
            return retriever.getFrameAtTime(atMs * 1000, MediaMetadataRetriever.OPTION_CLOSEST)!!
        } finally {
            retriever.release()
        }
    }

    private fun assertColour(what: String, expected: Int, actual: Int) {
        val apart = maxOf(
            abs(Color.red(expected) - Color.red(actual)), abs(Color.green(expected) - Color.green(actual)), abs(Color.blue(expected) - Color.blue(actual))
        )
        assertTrue("$what: ${Integer.toHexString(actual)} instead of ${Integer.toHexString(expected)}", apart < 70)
    }

    /** Looks in the middle of each half second, away from the changes. */
    private fun assertOrder(file: File, expected: List<Int>) = expected.forEachIndexed { i, colour ->
        val picture = picture(file, i * 500L + 250)
        assertColour("part $i", colour, picture.getPixel(picture.width / 2, picture.height * 3 / 4))
        assertColour("the top of part $i", Color.WHITE, picture.getPixel(picture.width / 2, picture.height / 10))
    }

    @Test
    fun theColoursComeInTheOtherOrderAndStayUpright() {
        assertOrder(source, colours)
        assertOrder(turn(clip), colours.reversed())
    }

    @Test
    fun onlyTheTrimmedPartIsTurned() {
        val file = turn(clip.copy(trimStartMs = 500, trimEndMs = 1500))
        assertOrder(file, listOf(Color.BLUE, Color.GREEN))
        val length = MediaUtils.inspectVideoFile(file.path, "", isFromCamera = false)!!.durationMs
        assertTrue("$length ms", length in 900..1100)
    }

    @Test
    fun theSoundIsBackwardsToo() {
        val pcm = runBlocking { pcmCache.pcm(turn(clip).path) }!!
        val samples = ByteBuffer.wrap(File(pcm).readBytes()).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        fun loudness(fromMs: Int, toMs: Int): Double {
            val perMs = (SoundMixer.FRAMES_PER_MS * SoundMixer.CHANNELS).toInt()
            val range = fromMs * perMs until toMs * perMs
            return sqrt(range.sumOf { samples.get(it).toDouble() * samples.get(it) } / range.count())
        }
        assertTrue("the tone comes first", loudness(100, 900) > 4_000)
        assertTrue("then it is silent", loudness(1100, 1900) < 400)
    }

    @Test
    fun theSamePartIsWrittenOnce() {
        val first = turn(clip)
        val written = first.length()
        var steps = 0
        val second = runBlocking { reverser.reverse(clip) { steps++ } }.getOrThrow()
        assertEquals(first, second)
        assertEquals(written, second.length())
        assertEquals(0, steps)
    }

    @Test
    fun cancellingLeavesNoFile() {
        val before = mediaFiles()
        var finished: Result<File>? = null
        runBlocking {
            val isRunning = CompletableDeferred<Unit>()
            val job = launch(Dispatchers.Default) { finished = reverser.reverse(clip) { isRunning.complete(Unit) } }
            isRunning.await()
            job.cancelAndJoin()
        }
        assertNull(finished)
        assertEquals(before, mediaFiles())
    }

    @Test
    fun aBrokenFileIsAnErrorAndNotACrash() {
        val before = mediaFiles()
        val broken = File(context.cacheDir, "broken.mp4").apply { writeBytes(ByteArray(5000) { it.toByte() }) }
        val result = runBlocking { reverser.reverse(clip.copy(path = broken.path)) {} }
        broken.delete()
        assertTrue(result.isFailure)
        assertEquals(before, mediaFiles())
    }

    private companion object {
        const val FPS = 30
    }
}
