package com.trinity.sample

import com.trinity.sample.data.model.CanvasConfig
import com.trinity.sample.data.model.CanvasScaleMode
import com.trinity.sample.data.model.ClipLook
import com.trinity.sample.data.model.CropArea
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.EnterPreset
import com.trinity.sample.data.model.Framing
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.Motion
import com.trinity.sample.data.model.PipOverlayItem
import com.trinity.sample.data.model.Place
import com.trinity.sample.data.model.TextOverlayItem
import com.trinity.sample.data.model.TransitionPreset
import com.trinity.sample.data.model.AspectRatioPreset
import com.trinity.sample.domain.engine.FrameEdits
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.PicturePose
import com.trinity.sample.domain.engine.PictureSnap
import com.trinity.sample.domain.engine.Snapped
import com.trinity.sample.domain.engine.TimelineEditor
import com.trinity.sample.domain.engine.TrimEdge
import com.trinity.sample.engine.ExportPlan
import com.trinity.sample.engine.Picture
import com.trinity.sample.engine.Scene
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameEditsTest {
    private val framing = Framing(CropArea(0.5f, 0f, 1f, 1f), quarterTurns = 1, mirrorX = true)
    private val video = MediaClip(
        id = "v", path = "/v.mp4", durationMs = 6000L, width = 1920, height = 1080, framing = framing,
        place = Place(1.5f, 0.1f, -0.2f, 30f), look = ClipLook("mocha"), motion = Motion(EnterPreset.FADE)
    )
    private val photo = MediaClip(
        id = "p", path = "/p.jpg", durationMs = 3000L, width = 3000, height = 4000, isFreezeFrame = true, freezeImagePath = "/p.jpg", isMuted = true
    )
    private val project = EditorSnapshot(
        clips = listOf(video, photo), textOverlays = listOf(TextOverlayItem("t", "Hi")),
        pipOverlays = listOf(PipOverlayItem("o", "/o.jpg"))
    )
    private val clipRef = ItemRef(ItemKind.CLIP, "v")
    private fun scene(p: EditorSnapshot) = Scene(p, emptyList())
    private fun Scene.main(at: Double) = at(at).filter { it.layer.isMain }

    // --- What the preview and the saved video show ---

    @Test
    fun `a cropped, turned and mirrored clip reaches the picture as it was set`() {
        val item = scene(project).at(1000.0).first()
        // 1920x1080 turned is 1080x1920, and half of its width is kept.
        assertEquals(540f, item.layer.width, 0.5f)
        assertEquals(1920f, item.layer.height, 0.5f)
        assertEquals(1.5f, item.layer.scale, 1e-4f)
        assertEquals(0.6f, item.layer.x, 1e-4f)
        assertEquals(0.3f, item.layer.y, 1e-4f)
        assertEquals(30f, item.layer.rotation, 1e-4f)
        // The top left on screen is the right end of the kept half: the top left of the source.
        assertEquals(0f, item.layer.uv.x(0f, 0f), 1e-4f)
        assertEquals(0f, item.layer.uv.y(0f, 0f), 1e-4f)
        // The top right on screen is the middle of the turned picture.
        assertEquals(0.5f, item.layer.uv.y(1f, 0f), 1e-4f)
    }

    @Test
    fun `a photo clip is drawn as a picture and may be cropped too`() {
        val cropped = FrameEdits.frame(project, ItemRef(ItemKind.CLIP, "p"), Framing(CropArea(0f, 0f, 1f, 0.5f)), 1, 1)
        val item = scene(cropped).at(7000.0).first()
        assertEquals(Picture.Image("/p.jpg"), item.picture)
        assertEquals(3000f, item.layer.width, 0.5f)
        assertEquals(2000f, item.layer.height, 0.5f)
        // The size of a loaded picture is only known then, so its framing goes along.
        assertEquals(CropArea(0f, 0f, 1f, 0.5f), item.framing.crop)
        assertTrue(scene(project).upcoming(0.0, 9000L).none { it.path == "/p.jpg" })
    }

    @Test
    fun `a photo takes part in a transition from both sides`() {
        val p = project.copy(clips = listOf(photo.copy(id = "a", transitionAfter = TransitionPreset.SLIDE), video, photo).mapIndexed { i, c ->
            if (i == 1) c.copy(transitionAfter = TransitionPreset.ZOOM) else c
        })
        val first = scene(p).main(3000.0)
        assertEquals(2, first.size)
        assertEquals(Picture.Image("/p.jpg"), first[0].picture)
        assertEquals(TransitionPreset.SLIDE.ordinal, first[1].layer.transition)
        assertEquals(540f, first[1].layer.width, 0.5f)
        val second = scene(p).main(9000.0)
        assertEquals(TransitionPreset.ZOOM.ordinal, second[1].layer.transition)
        assertEquals(Picture.Image("/p.jpg"), second[1].picture)
    }

    @Test
    fun `a canvas in the shape of the clip follows its crop`() {
        val p = project.copy(canvasConfig = CanvasConfig(AspectRatioPreset.ORIGINAL))
        assertEquals(0.4f, ExportPlan.aspect(p), 1e-3f)
        val square = p.copy(clips = listOf(video.copy(framing = Framing(CropArea(0f, 0f, 0.5625f, 1f)))))
        assertEquals(1f, ExportPlan.aspect(square), 1e-3f)
        assertEquals(16f / 9, ExportPlan.aspect(p.copy(clips = listOf(video.copy(framing = Framing())))), 1e-3f)
    }

    // --- The timeline keeps it ---

    @Test
    fun `splitting and copying keep framing, place and colours in both parts`() {
        for (p in listOf(TimelineEditor.split(project, clipRef, 2500L, "n"), TimelineEditor.duplicate(project, clipRef, "n"))) {
            assertEquals(3, p.clips.size)
            for (part in p.clips.take(2)) {
                assertEquals(framing, part.framing)
                assertEquals(video.place, part.place)
                assertEquals(video.look, part.look)
            }
        }
        val overlay = project.copy(pipOverlays = listOf(PipOverlayItem("o", "/o.jpg", rotationDeg = 40f, framing = framing)))
        TimelineEditor.split(overlay, ItemRef(ItemKind.VIDEO_OVERLAY, "o"), 2000L, "n").pipOverlays.forEach {
            assertEquals(framing, it.framing)
            assertEquals(40f, it.rotationDeg, 0f)
        }
    }

    @Test
    fun `a photo is split and made any length`() {
        val ref = ItemRef(ItemKind.CLIP, "p")
        val split = TimelineEditor.split(project, ref, 7000L, "n")
        assertEquals(listOf(6000L, 1000L, 2000L), split.clips.map { it.effectiveDurationMs })
        assertTrue(split.clips.drop(1).all { it.isFreezeFrame && it.freezeImagePath == "/p.jpg" })
        val long = TimelineEditor.trim(project, ref, TrimEdge.END, 20_000L)
        assertEquals(23_000L, long.clips[1].effectiveDurationMs)
        assertEquals(300L, TimelineEditor.trim(project, ref, TrimEdge.END, -20_000L).clips[1].effectiveDurationMs)
    }

    // --- Adding ---

    @Test
    fun `picked files follow the others in their order`() {
        val more = listOf("x", "y", "z").map { photo.copy(id = it) }
        val p = FrameEdits.append(project, more)
        assertEquals(listOf("v", "p", "x", "y", "z"), p.clips.map { it.id })
        assertEquals(2, p.selectedClipIndex)
        assertSame(project, FrameEdits.append(project, emptyList()))
    }

    @Test
    fun `a new clip takes over what belongs to its place in the video`() {
        val before = project.copy(clips = listOf(video.copy(transitionAfter = TransitionPreset.ZOOM, transitionMs = 700L), photo))
        val p = FrameEdits.replace(before, "v", photo.copy(id = "new"))
        val got = p.clips.first()
        assertEquals("v", got.id)
        assertEquals("/p.jpg", got.path)
        assertEquals(TransitionPreset.ZOOM, got.transitionAfter)
        assertEquals(700L, got.transitionMs)
        assertEquals(video.place, got.place)
        assertEquals(video.look, got.look)
        // The crop was made for the other picture.
        assertTrue(got.framing.isDefault)
        // A photo stays as long as the clip was, so nothing after it moves.
        assertEquals(6000L, got.effectiveDurationMs)
        val asVideo = FrameEdits.replace(before, "p", video.copy(id = "new", durationMs = 9000L, trimEndMs = 9000L)).clips[1]
        assertEquals(9000L, asVideo.effectiveDurationMs)
        assertFalse(asVideo.isFreezeFrame)
        assertEquals(before, FrameEdits.replace(before, "gone", photo))
    }

    @Test
    fun `cropping an overlay from an older project keeps its real size too`() {
        val ref = ItemRef(ItemKind.VIDEO_OVERLAY, "o")
        val p = FrameEdits.frame(project, ref, framing, 800, 600)
        assertEquals(800, p.pipOverlays[0].width)
        assertEquals(framing, p.pipOverlays[0].framing)
        val known = project.copy(pipOverlays = listOf(PipOverlayItem("o", "/o.jpg", width = 40, height = 30)))
        assertEquals(40, FrameEdits.frame(known, ref, framing, 800, 600).pipOverlays[0].width)
    }

    // --- Fingers on the picture ---

    @Test
    fun `placing keeps things within reach`() {
        val far = PicturePose(5f, -3f, 90f, 20f)
        val title = FrameEdits.place(project, ItemRef(ItemKind.TEXT, "t"), far).textOverlays[0]
        assertEquals(0.98f, title.positionX, 0f)
        assertEquals(0.02f, title.positionY, 0f)
        assertEquals(4f, title.scale, 0f)
        val overlay = FrameEdits.place(project, ItemRef(ItemKind.VIDEO_OVERLAY, "o"), PicturePose(rotationDeg = 45f, scale = 0.5f)).pipOverlays[0]
        assertEquals(45f, overlay.rotationDeg, 0f)
        val clip = FrameEdits.place(project, clipRef, PicturePose(0.7f, 0.5f, 2f, 90f)).clips[0]
        assertEquals(Place(2f, 0.2f, 0f, 90f), clip.place.copy(offsetX = 0.2f))
        assertEquals(project, FrameEdits.place(project, ItemRef(ItemKind.SOUND, "s"), far))
    }

    @Test
    fun `the middle and right angles hold`() {
        val near = PictureSnap.snap(PicturePose(0.51f, 0.8f, 1.02f, 88f), 0.02f, 0.02f, turns = true, usualSize = 1f)
        assertEquals(PicturePose(0.5f, 0.8f, 1f, 90f), near.pose)
        assertTrue(near.isMiddleX && !near.isMiddleY && near.isStraight && near.isUsualSize)
        // Moving a slanted title does not set it straight.
        assertEquals(3f, PictureSnap.snap(PicturePose(rotationDeg = 3f), 0.02f, 0.02f, turns = false).pose.rotationDeg, 1e-4f)
        assertEquals(20f, PictureSnap.snap(PicturePose(rotationDeg = 380f), 0.02f, 0.02f, turns = true).pose.rotationDeg, 1e-3f)
        assertEquals(180f, kotlin.math.abs(PictureSnap.snap(PicturePose(rotationDeg = 539f), 0.02f, 0.02f, turns = true).pose.rotationDeg), 1e-3f)
    }

    @Test
    fun `the phone ticks once for each hold`() {
        val free = Snapped(PicturePose())
        val middle = free.copy(isMiddleX = true)
        assertTrue(middle.holdsMoreThan(free))
        assertFalse(middle.holdsMoreThan(middle))
        assertFalse(free.holdsMoreThan(middle))
        assertTrue(middle.copy(isMiddleY = true).holdsMoreThan(middle))
    }

    @Test
    fun `the spot between two fingers stays between them`() {
        // A canvas twice as wide as high. The fingers are to the right of the middle.
        val zoomed = PictureSnap.moved(PicturePose(), 0.75f, 0.5f, 0f, 0f, 2f, 0f, 2f)
        assertEquals(0.25f, zoomed.x, 1e-4f)
        assertEquals(2f, zoomed.scale, 0f)
        val turned = PictureSnap.moved(PicturePose(), 0.75f, 0.5f, 0.1f, 0f, 1f, 90f, 2f)
        // The middle was half a height to the left of the fingers and is now that far above them.
        assertEquals(0.85f, turned.x, 1e-4f)
        assertEquals(0f, turned.y, 1e-4f)
        assertEquals(90f, turned.rotationDeg, 0f)
    }

    @Test
    fun `a clip cannot be pushed out of sight`() {
        assertEquals(1f, PictureSnap.kept(PicturePose(4f, 0.5f), 0.4f, 1f).x, 0f)
        // A wide clip that fills a tall canvas can be moved along its whole width.
        assertEquals(0.5f + 1.58f, PictureSnap.kept(PicturePose(9f, 0.5f), 3.16f, 1f).x, 1e-3f)
        assertEquals(0f, PictureSnap.kept(PicturePose(0.5f, -9f), 3.16f, 1f).y, 0f)
    }

    @Test
    fun `a clip whose sound this phone cannot play stays silent in the place of another`() {
        val heard = FrameEdits.replace(project, "v", video.copy(id = "new")).clips.first { it.id == "v" }
        assertEquals(project.clips.first { it.id == "v" }.isMuted, heard.isMuted)
        assertTrue(FrameEdits.replace(project, "v", video.copy(id = "new", isMuted = true)).clips.first { it.id == "v" }.isMuted)
    }

    @Test
    fun `show all with a photo behind reaches the picture`() {
        val p = project.copy(canvasConfig = CanvasConfig(scaleMode = CanvasScaleMode.FIT, backgroundImagePath = "/b.jpg"))
        assertEquals("/b.jpg", scene(p).at(0.0).first().layer.look.backgroundImage)
    }
}
