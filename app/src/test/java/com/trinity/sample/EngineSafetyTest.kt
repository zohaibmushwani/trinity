package com.trinity.sample

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import android.media.ExifInterface
import android.media.MediaFormat
import android.os.Handler
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.trinity.sample.data.model.CanvasConfig
import com.trinity.sample.data.model.CanvasScaleMode
import com.trinity.sample.data.model.ClipLook
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.ExportProfile
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.PipOverlayItem
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.data.repository.SoundSource
import com.trinity.sample.engine.ByteBudget
import com.trinity.sample.engine.ClipReverser
import com.trinity.sample.engine.DecodedSound
import com.trinity.sample.engine.FrameLoop
import com.trinity.sample.engine.MediaImages
import com.trinity.sample.engine.PcmCache
import com.trinity.sample.engine.ProjectExporter
import com.trinity.sample.engine.ProjectFiles
import com.trinity.sample.engine.RetryPace
import com.trinity.sample.engine.Scene
import com.trinity.sample.engine.mixClips
import java.io.File
import java.io.IOException
import java.time.Duration
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowChoreographer
import org.robolectric.shadows.ShadowMediaExtractor
import org.robolectric.shadows.util.DataSource

/** What happens when files are gone or damaged, and when memory, space or decoders run out. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class)
class EngineSafetyTest {
    @get:Rule val folder = TemporaryFolder()
    private val app = ApplicationProvider.getApplicationContext<Application>()

    private fun media(name: String) = folder.newFile(name).apply { writeText(name) }.path
    private fun clip(path: String, name: String = "") =
        MediaClip(id = path, path = path, displayName = name, durationMs = 4000, trimEndMs = 4000, width = 100, height = 100)

    // --- Decoded sound ---

    /** Files with "mute" in the name have no sound, "bad" ones cannot be read and "full" ones do not fit. */
    private fun cache(mostBytes: Long = 1_000_000, decoded: MutableList<String> = mutableListOf()) = PcmCache(app, mostBytes).apply {
        decoder = { source, out ->
            val name = File((source as SoundSource.Stored).path).name
            decoded += name
            if ("mute" !in name) out.write(ByteArray(400_000))
            if ("bad" in name) throw IllegalStateException("no decoder")
            if ("full" in name) throw IOException("write failed: ENOSPC (No space left on device)")
        }
    }

    @Test
    fun `sound, no sound and sound that cannot be read are told apart`() = runBlocking {
        val decoded = mutableListOf<String>()
        val cache = cache(decoded = decoded)
        val (good, mute, bad, full) = listOf("good", "mute", "bad", "full").map(::media)
        assertEquals(400_000L, File((cache.sound(good) as DecodedSound.Ready).path).length())
        assertEquals(DecodedSound.None, cache.sound(mute))
        assertEquals(DecodedSound.Failed(isPhoneFull = false), cache.sound(bad))
        assertEquals(DecodedSound.Failed(isPhoneFull = true), cache.sound(full))
        assertEquals(DecodedSound.Failed(isPhoneFull = false), cache.sound("/gone.mp4"))
        assertNull(cache.pcm(mute))
        // What went wrong is tried again, the rest is not.
        listOf(good, mute, bad).forEach { cache.sound(it) }
        assertEquals(listOf("good", "mute", "bad", "full", "bad"), decoded)
    }

    @Test
    fun `sound that a save needs stays, also when there is more than the cache may hold`() = runBlocking {
        val cache = cache()
        val paths = listOf("a", "b", "c", "d").map(::media)
        val hold = cache.hold(paths)
        val again = cache.hold(paths.take(1))
        val files = paths.map { File(cache.pcm(it)!!) }
        files.forEachIndexed { i, file -> file.setLastModified(1_000_000L * (i + 1)) }
        assertTrue(files.all { it.exists() })
        hold.close()
        cache.pcm(media("e"))
        assertEquals("the oldest is held by another one", listOf(true, false, true, true), files.map { it.exists() })
        again.close()
        cache.pcm(media("f"))
        assertFalse(files[0].exists())
    }

    private fun withSoundTrack(path: String) = path.also {
        ShadowMediaExtractor.addTrack(DataSource.toDataSource(it), MediaFormat.createAudioFormat("audio/mp4a-latm", 48_000, 2), ByteArray(4))
    }

    @Test
    fun `a file needs room for its sound only until that is decoded`() = runBlocking {
        val cache = cache()
        val path = withSoundTrack(media("a"))
        assertEquals("nothing to hear in it", 0L, cache.spaceNeeded(media("b"), 60_000))
        assertEquals(192_000L * 60, cache.spaceNeeded(path, 60_000))
        cache.sound(path)
        assertEquals(0L, cache.spaceNeeded(path, 60_000))
    }

    // --- Saving ---

    private fun save(project: EditorSnapshot, filters: List<FilterPreset> = emptyList()) = runBlocking {
        ProjectExporter(app, cache()).export(project, "Chai", filters, ExportProfile(saveCopyToGallery = false)) {}
    }

    @Test
    fun `a save whose sound cannot be read fails with the name of the clip`() {
        val project = EditorSnapshot(clips = listOf(clip(media("good")), clip(media("bad"), "Beach")))
        assertTrue(save(project).exceptionOrNull()!!.message!!.contains("“Beach”"))
        assertEquals(app.getString(R.string.save_space_ran_out), save(EditorSnapshot(clips = listOf(clip(media("full"))))).exceptionOrNull()!!.message)
        assertFalse(ProjectExporter.isSaving)
    }

    @Test
    fun `a clip without sound and a muted clip do not stop a save`() = runBlocking {
        val good = media("good")
        val project = EditorSnapshot(clips = listOf(clip(good), clip(media("mute")), clip(media("bad")).copy(isMuted = true)))
        val sound = ProjectExporter(app, cache()).decodedSound(project.mixClips(), ProjectFiles(project, emptyList(), ""))
        assertEquals(setOf(good), sound.keys)
    }

    @Test
    fun `every file that is gone is named as the user knows it`() {
        val here = media("here")
        fun missing(project: EditorSnapshot, filters: List<FilterPreset> = emptyList()) = ProjectFiles(project, filters, "Background").missing()
        val whole = EditorSnapshot(clips = listOf(clip(here)))
        assertNull(missing(whole))
        assertEquals("Beach", missing(whole.copy(clips = listOf(clip("/x/clip_1.mp4", "Beach")))))
        assertEquals("clip_1.mp4", missing(whole.copy(clips = listOf(clip("/x/clip_1.mp4")))))
        assertEquals("Sun", missing(whole.copy(pipOverlays = listOf(PipOverlayItem(path = "/x/1.jpg", displayName = "Sun")))))
        assertEquals("Song", missing(whole.copy(sounds = listOf(SoundItem(path = "/x/1.mp3", title = "Song")))))
        val behind = CanvasConfig(scaleMode = CanvasScaleMode.FIT, backgroundImagePath = "/x/back.jpg")
        assertEquals("Background", missing(whole.copy(canvasConfig = behind)))
        // It cannot be seen there.
        assertNull(missing(whole.copy(canvasConfig = behind.copy(scaleMode = CanvasScaleMode.BLUR_BG))))
        val own = FilterPreset(id = "own", name = "Teal", folderName = "", lutAssetPath = "/x/Teal~1.png")
        assertEquals("Teal", missing(whole.copy(clips = listOf(clip(here).copy(look = ClipLook("own")))), listOf(own)))
        assertEquals("Teal", missing(whole.copy(selectedFilterId = "own"), listOf(own)))
        assertNull("a filter nobody uses", missing(whole, listOf(own)))
        assertNull("one of the app", missing(whole.copy(selectedFilterId = "own"), listOf(own.copy(lutAssetPath = "filter/a/lookup.png"))))
        assertTrue(save(whole.copy(canvasConfig = behind)).exceptionOrNull()!!.message!!.contains(app.getString(R.string.engine_background_picture)))
    }

    @Test
    fun `a background picture is drawn unless the blurred video is in front of it`() {
        fun behind(mode: CanvasScaleMode) = Scene(
            EditorSnapshot(clips = listOf(clip("/v.mp4")), canvasConfig = CanvasConfig(scaleMode = mode, backgroundImagePath = "/b.jpg")), emptyList()
        ).at(0.0).first().layer.look.backgroundImage
        assertEquals(listOf("/b.jpg", "/b.jpg", null), listOf(CanvasScaleMode.FIT, CanvasScaleMode.FILL, CanvasScaleMode.BLUR_BG).map(::behind))
    }

    // --- Reversing ---

    @Test
    fun `a clip is not turned without its sound, and nothing is kept that would be used next time`() = runBlocking {
        val reverser = ClipReverser(app, cache())
        assertTrue(reverser.reverse(clip(media("bad"))) {}.exceptionOrNull() is IOException)
        assertTrue(reverser.reverse(clip(media("full"))) {}.exceptionOrNull() is ClipReverser.NoSpaceException)
        assertTrue(MediaUtils.mediaDir(app).listFiles().orEmpty().none { it.name.startsWith("reversed_") })
    }

    @Test
    fun `the sound of the whole file counts for the free space, also for a short part`() = runBlocking {
        val hours = 1_000_000L * 3_600_000
        val long = clip(withSoundTrack(media("good"))).copy(durationMs = hours, trimEndMs = 1000)
        val problem = ClipReverser(app, cache()).reverse(long) {}.exceptionOrNull() as ClipReverser.NoSpaceException
        assertTrue(problem.neededBytes > hours * 192)
    }

    // --- Photos ---

    @Test
    fun `photos are made just as small as they have to be`() {
        fun size(width: Int, height: Int, maxSide: Int = 8192): Pair<Int, Int> {
            val share = MediaImages.share(width, height, maxSide, 2048L * 2048)
            return (width * share).toInt() to (height * share).toInt()
        }
        assertEquals(1f, MediaImages.share(1080, 1920, 8192, 2048L * 2048), 0f)
        val (w, h) = size(4160, 3120)
        assertTrue("$w x $h", w in 2360..2366 && h in 1770..1775)
        val (narrow, tall) = size(1080, 20_000)
        assertTrue("$narrow x $tall", narrow in 440..443 && tall <= 8192)
        assertEquals(4096, size(1080, 20_000, 4096).second)
    }

    @Test
    fun `the decoder never leaves out more than the size allows`() {
        assertEquals(listOf(1, 1, 2, 2, 4, 8), listOf(1f, 0.51f, 0.5f, 0.3f, 0.25f, 0.1f).map(MediaImages::sample))
    }

    @Test
    fun `a photo on its side is made smaller to the exact size and stays upright`() {
        val file = folder.newFile("photo.jpg")
        val photo = Bitmap.createBitmap(900, 600, Bitmap.Config.ARGB_8888)
        for (x in 0 until 900) for (y in 0 until 600) photo.setPixel(x, y, if (x < 450) Color.RED else Color.BLUE)
        file.outputStream().use { photo.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        ExifInterface(file.path).apply { setAttribute(ExifInterface.TAG_ORIENTATION, "${ExifInterface.ORIENTATION_ROTATE_90}") }.saveAttributes()
        val loaded = MediaImages.load(file.path, 400)!!
        assertEquals(267 to 400, loaded.width to loaded.height)
        assertTrue(Color.red(loaded.getPixel(130, 50)) > 200 && Color.blue(loaded.getPixel(130, 350)) > 200)
        assertEquals("never larger", 600 to 900, MediaImages.load(file.path, 5000)!!.let { it.width to it.height })
        assertNull(MediaImages.load(media("damaged.jpg"), 400))
    }

    // --- Textures ---

    @Test
    fun `what was not used for longest goes first, and what is on screen stays`() {
        val dropped = mutableListOf<String>()
        val kept = ByteBudget<String, String>(100) { dropped += it }
        for (key in listOf("a", "b", "c")) kept.put(key, key, 40)
        assertEquals("a", kept["a"])
        kept.trim(inUse = setOf("c"))
        assertEquals(listOf("b"), dropped)
        assertEquals(80L, kept.bytes)
        kept.trim(inUse = setOf("a", "c"), most = 0)
        assertEquals(listOf("b"), dropped)
        kept.put("huge", "huge", 500)
        kept.trim(inUse = setOf("huge"))
        assertEquals(listOf("b", "c", "a"), dropped)
        assertEquals("huge", kept["huge"])
        assertNull(kept["a"])
        kept.put("huge", "new", 10)
        assertEquals(10L, kept.bytes)
        kept.clear()
        assertEquals(listOf("b", "c", "a", "huge", "new"), dropped)
        assertEquals(0L, kept.bytes)
    }

    // --- The preview ---

    @Test
    fun `what is missing is tried again, less often each time, until it is there`() {
        val pace = RetryPace()
        pace.drawn(isBroken = false, nowMs = 0)
        assertFalse(pace.isDue(100_000))
        assertNull(pace.leftMs(0))
        val tries = mutableListOf<Long>()
        for (now in 0L..30_000L step 10) {
            if (pace.isDue(now)) tries += now
            pace.drawn(isBroken = true, nowMs = now)
        }
        assertEquals(listOf(1_000L, 3_000L, 7_000L, 15_000L, 23_000L), tries)
        assertEquals(1_000L, pace.leftMs(30_000))
        pace.drawn(isBroken = false, nowMs = 31_000)
        pace.drawn(isBroken = true, nowMs = 32_000)
        assertEquals(1_000L, pace.leftMs(32_000))
    }

    @Test
    fun `jumping while it plays does not draw every picture twice`() {
        // Pictures of the screen come with time, not at once.
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        val main = shadowOf(Looper.getMainLooper())
        fun calls(starts: Int): Int {
            var count = 0
            var isOn = true
            val loop = FrameLoop(Handler(Looper.getMainLooper())) { count++; isOn }
            repeat(starts) {
                loop.start()
                main.idle()
            }
            count = 0
            repeat(30) { main.idleFor(Duration.ofMillis(16)) }
            isOn = false
            main.idleFor(Duration.ofMillis(100))
            return count
        }
        val once = calls(1)
        assertTrue("$once", once > 5)
        assertTrue(calls(4) <= once + 2)
    }
}
