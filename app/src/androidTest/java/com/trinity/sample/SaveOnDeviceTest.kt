package com.trinity.sample

import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.opengl.GLES20
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.trinity.sample.data.model.AspectRatioPreset
import com.trinity.sample.data.model.CanvasConfig
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.ExportProfile
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.PipOverlayItem
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.data.model.TextOverlayItem
import com.trinity.sample.data.model.VideoResolutionPreset
import com.trinity.sample.data.repository.ExportResult
import com.trinity.sample.engine.EglCore
import com.trinity.sample.engine.EncoderInfo
import com.trinity.sample.engine.PcmCache
import com.trinity.sample.engine.ProjectExporter
import com.trinity.sample.engine.SavePart
import com.trinity.sample.engine.SizeEstimate
import com.trinity.sample.engine.SoundDelay
import com.trinity.sample.engine.SoundMixer
import com.trinity.sample.engine.StillRenderer
import com.trinity.sample.engine.mixClips
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Saves a small project on a phone or emulator and compares the file with what the preview draws and
 * plays. The clips and sounds are made here: the left half of each video has flat colours to compare,
 * the right half has noise, so that the encoder has as much to do as with a real, busy video.
 */
@RunWith(AndroidJUnit4::class)
class SaveOnDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dir = File(context.cacheDir, "save_test")
    private val pcmCache = PcmCache(context)
    private val exporter = ProjectExporter(context, pcmCache)
    private val made = mutableListOf<File>()
    private lateinit var project: EditorSnapshot

    private val profile = ExportProfile(VideoResolutionPreset.HD_720P, 30, 5_000, audioBitRateKbps = 192, saveCopyToGallery = false)

    @Before
    fun makeProject() {
        dir.deleteRecursively()
        dir.mkdirs()
        val main = video("main.mp4", 360, 640, listOf(Color.rgb(200, 40, 40), Color.rgb(40, 160, 60)))
        val small = video("small.mp4", 320, 320, listOf(Color.rgb(40, 60, 200), Color.rgb(220, 200, 40)))
        val random = Random(3)
        val music = wav("music.wav") { random.nextInt(-9_000, 9_000) }
        // A voice that comes and goes, so that the levels differ from moment to moment.
        val voice = wav("voice.wav") { i -> if (i / 24_000 % 2 == 0) (12_000 * sin(2 * PI * 440 * i / 48_000)).toInt() else 0 }
        project = EditorSnapshot(
            clips = listOf(
                MediaClip(id = "a", path = main.path, durationMs = CLIP_MS, trimEndMs = 3_000L, width = 360, height = 640),
                MediaClip(id = "b", path = main.path, durationMs = CLIP_MS, trimStartMs = 1_000L, trimEndMs = 4_000L, width = 360, height = 640)
            ),
            pipOverlays = listOf(
                PipOverlayItem(
                    id = "p", path = small.path, isVideo = true, positionX = 0.3f, positionY = 0.25f, scale = 0.4f,
                    startMs = 500L, endMs = 4_500L, sourceDurationMs = CLIP_MS, width = 320, height = 320
                )
            ),
            textOverlays = listOf(TextOverlayItem(id = "t", text = "Chai", positionX = 0.3f, positionY = 0.6f, startMs = 0L, endMs = 6_000L)),
            sounds = listOf(
                SoundItem(id = "m", kind = SoundKind.EFFECT, path = music.path, sourceDurationMs = 6_000L, volume = 0.5f),
                SoundItem(id = "v", kind = SoundKind.VOICE, path = voice.path, sourceDurationMs = 6_000L, startMs = 1_000L, trimEndMs = 5_000L)
            ),
            canvasConfig = CanvasConfig(AspectRatioPreset.PORTRAIT_9_16),
            formatVersion = EditorSnapshot.CURRENT_FORMAT
        )
    }

    @After
    fun clear() {
        made.forEach { it.delete() }
        dir.deleteRecursively()
    }

    @Test
    fun theWholeVideo() = check(null, save(null))

    @Test
    fun aPart() = SavePart(1_700L, 4_200L).let { check(it, save(it)) }

    @Test
    fun lyingOnItsSide() {
        // Any encoder will do, also one that does not need this.
        exporter.changeWays = { ways -> ways.take(1).map { it.copy(isTurned = true) } }
        check(null, save(null))
    }

    @Test
    fun anEncoderThatDoesNotStartIsSkipped() {
        exporter.changeWays = { ways ->
            val broken = EncoderInfo("no.such.encoder", ways[0].codec, 2, 1..10_000_000, false) { _, _ -> true }
            listOf(ways[0].copy(encoder = broken)) + ways.filter { it.shortSide < 720 }
        }
        val result = save(null)
        assertTrue("The user is told about the smaller size", result.warnings.any { "720p" in it && "540p" in it })
        assertEquals(540, videoFormat(result.outputPath).shortSide())
    }

    @Test
    fun stoppingLeavesNoFile() {
        val exports = File(context.filesDir, "exports")
        val before = exports.list().orEmpty().toSet()
        runBlocking {
            lateinit var job: Job
            job = launch(Dispatchers.Default, CoroutineStart.LAZY) {
                exporter.export(project, "Stopped", emptyList(), profile) { if (it > 0.3f) job.cancel() }
            }
            job.join()
            assertTrue(job.isCancelled)
        }
        assertEquals(before, exports.list().orEmpty().toSet())
    }

    @Test
    fun aMissingFileIsNamed() {
        File(project.clips[0].path).delete()
        val result = runBlocking { exporter.export(project, "Missing", emptyList(), profile) {} }
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("main.mp4"))
    }

    private fun save(part: SavePart?): ExportResult = runBlocking {
        exporter.export(project, "SaveOnDeviceTest", emptyList(), profile, part) {}.getOrThrow().also { made += File(it.outputPath) }
    }

    private fun check(part: SavePart?, result: ExportResult) {
        val startMs = part?.startMs ?: 0L
        val lengthMs = part?.lengthMs ?: project.totalDurationMs
        val format = videoFormat(result.outputPath)
        Log.i(TAG, "$format changes: ${result.warnings}")
        assertEquals("length in ms", lengthMs.toDouble(), format.getLong(MediaFormat.KEY_DURATION) / 1000.0, 40.0)
        assertEquals("changes: ${result.warnings}", 720, format.shortSide())
        checkSize(part, result)
        checkPictures(result, startMs, lengthMs)
        checkSound(result, startMs, lengthMs)
    }

    private fun checkSize(part: SavePart?, result: ExportResult) {
        val size = File(result.outputPath).length()
        val share = size / SizeEstimate.bytes(project, profile, part).toDouble()
        Log.i(TAG, "size: $size bytes, $share of the estimate")
        assertTrue("size is $share of the estimate", share in 0.85..1.15)
    }

    private fun checkPictures(result: ExportResult, startMs: Long, lengthMs: Long) {
        val saved = MediaMetadataRetriever()
        try {
            saved.setDataSource(result.outputPath)
            for (share in listOf(0.1, 0.45, 0.6, 0.9)) {
                // A little after the start of a frame, so that rounding cannot choose its neighbour.
                val frame = (lengthMs * share * 30 / 1000).toLong()
                val got = saved.getFrameAtTime(frame * 1_000_000 / 30 + 5_000, MediaMetadataRetriever.OPTION_CLOSEST)
                    ?: throw AssertionError("no picture at $share")
                assertTrue("the picture must stand upright", got.height > got.width)
                val wanted = runBlocking {
                    StillRenderer.render(context, project, emptyList(), startMs + frame * 1000 / 30 + 1, got.width, got.height)
                } ?: throw AssertionError("the scene could not be drawn at $share")
                val difference = difference(got, wanted)
                Log.i(TAG, "picture at $share differs by $difference of 255")
                assertTrue("picture at $share differs by $difference", difference < 14)
            }
        } finally {
            saved.release()
        }
    }

    /** Average difference of small areas in the left half, where the colours are flat and the title is. */
    private fun difference(a: Bitmap, b: Bitmap): Double {
        fun mean(bitmap: Bitmap, x: Int, y: Int, channel: (Int) -> Int): Double {
            var total = 0
            for (dy in -2..2) for (dx in -2..2) total += channel(bitmap.getPixel(bitmap.width * x / 18 + dx, bitmap.height * y / 31 + dy))
            return total / 25.0
        }
        val differences = mutableListOf<Double>()
        for (y in 1..30) for (x in 1..8) for (channel in listOf<(Int) -> Int>(Color::red, Color::green, Color::blue)) {
            differences += abs(mean(a, x, y, channel) - mean(b, x, y, channel))
        }
        return differences.average()
    }

    private fun checkSound(result: ExportResult, startMs: Long, lengthMs: Long) {
        val (wanted, got) = runBlocking {
            val mix = project.mixClips()
            val pcm = mix.map { it.path }.distinct().mapNotNull { path -> pcmCache.pcm(path)?.let { path to it } }.toMap()
            assertEquals("both sounds are read", 2, pcm.size)
            val frames = (lengthMs * SoundMixer.FRAMES_PER_MS).toInt()
            val out = ShortArray(frames * SoundMixer.CHANNELS)
            SoundMixer().use {
                it.setClips(mix, pcm)
                it.render(startMs * SoundMixer.FRAMES_PER_MS, out, frames)
            }
            val saved = pcmCache.pcm(result.outputPath) ?: throw AssertionError("the saved video has no sound")
            left(out) to left(samples(File(saved)))
        }
        assertEquals("length of the sound in ms", lengthMs.toDouble(), got.size / 48.0, 45.0)

        // In time: half a second of noise is found again at the same place.
        for (at in listOf(4_800, wanted.size - 52_800)) {
            val found = SoundDelay.find(wanted.copyOfRange(at, at + 24_000), got, at - 2_400, at + 2_400)
                ?: throw AssertionError("the sound at ${at / 48} ms is not in the file")
            Log.i(TAG, "sound at ${at / 48} ms is ${found - at} samples late")
            assertTrue("sound is ${found - at} samples late", abs(found - at) <= 96)
        }

        // As loud, in every tenth of a second except the very last.
        var most = 0.0
        for (from in 0 until minOf(wanted.size, got.size) - 9_600 step 4_800) {
            val a = level(wanted, from)
            val b = level(got, from)
            if (maxOf(a, b) < -50) continue
            most = maxOf(most, abs(a - b))
            // Coding leaves out the highest tones, and noise is full of them.
            assertTrue("at ${from / 48} ms: $b dB instead of $a dB", abs(a - b) < 3.0)
        }
        Log.i(TAG, "loudness differs by $most dB at most")
    }

    private fun samples(pcm: File): ShortArray {
        val bytes = pcm.readBytes()
        return ShortArray(bytes.size / 2).also { ByteBuffer.wrap(bytes).order(ByteOrder.nativeOrder()).asShortBuffer().get(it) }
    }

    private fun left(samples: ShortArray) = ShortArray(samples.size / SoundMixer.CHANNELS) { samples[it * SoundMixer.CHANNELS] }

    private fun level(samples: ShortArray, from: Int): Double {
        var power = 1.0
        for (i in from until from + 4_800) power += samples[i].toDouble() * samples[i]
        return 20 * log10(sqrt(power / 4_800) / 32_768)
    }

    private fun videoFormat(path: String): MediaFormat {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(path)
            return (0 until extractor.trackCount).map(extractor::getTrackFormat).first { it.getString(MediaFormat.KEY_MIME)!!.startsWith("video/") }
        } finally {
            extractor.release()
        }
    }

    private fun MediaFormat.shortSide() = minOf(getInteger(MediaFormat.KEY_WIDTH), getInteger(MediaFormat.KEY_HEIGHT))

    /** Six seconds of mono sound. */
    private fun wav(name: String, sample: (Int) -> Int): File {
        val count = 6 * 48_000
        val data = ByteBuffer.allocate(44 + count * 2).order(ByteOrder.LITTLE_ENDIAN)
        data.put("RIFF".toByteArray()).putInt(36 + count * 2).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
            .putInt(48_000).putInt(96_000).putShort(2).putShort(16).put("data".toByteArray()).putInt(count * 2)
        for (i in 0 until count) data.putShort(sample(i).toShort())
        return File(dir, name).apply { writeBytes(data.array()) }
    }

    /** Four seconds with [colors] on the left, a second each in turn, and noise on the right. */
    private fun video(name: String, width: Int, height: Int, colors: List<Int>): File {
        val file = File(dir, name)
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, 6_000_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, 30)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val surface = encoder.createInputSurface()
        encoder.start()
        val muxer = MediaMuxer(file.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val egl = EglCore().apply { setWindow(surface) }
        val noise = Noise()
        val info = MediaCodec.BufferInfo()
        var track = -1
        fun drain(untilEnd: Boolean) {
            var idle = 0
            while (idle < 100) {
                val index = encoder.dequeueOutputBuffer(info, if (untilEnd) 100_000 else 0)
                if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    track = muxer.addTrack(encoder.outputFormat)
                    muxer.start()
                } else if (index < 0) {
                    if (!untilEnd) return
                    idle++
                } else {
                    val isSetup = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                    if (info.size > 0 && !isSetup) muxer.writeSampleData(track, encoder.getOutputBuffer(index)!!, info)
                    encoder.releaseOutputBuffer(index, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                }
            }
            throw AssertionError("the encoder did not finish $name")
        }
        for (frame in 0 until (CLIP_MS * 30 / 1000).toInt()) {
            val color = colors[frame / 30 % colors.size]
            GLES20.glClearColor(Color.red(color) / 255f, Color.green(color) / 255f, Color.blue(color) / 255f, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            GLES20.glViewport(width / 2, 0, width - width / 2, height)
            noise.draw(frame)
            egl.swap(frame * 1_000_000_000L / 30)
            drain(untilEnd = false)
        }
        encoder.signalEndOfInputStream()
        drain(untilEnd = true)
        muxer.stop()
        muxer.release()
        egl.close()
        encoder.release()
        surface.release()
        return file
    }

    /** Blocks of random grey that change with every frame. Finer or harsher noise needs more bits than any encoder may spend, at its lowest quality. */
    private class Noise {
        private val program = GLES20.glCreateProgram()
        private val corners = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
            position(0)
        }

        init {
            add(GLES20.GL_VERTEX_SHADER, "attribute vec2 p; void main() { gl_Position = vec4(p, 0.0, 1.0); }")
            add(
                GLES20.GL_FRAGMENT_SHADER,
                """
                precision highp float;
                uniform float t;
                void main() {
                    vec2 block = floor(gl_FragCoord.xy / 8.0);
                    gl_FragColor = vec4(vec3(0.3 + 0.4 * fract(sin(dot(block, vec2(12.9898, 78.233)) + t) * 4375.85)), 1.0);
                }
                """
            )
            GLES20.glLinkProgram(program)
        }

        private fun add(type: Int, source: String) {
            val shader = GLES20.glCreateShader(type)
            GLES20.glShaderSource(shader, source)
            GLES20.glCompileShader(shader)
            GLES20.glAttachShader(program, shader)
        }

        fun draw(frame: Int) {
            GLES20.glUseProgram(program)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "t"), frame * 0.37f)
            val place = GLES20.glGetAttribLocation(program, "p")
            GLES20.glEnableVertexAttribArray(place)
            GLES20.glVertexAttribPointer(place, 2, GLES20.GL_FLOAT, false, 0, corners)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        }
    }

    private companion object {
        const val TAG = "SaveOnDeviceTest"
        const val CLIP_MS = 4_000L
    }
}
