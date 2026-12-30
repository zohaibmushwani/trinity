package com.trinity.sample

import android.graphics.Bitmap
import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.trinity.sample.data.model.CanvasScaleMode
import com.trinity.sample.data.model.CropArea
import com.trinity.sample.data.model.Framing
import com.trinity.sample.data.model.KeyframeItem
import com.trinity.sample.data.model.TransitionPreset
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.domain.engine.PicturePose
import com.trinity.sample.ui.viewmodel.StudioViewModel
import com.trinity.sample.ui.viewmodel.importMedia
import com.trinity.sample.ui.viewmodel.placeOnPicture
import com.trinity.sample.ui.viewmodel.replaceClip
import com.trinity.sample.ui.viewmodel.resetPlace
import com.trinity.sample.ui.viewmodel.setBackgroundColours
import com.trinity.sample.ui.viewmodel.setBackgroundPhoto
import com.trinity.sample.ui.viewmodel.setFraming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowContentResolver
import java.io.File
import java.time.Duration

/** Picking files and moving pictures, as the screens do it: one pick or one gesture is one Undo. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TrinityApp::class, shadows = [NoEngine::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FrameActionsTest {
    private val app: TrinityApp = ApplicationProvider.getApplicationContext()
    private val model = StudioViewModel(app)
    private val project get() = model.uiState.value.project

    private fun photo(name: String, width: Int, height: Int, isBroken: Boolean = false): Uri {
        val bytes = java.io.ByteArrayOutputStream().also { Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 90, it) }
        val uri = Uri.parse("content://media/$name")
        shadowOf(app.contentResolver).registerInputStreamSupplier(uri) { (if (isBroken) "nothing".toByteArray() else bytes.toByteArray()).inputStream() }
        ShadowContentResolver.registerProviderInternal("media", Types)
        return uri
    }

    private object Types : android.content.ContentProvider() {
        override fun onCreate() = true
        override fun getType(uri: Uri) = "image/jpeg"
        override fun query(uri: Uri, p: Array<String>?, s: String?, a: Array<String>?, o: String?) = null
        override fun insert(uri: Uri, v: android.content.ContentValues?) = null
        override fun delete(uri: Uri, s: String?, a: Array<String>?) = 0
        override fun update(uri: Uri, v: android.content.ContentValues?, s: String?, a: Array<String>?) = 0
    }

    private fun waitFor(what: () -> Boolean) {
        repeat(300) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(5))
            if (what()) return
            Thread.sleep(10)
        }
        throw AssertionError("Did not happen: ${model.uiState.value}")
    }

    private fun pick(vararg uris: Uri) {
        var ok: Boolean? = null
        model.importMedia(uris.toList()) { ok = it }
        waitFor { ok != null }
    }

    @Test
    fun `several photos come in in their order and leave with one Undo`() {
        pick(photo("a", 40, 30), photo("b", 30, 60), photo("c", 50, 50))
        assertEquals(listOf(40 to 30, 30 to 60, 50 to 50), project.clips.map { it.width to it.height })
        assertTrue(project.clips.all { it.isFreezeFrame && File(it.path).exists() })
        assertEquals(9000L, project.totalDurationMs)
        assertNull(model.uiState.value.statusToast)
        model.undo()
        assertEquals(0, project.clips.size)
        assertFalse(model.uiState.value.canUndo)
    }

    @Test
    fun `files that cannot be read are counted and the others are added`() {
        pick(photo("a", 40, 30), photo("bad", 1, 1, isBroken = true), photo("b", 30, 60), photo("bad2", 1, 1, isBroken = true))
        assertEquals(2, project.clips.size)
        assertEquals("2 of 4 could not be added", model.uiState.value.statusToast)
        pick(photo("bad", 1, 1, isBroken = true))
        assertEquals(2, project.clips.size)
        assertEquals("This file could not be added", model.uiState.value.statusToast)
        assertFalse(model.uiState.value.isImporting)
    }

    @Test
    fun `replacing keeps the place in the video and the selection`() {
        pick(photo("a", 40, 30), photo("b", 30, 60))
        val first = project.clips[0]
        model.setTransition(first.id, TransitionPreset.ZOOM)
        model.select(ItemRef(ItemKind.CLIP, first.id))
        model.replaceClip(first.id, photo("c", 70, 70))
        waitFor { project.clips[0].width == 70 }
        assertEquals(TransitionPreset.ZOOM, project.clips[0].transitionAfter)
        assertEquals(first.id, model.uiState.value.selection?.id)
        model.undo()
        assertEquals(40, project.clips[0].width)
    }

    @Test
    fun `one gesture is one Undo and Reset is another`() {
        pick(photo("a", 40, 30))
        val ref = ItemRef(ItemKind.CLIP, project.clips[0].id)
        for (i in 1..5) model.placeOnPicture(ref, PicturePose(0.5f + i / 20f, 0.5f, 1f + i / 10f, 0f))
        model.endGesture()
        assertEquals(1.5f, project.clips[0].place.scale, 1e-4f)
        model.resetPlace(ref)
        assertEquals(1f, project.clips[0].place.scale, 0f)
        model.undo()
        assertEquals(1.5f, project.clips[0].place.scale, 1e-4f)
        model.undo()
        assertEquals(1f, project.clips[0].place.scale, 0f)
        assertEquals(1, project.clips.size)
    }

    @Test
    fun `a clip with keyframes changes at the playhead`() {
        pick(photo("a", 40, 30))
        val id = project.clips[0].id
        model.editClip(id) { it.copy(keyframes = listOf(KeyframeItem("k", 2000L, opacity = 0.5f))) }
        model.placeOnPicture(ItemRef(ItemKind.CLIP, id), PicturePose(0.7f, 0.5f, 2f, 15f))
        val clip = project.clips[0]
        assertEquals(listOf(0L, 2000L), clip.keyframes.map { it.timeOffsetMs })
        assertEquals(2f, clip.keyframes[0].scale, 0f)
        assertEquals(0.2f, clip.keyframes[0].offsetX, 1e-4f)
        // Moving does not change how see-through it is.
        assertEquals(0.5f, clip.keyframes[0].opacity, 0f)
        assertEquals(1f, clip.place.scale, 0f)
    }

    @Test
    fun `done on the crop screen is one Undo, and nothing changed is none`() {
        pick(photo("a", 40, 30))
        val ref = ItemRef(ItemKind.CLIP, project.clips[0].id)
        assertFalse(model.setFraming(ref, Framing(), 40, 30))
        assertTrue(model.setFraming(ref, Framing(CropArea(0f, 0f, 0.5f, 1f), 1), 40, 30))
        model.undo()
        assertTrue(project.clips[0].framing.isDefault)
        assertEquals(1, project.clips.size)
    }

    @Test
    fun `a photo behind the video gives way to a colour`() {
        pick(photo("a", 40, 30))
        model.setBackgroundPhoto(photo("back", 20, 20))
        waitFor { project.canvasConfig.backgroundImagePath != null }
        assertEquals(CanvasScaleMode.FIT, project.canvasConfig.scaleMode)
        model.setBackgroundColours("#FFFFFF", null)
        assertNull(project.canvasConfig.backgroundImagePath)
        model.undo()
        assertNotNull(project.canvasConfig.backgroundImagePath)
    }

    @Test
    fun `an overlay photo knows its real size`() {
        pick(photo("a", 40, 30))
        model.importPipMedia(photo("over", 25, 80))
        waitFor { project.pipOverlays.isNotEmpty() }
        assertEquals(25 to 80, project.pipOverlays[0].let { it.width to it.height })
    }

    @Test
    fun `files arriving after another project was opened stay out of it`() {
        model.importMedia(listOf(photo("a", 40, 30)))
        model.startNewProject()
        waitFor { !model.uiState.value.isImporting }
        assertEquals(0, project.clips.size)
    }
}
