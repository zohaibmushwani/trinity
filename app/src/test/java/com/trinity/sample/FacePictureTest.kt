package com.trinity.sample

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.trinity.sample.camera.FaceEffects
import com.trinity.sample.camera.FacePicture
import com.trinity.sample.camera.FacePose
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Draws every effect on a drawn face. The pictures are looked at by a person. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FacePictureTest {
    @Test
    fun theDrawings() {
        for (effect in FaceEffects.all) {
            val sheet = effect.sheet.paint()
            val shown = Bitmap.createBitmap(1024, 1024, Bitmap.Config.ARGB_8888)
            Canvas(shown).apply { drawColor(Color.rgb(150, 130, 140)); drawBitmap(sheet, 0f, 0f, null) }
            shown.write("face_art_${effect.id}")
        }
    }

    @Test
    fun onAFace() = grid("face_straight", 5, FaceEffects.all.map { it.id to FacePose().apply { x = 0.5f; y = 0.62f; size = 0.4f } })

    @Test
    fun turnedAndTilted() = grid("face_turned", 5, FaceEffects.all.mapIndexed { i, effect ->
        effect.id to FacePose().apply {
            x = 0.5f; y = 0.62f; size = 0.4f
            roll = if (i % 2 == 0) 0.45f else -0.4f
            yaw = if (i % 3 == 0) 0.6f else -0.6f
            pitch = if (i % 2 == 0) 0.2f else -0.2f
        }
    })

    private fun grid(name: String, columns: Int, cells: List<Pair<String, FacePose>>) {
        val w = 360
        val h = 460
        val all = Bitmap.createBitmap(w * columns, h * ((cells.size + columns - 1) / columns), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(all)
        cells.forEachIndexed { i, (id, pose) ->
            canvas.save()
            canvas.translate((i % columns * w).toFloat(), (i / columns * h).toFloat())
            canvas.clipRect(0, 0, w, h)
            canvas.drawColor(if (i % 2 == 0) Color.rgb(96, 110, 134) else Color.rgb(140, 120, 116))
            pose.turn()
            val points = FacePicture.drawnPoints(pose, mouth = if (id == "dog") 0.8f else 0f)
            FacePicture.drawFace(canvas, points, pose, w.toFloat())
            FacePicture.wear(canvas, FaceEffects.find(id)!!, FacePicture.still(points), 41.05f, w, h)
            canvas.restore()
        }
        all.write(name)
    }
}

internal fun Bitmap.write(name: String) {
    val file = File("build/reports/visual_tests").apply { mkdirs() }.resolve("$name.png")
    file.outputStream().use { compress(Bitmap.CompressFormat.PNG, 95, it) }
}
