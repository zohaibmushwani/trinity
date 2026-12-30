package com.trinity.sample

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import com.trinity.sample.data.model.ClipLook
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.EffectPreset
import com.trinity.sample.data.model.EffectSegment
import com.trinity.sample.data.model.KeyframeItem
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.PipOverlayItem
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.data.model.StickerOverlayItem
import com.trinity.sample.data.model.TextOverlayItem
import com.trinity.sample.data.repository.SampleScenes
import java.io.File
import java.nio.file.Files

/** A project with real pictures, for looking at screens in tests. */
internal object ShellSamples {
    val files: List<File> by lazy { SampleScenes.write(Files.createTempDirectory("scenes").toFile()) }
    fun picture(scene: SampleScenes.Scene): Bitmap = SampleScenes.paint(scene, 360, 640)

    fun still(id: String, scene: Int, ms: Long) = MediaClip(
        id = id, path = files[scene].path, displayName = id, durationMs = ms, width = 720, height = 1280, isFreezeFrame = true, freezeImagePath = files[scene].path
    )

    val project by lazy {
        EditorSnapshot(
            clips = listOf(
                still("c1", 0, 5300),
                still("c2", 1, 9000).copy(
                    speed = 2f, look = ClipLook("tea"),
                    keyframes = listOf(KeyframeItem(id = "k1", timeOffsetMs = 1000), KeyframeItem(id = "k2", timeOffsetMs = 3300, scale = 1.4f), KeyframeItem(id = "k3", timeOffsetMs = 7000))
                ),
                still("c3", 2, 20_000)
            ),
            pipOverlays = listOf(PipOverlayItem(id = "p1", path = files[2].path, startMs = 4000, endMs = 12_500, width = 720, height = 1280)),
            appliedEffects = listOf(EffectSegment("e1", EffectPreset(1, "Shake", "", "", "#FFFFFF"), 7000, 10_500)),
            textOverlays = listOf(
                TextOverlayItem(id = "t1", text = "A quiet morning", startMs = 1500, endMs = 10_500), TextOverlayItem(id = "t2", text = "By the sea", startMs = 11_500, endMs = 19_000)
            ),
            stickers = listOf(StickerOverlayItem(id = "s", glyph = "🌊", label = "Wave", startMs = 9000, endMs = 13_000)),
            sounds = listOf(SoundItem(id = "m", kind = SoundKind.MUSIC, title = "Soft waves", sourceDurationMs = 60_000, trimEndMs = 34_300)),
            beatMarkersMs = List(60) { it * 560L }
        )
    }

    /** Few things on the timeline, as most projects have. */
    val simple by lazy { project.copy(pipOverlays = emptyList(), appliedEffects = emptyList(), stickers = emptyList()) }
}

/** Writes what is on the screen to build/reports/visual_tests. */
internal fun AndroidComposeTestRule<*, out ComponentActivity>.save(name: String) {
    waitForIdle()
    val view = activity.window.decorView.rootView
    val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
    view.draw(Canvas(bitmap))
    val file = File("build/reports/visual_tests").apply { mkdirs() }.resolve("$name.png")
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 95, it) }
    bitmap.recycle()
}
