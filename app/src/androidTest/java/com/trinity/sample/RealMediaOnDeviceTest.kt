package com.trinity.sample

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.trinity.sample.data.model.AspectRatioPreset
import com.trinity.sample.data.model.CanvasConfig
import com.trinity.sample.data.model.CanvasScaleMode
import com.trinity.sample.data.model.CropArea
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.ExportProfile
import com.trinity.sample.data.model.Framing
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.PipOverlayItem
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.data.model.TextLook
import com.trinity.sample.data.model.TextOverlayItem
import com.trinity.sample.data.model.TransitionPreset
import com.trinity.sample.data.model.VideoResolutionPreset
import com.trinity.sample.data.repository.FreezeFrameHelper
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.engine.ClipReverser
import com.trinity.sample.engine.ExportPlan
import com.trinity.sample.engine.MediaImages
import com.trinity.sample.engine.PcmCache
import com.trinity.sample.engine.ProjectExporter
import com.trinity.sample.engine.SoundDelay
import com.trinity.sample.engine.SoundMixer
import com.trinity.sample.engine.StillRenderer
import com.trinity.sample.engine.mixClips
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Files from real phones, cameras and browsers, through the app's own import, preview and saving. They are
 * not in the project: a script puts them in [SAMPLES], with pictures that ffmpeg made of them to compare
 * with. Without them the tests are skipped.
 */
@RunWith(AndroidJUnit4::class)
class RealMediaOnDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val pcmCache = PcmCache(context)
    private val made = mutableListOf<File>()
    private var mediaBefore = emptySet<File>()

    /** What the user was told last. */
    private var told: Int? = null

    private val mediaFiles get() = MediaUtils.mediaDir(context).listFiles().orEmpty().toSet()

    @Before
    fun look() {
        mediaBefore = mediaFiles
    }

    @After
    fun clear() {
        made.forEach { it.delete() }
        (mediaFiles - mediaBefore).forEach { it.delete() }
    }

    // --- Adding a file and seeing it: size, way up, length, and the first, middle and last picture ---

    @Test fun phone1080pTurned() = seen("phone_1080p.mp4")
    @Test fun phone4kTurned() = seen("phone_4k.mp4")
    @Test fun portrait4k60() = seen("portrait_4k60.mp4", mayBeRefused = true)
    @Test fun turnedBy180() = seen("internal_emulator_transformer_output_180_rotated.mp4")
    @Test fun turnedBy270() = seen("internal_emulator_transformer_output_270_rotated.mp4")
    @Test fun video8k() = seen("8k24fps_300ms.mp4", mayBeRefused = true)
    @Test fun webmVp8At60() = seen("bbb_1920x1080_60fps_vp8.webm")
    @Test fun webmVp9Square() = seen("bbb_642x642_768kbps_30fps_vp9.webm")
    @Test fun webmWithoutLength() = seen("no_length.webm")
    @Test fun movWithSoundFirst() = seen("bt601.mov")
    @Test fun smallMp4() = seen("bt601.mp4")
    @Test fun oddWideSize() = seen("checkerboard_854x356_avc_baseline.mp4")
    @Test fun camera10fps() = seen("fps10.mp4")
    @Test fun camera12fps() = seen("sample_12_5fps_720p_1s.mp4")
    @Test fun unevenTimes() = seen("uneven.mp4")
    @Test fun fullRangeColours() = seen("classroom.mp4")
    @Test fun slowMotion() = seen("sample_android_slow_motion.mp4")
    @Test fun emptySecondTrack() = seen("sample_empty_track.mp4")
    @Test fun sixMinutes() = seen("long_1080p_videoonly_lowbitrate.mp4")
    @Test fun hdrHlg() = seen("hlg.mp4", mayBeRefused = true, most = 30.0)
    @Test fun hdrPq() = seen("pq.mp4", mayBeRefused = true, most = 30.0)
    @Test fun hdrTurnedWithEditList() = seen("sample_edit_list.mp4", mayBeRefused = true, most = 30.0)
    @Test fun hevc444() = seen("hevc_444.mp4", mayBeRefused = true)
    @Test fun soundLongerThanPicture() = seen("sound_longer.mp4", lengthMs = 4_000)

    @Test
    fun soundThePhoneMayNotKnow() {
        val clip = seen("h264_ac3.mp4") ?: return
        val sound = runBlocking { pcmCache.pcm(clip.path) }
        Log.i(TAG, "AC3: muted ${clip.isMuted}, decoded ${sound != null}")
        assertEquals("muted exactly when it cannot be played", sound == null, clip.isMuted)
        assertEquals(if (clip.isMuted) R.string.message_video_unknown_sound else null, told)
    }

    // --- Files that cannot be added ---

    @Test fun onlySound() = refused("sample_audio_only_15s.mp4", R.string.message_video_only_sound)
    @Test fun onlyUnknownSound() = refused("sample_ac3.mp4", R.string.message_video_only_sound)
    @Test fun wordsNamedMp4() = refused("words.mp4", null)
    @Test fun cutOffFile() = refused("cut_off.mp4", null)

    private fun refused(name: String, message: Int?) {
        val clip = add(name)
        // A file that was cut off is fine as long as there is a picture in it.
        if (clip != null && name == "cut_off.mp4") return assertTrue("it can be drawn", draw(clip, 0) != null)
        assertNull("$name was added", clip)
        assertEquals(message, told.takeIf { it != R.string.message_video_unknown_kind })
        assertEquals("nothing is left behind", mediaBefore, mediaFiles)
    }

    // --- Photos ---

    @Test fun heicPhoto() = photo("sample_still_photo.heic")
    @Test fun ultraHdrPhoto() = photo("ultraHDR.jpg")

    private fun photo(name: String) {
        val clip = runBlocking { MediaUtils.copyPickedPhoto(context, Uri.fromFile(sample(name))) }
        if (clip == null) {
            // Android reads HEIC since version 10, and only with a decoder for HEVC.
            assertTrue(name, name.endsWith("heic"))
            Log.i(TAG, "$name is refused")
            return
        }
        val picture = MediaImages.load(clip.path, 720) ?: throw AssertionError("$name cannot be read")
        assertEquals(Bitmap.Config.ARGB_8888, picture.config)
        val drawn = draw(clip, 100) ?: throw AssertionError("$name cannot be drawn")
        Log.i(TAG, "$name: ${clip.width} x ${clip.height}, differs by ${difference(drawn, picture)}")
        assertTrue("differs by ${difference(drawn, picture)}", difference(drawn, picture) < 6)
    }

    // --- Sound ---

    @Test
    fun beatsOfARealSong() {
        val song = runBlocking { MediaUtils.copyPickedAudio(context, Uri.fromFile(sample("song.ogg"))) }!!
        assertEquals(61_459.0, song.durationMs.toDouble(), 100.0)
        val wanted = sample("refs/song.beats").readLines().map { it.toLong() }
        val got = runBlocking { pcmCache.beats(song.path) }
        val found = wanted.count { beat -> got.any { abs(it - beat) <= 25 } }
        Log.i(TAG, "beats: ${got.size}, of ${wanted.size} on the computer $found are the same")
        assertTrue("$found of ${wanted.size}", found >= wanted.size * 0.95)
    }

    // --- Short projects, saved and read back ---

    @Test
    fun saveTurnedAndWideWithTransition() {
        val a = part("phone_1080p.mp4", 200, 1_000).copy(transitionAfter = TransitionPreset.entries[2], transitionMs = 400)
        saved(project(a, part("internal_emulator_transformer_output_180_rotated.mp4", 1_000, 1_800)))
    }

    @Test
    fun saveWebmPhotoAndUrdu() = saved(
        project(part("bbb_1920x1080_60fps_vp8.webm", 100, 700), photoPart("tokyo.jpg", 500)).copy(
            textOverlays = listOf(
                TextOverlayItem(text = "لاہور کی شام ☕", look = TextLook(fontId = "nastaliq", backHex = "#000000", backOpacity = 0.6f), positionY = 0.7f, startMs = 0, endMs = 1_100)
            )
        )
    )

    @Test fun saveFast() = saved(project(part("car.mp4", 0, 2_000).copy(speed = 2f)))

    @Test fun saveSlowSpeech() = saved(project(part("sample_12_5fps_720p_1s.mp4", 0, 600).copy(speed = 0.5f)))

    @Test
    fun saveCropped() = saved(
        project(part("internal_emulator_transformer_output_270_rotated.mp4", 500, 1_300).copy(framing = Framing(CropArea(0.1f, 0.2f, 0.9f, 0.7f), quarterTurns = 1, mirrorX = true)))
    )

    @Test fun saveHdrNextToOrdinary() = saved(project(part("hlg.mp4", 300, 900), part("sample_12_5fps_720p_1s.mp4", 0, 600)))

    @Test fun saveLateInALongVideo() = saved(project(part("long_1080p_videoonly_lowbitrate.mp4", 300_000, 301_000)))

    @Test
    fun saveSmallVideoOnTop() {
        val small = part("bbb_642x642_768kbps_30fps_vp9.webm", 0, 1_000)
        saved(
            project(part("portrait.mp4", 0, 1_000)).copy(
                pipOverlays = listOf(
                    PipOverlayItem(
                        path = small.path, isVideo = true, positionX = 0.7f, positionY = 0.25f, scale = 0.4f, startMs = 200, endMs = 1_000,
                        trimStartMs = 1_000, sourceDurationMs = small.durationMs, width = small.width, height = small.height
                    )
                )
            )
        )
    }

    @Test
    fun saveSpeechOverQuieterMusic() {
        val song = sound("song.ogg", SoundKind.MUSIC, 10_000, 12_000, 0)
        val voice = sound("voice.ogg", SoundKind.VOICE, 500, 1_500, 700)
        saved(project(part("fps10.mp4", 0, 2_000)).copy(sounds = listOf(song, voice), duckMusic = true, duckLevel = 0.25f))
    }

    @Test
    fun saveReversed() {
        val clip = part("internal_emulator_transformer_output_270_rotated.mp4", 1_000, 1_800)
        val file = runBlocking { ClipReverser(context, pcmCache).reverse(clip) {} }.getOrThrow().also { made += it }
        val turned = MediaUtils.inspectVideoFile(file.path, "reversed", isFromCamera = false) ?: throw AssertionError("cannot be read")
        assertEquals("upright", clip.displayWidth to clip.displayHeight, turned.displayWidth to turned.displayHeight)
        assertEquals(800.0, turned.durationMs.toDouble(), 60.0)
        val last = difference(draw(clip, 1_760)!!, draw(turned, 20)!!)
        val first = difference(draw(clip, 1_020)!!, draw(turned, 760)!!)
        Log.i(TAG, "reversed: differs by $last and $first")
        assertTrue("differs by $last and $first", maxOf(last, first) < 12)
    }

    @Test
    fun aStillLooksLikeTheVideo() {
        val clip = part("hlg.mp4", 0, 1_500)
        val still = runBlocking { FreezeFrameHelper.createFreezeFrameClip(context, clip, 1_000) } ?: throw AssertionError("no still")
        assertEquals(clip.displayWidth to clip.displayHeight, still.width to still.height)
        val by = difference(draw(clip, 1_000)!!, draw(still, 10)!!)
        Log.i(TAG, "still differs by $by")
        assertTrue("differs by $by", by < 5)
    }

    // --- Steps ---

    private fun sample(name: String): File = File(SAMPLES, name).also { assumeTrue("$name is not on this phone", it.canRead()) }

    private fun add(name: String): MediaClip? {
        told = null
        return runBlocking { MediaUtils.copyPickedMedia(context, Uri.fromFile(sample(name))) { told = it } }
    }

    private fun seen(name: String, mayBeRefused: Boolean = false, lengthMs: Long? = null, most: Double = 16.0): MediaClip? {
        val row = sample("refs/list.txt").readLines().map { it.split(' ') }.first { it[0] == name }
        val clip = add(name)
        if (clip == null) {
            assertEquals("a plain message", R.string.message_video_unknown_kind, told)
            assertTrue("$name should open on every phone", mayBeRefused)
            Log.i(TAG, "$name is refused with a message")
            return null
        }
        Log.i(TAG, "$name: ${clip.displayWidth} x ${clip.displayHeight}, turned ${clip.rotationDeg}, ${clip.durationMs} ms")
        assertEquals("size", row[1].toInt() to row[2].toInt(), clip.displayWidth to clip.displayHeight)
        // From the start to the last picture, which is shown for a moment.
        val length = lengthMs ?: row[3].toLong()
        assertTrue("${clip.durationMs} ms instead of $length", clip.durationMs in length - 20..maxOf(length + 170, 300))
        for ((i, place) in listOf("first", "middle", "last").withIndex()) {
            val at = row[4 + i].toLong()
            val drawn = draw(clip, at) ?: throw AssertionError("$name has no picture at $at ms")
            val wanted = BitmapFactory.decodeFile(sample("refs/$name.$place.png").path)
            val by = difference(drawn, wanted)
            Log.i(TAG, "$name $place at $at ms differs by $by")
            if (by >= most) keep(drawn, "$name.$place")
            assertTrue("$name $place at $at ms differs by $by", by < most)
        }
        return clip
    }

    /** For looking at what went wrong. */
    private fun keep(picture: Bitmap, name: String) {
        val file = File(context.getExternalFilesDir(null), "real_media_$name.png")
        file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Log.i(TAG, "drawn picture is in $file")
    }

    private fun draw(clip: MediaClip, atMs: Long): Bitmap? {
        val whole = clip.copy(trimStartMs = 0, trimEndMs = clip.durationMs)
        val plan = ExportPlan.of(project(whole), 360, 30)
        return runBlocking { StillRenderer.render(context, project(whole), emptyList(), atMs, plan.width, plan.height) }
    }

    private fun part(name: String, fromMs: Long, toMs: Long): MediaClip {
        val clip = add(name)
        assumeTrue("$name is refused on this phone", clip != null)
        return clip!!.copy(trimStartMs = fromMs, trimEndMs = toMs)
    }

    private fun photoPart(name: String, lengthMs: Long): MediaClip =
        runBlocking { MediaUtils.copyPickedPhoto(context, Uri.fromFile(sample(name))) }!!.copy(durationMs = lengthMs, trimEndMs = lengthMs)

    private fun sound(name: String, kind: SoundKind, fromMs: Long, toMs: Long, startMs: Long): SoundItem {
        val track = runBlocking { MediaUtils.copyPickedAudio(context, Uri.fromFile(sample(name))) }!!
        return SoundItem(kind = kind, path = track.path, sourceDurationMs = track.durationMs, startMs = startMs, trimStartMs = fromMs, trimEndMs = toMs)
    }

    /** The canvas has the shape of the first clip. */
    private fun project(vararg clips: MediaClip) = EditorSnapshot(
        clips = clips.toList(), canvasConfig = CanvasConfig(AspectRatioPreset.ORIGINAL, CanvasScaleMode.FIT), formatVersion = EditorSnapshot.CURRENT_FORMAT
    )

    /** Saves, and compares the file with what the preview draws and plays. */
    private fun saved(project: EditorSnapshot) {
        val profile = ExportProfile(VideoResolutionPreset.SD_540P, FPS, 4_000, saveCopyToGallery = false)
        val result = runBlocking { ProjectExporter(context, pcmCache).export(project, "RealMedia", emptyList(), profile) {}.getOrThrow() }
        made += File(result.outputPath)
        val plan = ExportPlan.of(project, 540, FPS)
        val clip = MediaUtils.inspectVideoFile(result.outputPath, "saved", isFromCamera = false) ?: throw AssertionError("the file does not open")
        Log.i(TAG, "saved ${clip.displayWidth} x ${clip.displayHeight}, ${clip.durationMs} ms of ${project.totalDurationMs}, ${result.warnings}")
        assertEquals("length", project.totalDurationMs.toDouble(), clip.durationMs.toDouble(), 60.0)
        assertEquals("shape", plan.width / plan.height.toDouble(), clip.displayWidth / clip.displayHeight.toDouble(), 0.02)
        checkPictures(project, result.outputPath)
        checkSound(project, result.outputPath)
    }

    private fun checkPictures(project: EditorSnapshot, path: String) {
        val file = MediaMetadataRetriever()
        try {
            file.setDataSource(path)
            for (share in listOf(0.1, 0.5, 0.9)) {
                val frame = (project.totalDurationMs * share * FPS / 1000).toLong()
                val got = file.getFrameAtTime(frame * 1_000_000 / FPS + 8_000, MediaMetadataRetriever.OPTION_CLOSEST) ?: throw AssertionError("no picture at $share")
                val plan = ExportPlan.of(project, 360, FPS)
                val wanted = runBlocking { StillRenderer.render(context, project, emptyList(), frame * 1000 / FPS + 1, plan.width, plan.height) }
                    ?: throw AssertionError("the preview has no picture at $share")
                val by = difference(got, wanted)
                Log.i(TAG, "saved picture at $share differs by $by")
                if (by >= 12) keep(got, "saved_$share")
                assertTrue("picture at $share differs by $by", by < 12)
            }
        } finally {
            file.release()
        }
    }

    private fun checkSound(project: EditorSnapshot, path: String) {
        val mix = project.mixClips()
        val frames = (project.totalDurationMs * SoundMixer.FRAMES_PER_MS).toInt()
        val (wanted, got) = runBlocking {
            val pcm = mix.map { it.path }.distinct().mapNotNull { source -> pcmCache.pcm(source)?.let { source to it } }.toMap()
            val out = ShortArray(frames * SoundMixer.CHANNELS)
            SoundMixer().use {
                it.setClips(mix, pcm)
                it.render(0, out, frames)
            }
            val file = pcmCache.pcm(path) ?: throw AssertionError("the saved video has no sound track")
            val bytes = File(file).readBytes()
            val samples = ShortArray(bytes.size / 2).also { ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(it) }
            left(out) to left(samples)
        }
        assertEquals("length of the sound in ms", frames / 48.0, got.size / 48.0, 50.0)
        // The loudest part is found again at the same place.
        val at = (2_400..wanted.size - WINDOW - 2_400 step 1_200).maxByOrNull { level(wanted, it) } ?: return
        val loud = level(wanted, at)
        Log.i(TAG, "loudest at ${at / 48} ms: $loud dB, saved ${level(got, at)} dB")
        if (loud < -55) return assertTrue("silence stays silent", level(got, at) < -50)
        val found = SoundDelay.find(wanted.copyOfRange(at, at + WINDOW), got, at - 2_400, at + 2_400) ?: throw AssertionError("the sound at ${at / 48} ms is not in the file")
        Log.i(TAG, "sound is ${found - at} samples late")
        assertTrue("sound is ${found - at} samples late", abs(found - at) <= 240)
        assertEquals("loudness", loud, level(got, at), 2.0)
    }

    private fun left(samples: ShortArray) = ShortArray(samples.size / SoundMixer.CHANNELS) { samples[it * SoundMixer.CHANNELS] }

    private fun level(samples: ShortArray, from: Int): Double {
        var power = 1.0
        for (i in from until minOf(from + WINDOW, samples.size)) power += samples[i].toDouble() * samples[i]
        return 20 * log10(sqrt(power / WINDOW) / 32_768)
    }

    /** Average difference, 0 to 255, of the colours in 12 x 12 areas. Fine detail and noise do not count, the way up and the colours do. */
    private fun difference(a: Bitmap, b: Bitmap): Double {
        val one = areas(a)
        val two = areas(b)
        return one.indices.sumOf { abs(one[it] - two[it]) } / one.size
    }

    private fun areas(picture: Bitmap): DoubleArray {
        val bitmap = if (picture.config == Bitmap.Config.ARGB_8888) picture else picture.copy(Bitmap.Config.ARGB_8888, false)
        val pixels = IntArray(bitmap.width * bitmap.height).also { bitmap.getPixels(it, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height) }
        val sums = DoubleArray(12 * 12 * 3)
        val counts = IntArray(12 * 12)
        for (y in 0 until bitmap.height) for (x in 0 until bitmap.width) {
            val area = y * 12 / bitmap.height * 12 + x * 12 / bitmap.width
            val pixel = pixels[y * bitmap.width + x]
            counts[area]++
            sums[area * 3] += Color.red(pixel).toDouble()
            sums[area * 3 + 1] += Color.green(pixel).toDouble()
            sums[area * 3 + 2] += Color.blue(pixel).toDouble()
        }
        return DoubleArray(sums.size) { sums[it] / counts[it / 3] }
    }

    private companion object {
        const val TAG = "RealMediaOnDeviceTest"
        const val SAMPLES = "/data/local/tmp/trinity_samples"
        const val FPS = 24
        const val WINDOW = 9_600
    }
}
