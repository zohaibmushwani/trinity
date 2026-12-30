package com.trinity.sample

import androidx.camera.video.VideoRecordEvent.Finalize
import com.trinity.sample.camera.CameraFrame
import com.trinity.sample.camera.CameraStatus
import com.trinity.sample.camera.EffectClock
import com.trinity.sample.camera.FaceLook
import com.trinity.sample.camera.FramePacer
import com.trinity.sample.camera.LiveLook
import com.trinity.sample.camera.LiveLooks
import com.trinity.sample.camera.RecordingEnd
import com.trinity.sample.camera.RecordingRules
import com.trinity.sample.camera.Rescue
import com.trinity.sample.camera.Turns
import com.trinity.sample.camera.Zoom
import com.trinity.sample.data.model.AspectRatioPreset
import com.trinity.sample.data.model.CanvasConfig
import com.trinity.sample.data.model.ClipLook
import com.trinity.sample.data.model.ColorAdjustments
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.EffectPreset
import com.trinity.sample.data.model.EffectSegment
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.data.model.GlEffectType
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.VideoResolutionPreset
import com.trinity.sample.domain.engine.ClipLooks
import com.trinity.sample.engine.Layer
import com.trinity.sample.engine.Scene
import com.trinity.sample.ui.screens.CameraNeed
import com.trinity.sample.ui.screens.EffectGroup
import com.trinity.sample.ui.screens.cameraNeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Everything about the live camera that needs neither a camera nor OpenGL. */
class LiveCameraTest {
    // --- Turning and mirroring ---

    private fun at(m: FloatArray, x: Float, y: Float) = m[0] * x + m[4] * y + m[12] to m[1] * x + m[5] * y + m[13]

    private fun assertAt(x: Float, y: Float, got: Pair<Float, Float>) {
        assertEquals(x, got.first, 1e-5f)
        assertEquals(y, got.second, 1e-5f)
    }

    private fun turn(degrees: Int) = FloatArray(16).also { Turns.uprightToTurned(it, degrees) }

    @Test
    fun `the top of the upright picture is found in the turned one`() {
        // Turned clockwise by a quarter, the left side comes to the top.
        assertAt(0f, 0.5f, at(turn(90), 0.5f, 1f))
        assertAt(0.5f, 0f, at(turn(180), 0.5f, 1f))
        assertAt(1f, 0.5f, at(turn(270), 0.5f, 1f))
        assertAt(0.5f, 1f, at(turn(0), 0.5f, 1f))
        // Also for odd ways to say the same.
        assertAt(1f, 0.5f, at(turn(-90), 0.5f, 1f))
        assertAt(0.5f, 1f, at(turn(360), 0.5f, 1f))
    }

    @Test
    fun `two quarter turns are a half`() {
        val twice = FloatArray(16)
        Turns.multiply(twice, turn(90), turn(90))
        assertAt(0.9f, 0.2f, at(twice, 0.1f, 0.8f))
    }

    @Test
    fun `there and back is where it started, also through a cut and a turn`() {
        val cut = floatArrayOf(0f, 0.5f, 0f, 0f, -0.8f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0.9f, 0.25f, 0f, 1f)
        val way = FloatArray(16)
        Turns.multiply(way, cut, turn(270))
        val back = FloatArray(16)
        assertTrue(Turns.invert(back, way))
        val (x, y) = at(way, 0.3f, 0.7f)
        assertAt(0.3f, 0.7f, at(back, x, y))
    }

    @Test
    fun `a picture without a size has no way back`() {
        assertFalse(Turns.invert(FloatArray(16), FloatArray(16)))
    }

    @Test
    fun `a mirror swaps left and right only`() {
        val m = turn(0)
        Turns.mirrorResult(m)
        assertAt(0.8f, 0.3f, at(m, 0.2f, 0.3f))
    }

    /**
     * The whole way of a front camera that is built in sideways: what the screen shows after CameraX turned and
     * mirrored the surface has to be the picture that was composed.
     */
    @Test
    fun `what is composed is what is seen, for every turn and side`() {
        val camera = floatArrayOf(1f, 0f, 0f, 0f, 0f, -1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 1f)
        for (degrees in listOf(0, 90, 180, 270)) for (isMirrored in listOf(false, true)) {
            val uprightToCamera = FloatArray(16).also { Turns.multiply(it, camera, turn(degrees)) }
            val cameraToSeen = FloatArray(16).also { Turns.invert(it, uprightToCamera) }
            if (isMirrored) Turns.mirrorResult(cameraToSeen)
            val surfaceToSeen = FloatArray(16).also { Turns.multiply(it, cameraToSeen, camera) }
            // CameraX: turn first, then mirror.
            val seen = 0.2f to 0.9f
            val (x, y) = at(turn(degrees), if (isMirrored) 1f - seen.first else seen.first, seen.second)
            assertAt(seen.first, seen.second, at(surfaceToSeen, x, y))
        }
    }

    @Test
    fun `width and height change places with a quarter turn`() {
        assertEquals(listOf(false, true, false, true, true), listOf(0, 90, 180, 270, -90).map(Turns::swapsSides))
    }

    // --- The shape of the picture ---

    private fun shaped(ratio: AspectRatioPreset, vararg clips: MediaClip) =
        EditorSnapshot(clips = clips.toList(), aspectRatio = ratio, canvasConfig = CanvasConfig(ratio))

    @Test
    fun `the camera has the shape of the project`() {
        for (isSideways in listOf(false, true)) {
            assertEquals(9f / 16f, CameraFrame.aspect(shaped(AspectRatioPreset.PORTRAIT_9_16), isSideways), 0f)
            assertEquals(1f, CameraFrame.aspect(shaped(AspectRatioPreset.SQUARE_1_1), isSideways), 0f)
        }
    }

    @Test
    fun `a project without a shape takes it from the phone, and then from its first clip`() {
        assertEquals(9f / 16f, CameraFrame.aspect(shaped(AspectRatioPreset.ORIGINAL), false), 0f)
        assertEquals(16f / 9f, CameraFrame.aspect(shaped(AspectRatioPreset.ORIGINAL), true), 1e-5f)
        val clip = MediaClip(width = 720, height = 1280)
        assertEquals(9f / 16f, CameraFrame.aspect(shaped(AspectRatioPreset.ORIGINAL, clip), true), 0f)
        assertEquals(16f / 9f, CameraFrame.aspect(shaped(AspectRatioPreset.ORIGINAL, clip.copy(rotationDeg = 90)), false), 1e-5f)
    }

    @Test
    fun `shapes are cut to the pixel`() {
        assertEquals(9 to 16, CameraFrame.shape(9f / 16f))
        assertEquals(16 to 9, CameraFrame.shape(16f / 9f))
        assertEquals(4 to 5, CameraFrame.shape(4f / 5f))
        assertEquals(1 to 1, CameraFrame.shape(1f))
        val (w, h) = CameraFrame.shape(0.5437f)
        assertEquals(0.5437f, w / h.toFloat(), 0.001f)
    }

    @Test
    fun `the picture fits the screen`() {
        assertEquals(1080f to 1920f, CameraFrame.fit(9f / 16f, 1080f, 2400f))
        assertEquals(1350f to 2400f, CameraFrame.fit(9f / 16f, 1800f, 2400f))
        assertEquals(720f to 720f, CameraFrame.fit(1f, 1280f, 720f))
    }

    @Test
    fun `nothing is recorded larger than the camera can give`() {
        assertEquals(1080, CameraFrame.shortSide(VideoResolutionPreset.UHD_2160P))
        assertEquals(540, CameraFrame.shortSide(VideoResolutionPreset.SD_540P))
    }

    // --- Zoom ---

    @Test
    fun `the slider and the fingers mean the same zoom`() {
        for (ratio in listOf(0.6f, 1f, 2.5f, 8f)) assertEquals(ratio, Zoom.ratio(Zoom.share(ratio, 0.6f, 8f), 0.6f, 8f), 0.001f)
        assertEquals(0.5f, Zoom.share(2f, 1f, 4f), 1e-5f)
        assertEquals(1f, Zoom.share(99f, 1f, 4f), 0f)
        // A camera that cannot zoom.
        assertEquals(0f, Zoom.share(1f, 1f, 1f), 0f)
        assertEquals(1f, Zoom.ratio(0.7f, 1f, 1f), 0f)
    }

    @Test
    fun `zoom is said in short`() = assertEquals(listOf("1", "2.5", "0.6", "10"), listOf(1.02f, 2.46f, 0.6f, 9.96f).map(Zoom::label))

    // --- Time ---

    @Test
    fun `effects run on the time of the pictures`() {
        val clock = EffectClock()
        assertEquals(0f, clock.at(5_000_000_000L, 1f), 0f)
        assertEquals(0.5f, clock.at(5_500_000_000L, 1f), 1e-6f)
        // Pictures that were left out do not slow it down.
        assertEquals(1.0f, clock.at(6_000_000_000L, 1f), 1e-6f)
        clock.restart()
        assertEquals(0f, clock.at(7_000_000_000L, 1f), 0f)
    }

    @Test
    fun `a clip that plays faster afterwards has a slower effect`() {
        val clock = EffectClock()
        clock.at(0L, 4f)
        assertEquals(0.2f, clock.at(800_000_000L, 4f), 1e-6f)
        assertEquals(0.2f + 0.4f, clock.at(900_000_000L, 0.25f), 1e-6f)
    }

    @Test
    fun `leaving the app or another camera does not make effects jump`() {
        val clock = EffectClock()
        clock.at(0L, 1f)
        val before = clock.at(100_000_000L, 1f)
        assertEquals(before, clock.at(60_000_000_000L, 1f), 0f)
        assertEquals(before, clock.at(1_000_000_000L, 1f), 0f)
        assertEquals(before, clock.at(1_000_000_000L, 1f), 0f)
        assertEquals(before + 0.1f, clock.at(1_100_000_000L, 1f), 1e-6f)
    }

    @Test
    fun `a slow phone draws the newest picture and never piles up`() {
        val pacer = FramePacer()
        assertTrue(pacer.arrived())
        assertFalse(pacer.arrived())
        assertFalse(pacer.arrived())
        assertEquals(3, pacer.take())
        assertEquals(2L, pacer.dropped)
        assertEquals(0, pacer.take())
        assertTrue(pacer.arrived())
        assertEquals(1, pacer.take())
        assertEquals(2L, pacer.dropped)
    }

    // --- Looks ---

    private val filters = listOf(FilterPreset(FilterPreset.NONE, "None", "")) +
        listOf("warm" to 0.8f, "cold" to 1f).map { (id, strength) -> FilterPreset(id, id, id, "$id.png", strength, tintRed = 0.9f) }

    @Test
    fun `swiping goes round through all filters and None`() {
        var look = LiveLook(effect = GlEffectType.SNOW)
        val seen = List(3) { LiveLooks.next(look, filters, 1).also { look = it }.filterId }
        assertEquals(listOf("warm", "cold", FilterPreset.NONE), seen)
        assertEquals("cold", LiveLooks.next(look, filters, -1).filterId)
        assertEquals(GlEffectType.SNOW, look.effect)
        // A filter of the user's own that was deleted since.
        assertEquals("warm", LiveLooks.next(LiveLook("gone"), filters, 1).filterId)
        assertEquals(LiveLook(), LiveLooks.next(LiveLook(), emptyList(), 1))
    }

    @Test
    fun `a new choice starts at its own strength and the same choice keeps it`() {
        val warm = LiveLooks.choose(LiveLook(), filters[1])
        assertEquals(0.8f, warm.filterStrength, 0f)
        val weak = warm.copy(filterStrength = 0.2f)
        assertEquals(weak, LiveLooks.choose(weak, filters[1]))
        assertEquals(1f, LiveLooks.choose(LiveLook(effect = GlEffectType.RAIN, effectStrength = 0.1f), GlEffectType.SNOW).effectStrength, 0f)
    }

    @Test
    fun `plain means nothing at all is on`() {
        assertTrue(LiveLook().isPlain)
        assertFalse(LiveLook(filterId = "warm").isPlain)
        assertFalse(LiveLook(effect = GlEffectType.SNOW).isPlain)
        assertFalse(LiveLook(faces = FaceLook(smooth = 0.2f)).isPlain)
    }

    @Test
    fun `the camera draws with the numbers of the editor`() {
        val look = LiveLook("warm", 0.6f, GlEffectType.GLITCH, 0.4f)
        val project = EditorSnapshot(
            clips = listOf(MediaClip(path = "/a", durationMs = 1000L, width = 720, height = 1280)), selectedFilterId = "warm", filterIntensity = 0.6f,
            appliedEffects = listOf(EffectSegment(preset = EffectPreset(0, "", "", "", "", effectType = GlEffectType.GLITCH), endMs = 1000L, strength = 0.4f))
        )
        val editor = Scene(project, filters).at(0.0).single().layer
        val live = LiveLooks.layer(look, filters[1], 720, 1280, false)
        assertEquals(editor.look, live.look)
        assertEquals(editor.copy(uv = live.uv), live)
        // The texture lies with its lowest row first, and a mirror swaps its sides.
        assertEquals(0.25f to 0.9f, live.uv.x(0.25f, 0.1f) to live.uv.y(0.25f, 0.1f))
        val mirrored = LiveLooks.layer(look, filters[1], 720, 1280, true).uv
        assertEquals(0.75f to 0.9f, mirrored.x(0.25f, 0.1f) to mirrored.y(0.25f, 0.1f))
    }

    @Test
    fun `the time of the effect has its place among the numbers`() {
        val numbers = FloatArray(Layer.STRIDE)
        Layer(isMain = true, look = Layer.Look(effectSeconds = 77.5f)).pack(numbers, 0, 5, null, 6, 1f, 1f)
        assertEquals(LiveLooks.EFFECT_SECONDS, numbers.indexOfFirst { it == 77.5f })
        assertEquals(5f, numbers[1], 0f)
    }

    @Test
    fun `every effect that the tray shows is one that the engine draws`() {
        val listed = EffectGroup.entries.flatMap { it.types.toList() }
        assertEquals(GlEffectType.entries.toSet() - GlEffectType.NONE, listed.toSet())
        assertEquals(listed.size, listed.toSet().size)
    }

    // --- The clip in the editor ---

    @Test
    fun `a clip from the camera is not filtered a second time`() {
        val project = EditorSnapshot(
            clips = listOf(MediaClip(id = "old", path = "/old", durationMs = 1000L)), selectedFilterId = "warm", filterIntensity = 0.5f,
            adjustments = ColorAdjustments(contrast = 1.3f)
        )
        val clip = MediaClip(id = "new", path = "/new", durationMs = 1000L, look = LiveLooks.forClip(project))
        val after = project.copy(clips = project.clips + clip)
        fun lookAt(p: EditorSnapshot, ms: Double) = Scene(p, filters).at(ms).single().layer.look
        assertNull(lookAt(after, 1500.0).lutAsset)
        assertEquals(1f, lookAt(after, 1500.0).contrast, 0f)
        // The other clips look as before, and the project keeps its filter.
        assertEquals(lookAt(project, 500.0), lookAt(after, 500.0))
        assertEquals("warm", after.selectedFilterId)
        // A filter chosen in the editor still works, for the whole video and for the clip alone.
        assertEquals("cold.png", lookAt(ClipLooks.setFilter(after, null, "cold", 1f), 1500.0).lutAsset)
        val own = ClipLooks.setFilter(after, "new", "cold", 1f)
        assertEquals("cold.png" to "warm.png", lookAt(own, 1500.0).lutAsset to lookAt(own, 500.0).lutAsset)
    }

    @Test
    fun `in a project without colours the clip goes along with the whole video`() {
        assertNull(LiveLooks.forClip(EditorSnapshot()))
        assertEquals(ClipLook(), LiveLooks.forClip(EditorSnapshot(adjustments = ColorAdjustments(warmth = 0.1f))))
    }

    // --- Recording ---

    @Test
    fun `room for a clip counts its speed`() {
        assertEquals(20_000L, RecordingRules.roomMs(10_000L, 30_000L, 1f))
        // Recorded for 2x, a clip can be twice as long.
        assertEquals(40_000L, RecordingRules.roomMs(10_000L, 30_000L, 2f))
        assertEquals(5_000L, RecordingRules.roomMs(10_000L, 30_000L, 0.25f))
        assertEquals(20_000L, RecordingRules.onTimeline(40_000L, 2f))
    }

    @Test
    fun `a full video has no room`() {
        assertEquals(0L, RecordingRules.roomMs(30_000L, 30_000L, 1f))
        assertEquals(0L, RecordingRules.roomMs(29_900L, 30_000L, 4f))
        // The longest length was made shorter afterwards.
        assertEquals(0L, RecordingRules.roomMs(45_000L, 15_000L, 1f))
        assertNotEquals(0L, RecordingRules.roomMs(29_700L, 30_000L, 1f))
    }

    @Test
    fun `what was recorded is kept however it ended`() {
        assertEquals(RecordingEnd.DONE, RecordingEnd.of(Finalize.ERROR_NONE, true))
        assertEquals(RecordingEnd.DONE, RecordingEnd.of(Finalize.ERROR_DURATION_LIMIT_REACHED, true))
        assertEquals(RecordingEnd.CUT_SHORT, RecordingEnd.of(Finalize.ERROR_SOURCE_INACTIVE, true))
        assertEquals(RecordingEnd.TOO_SHORT, RecordingEnd.of(Finalize.ERROR_SOURCE_INACTIVE, false))
        assertEquals(RecordingEnd.TOO_SHORT, RecordingEnd.of(Finalize.ERROR_NO_VALID_DATA, false))
        assertEquals(RecordingEnd.STORAGE_FULL, RecordingEnd.of(Finalize.ERROR_INSUFFICIENT_STORAGE, true))
        assertEquals("the pictures before that are in the file", RecordingEnd.CUT_SHORT, RecordingEnd.of(Finalize.ERROR_ENCODING_FAILED, true))
        assertEquals(RecordingEnd.CUT_SHORT, RecordingEnd.of(Finalize.ERROR_UNKNOWN, true))
        assertEquals(RecordingEnd.FAILED, RecordingEnd.of(Finalize.ERROR_ENCODING_FAILED, false))
        assertEquals(RecordingEnd.FAILED, RecordingEnd.of(Finalize.ERROR_NONE, false))
    }

    @Test
    fun `a phone that never drew gets the plain camera at once, a lost context a second chance`() {
        assertEquals(Rescue.GO_PLAIN, Rescue.after(0, 0))
        assertEquals(Rescue.START_AGAIN, Rescue.after(5_000, 0))
        assertEquals(Rescue.START_AGAIN, Rescue.after(5_000, 1))
        assertEquals(Rescue.GO_PLAIN, Rescue.after(5_000, 2))
    }

    @Test
    fun `the person is told why there is no picture`() {
        assertEquals(CameraNeed.PERMISSION, cameraNeed(false, false, CameraStatus.OPEN))
        assertEquals(CameraNeed.PERMISSION_IN_SETTINGS, cameraNeed(false, true, CameraStatus.STARTING))
        assertNull(cameraNeed(true, true, CameraStatus.STARTING))
        assertNull(cameraNeed(true, false, CameraStatus.OPEN))
        assertEquals(CameraNeed.BUSY, cameraNeed(true, false, CameraStatus.BUSY))
        assertEquals(CameraNeed.BROKEN, cameraNeed(true, false, CameraStatus.BROKEN))
    }
}
