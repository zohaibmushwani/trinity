package com.trinity.sample

import com.trinity.sample.camera.FaceEffects
import com.trinity.sample.camera.FaceLook
import com.trinity.sample.camera.FaceMap
import com.trinity.sample.camera.FacePicture
import com.trinity.sample.camera.FacePose
import com.trinity.sample.camera.FaceTracker
import com.trinity.sample.camera.FoundFaces
import com.trinity.sample.camera.Makeup
import com.trinity.sample.camera.MakeupMesh
import com.trinity.sample.camera.SkinMask
import com.trinity.sample.camera.StickerMesh
import com.trinity.sample.camera.TrackedFace
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where a face is, frame by frame, when the finder is late and shaky. */
class FaceTrackerTest {
    private val tracker = FaceTracker()
    private val found = FoundFaces()
    private val random = Random(1)

    private fun pose(x: Float = 0.5f, y: Float = 0.8f, size: Float = 0.4f, roll: Float = 0f, yaw: Float = 0f, pitch: Float = 0f) = FacePose().also {
        it.x = x; it.y = y; it.size = size; it.roll = roll; it.yaw = yaw; it.pitch = pitch
        it.turn()
    }

    private fun find(ms: Long, nowMs: Long, poses: List<FacePose>, noise: Float = 0f) {
        found.count = poses.size
        found.timeNs = ms * MS
        poses.forEachIndexed { i, pose ->
            val points = FacePicture.drawnPoints(pose)
            for (k in points.indices) found.points[i][k] = points[k] + (random.nextFloat() * 2 - 1) * noise
        }
        tracker.add(found, nowMs * MS)
    }

    /** Runs [seconds] at 30 frames a second with answers that are [lateMs] old, and calls [each] after every frame. */
    private fun follow(seconds: Float, lateMs: Long, noise: Float = 0f, truth: (Float) -> FacePose, each: (Long) -> Unit) {
        val answers = ArrayDeque<Long>()
        for (frame in 0 until (seconds * 30).toInt()) {
            val now = 1000 + frame * 1000L / 30
            while (answers.isNotEmpty() && answers.first() + lateMs <= now) {
                val at = answers.removeFirst()
                find(at, now, listOf(truth(at / 1000f)), noise)
            }
            answers += now
            tracker.moveTo(now * MS)
            if (tracker.hasFace) each(now)
        }
    }

    @Test
    fun aPoseIsReadBackFromItsPoints() {
        for (roll in listOf(-3f, -1.2f, 0f, 0.5f, 3f)) for (yaw in listOf(-0.9f, 0f, 0.7f)) for (pitch in listOf(-0.5f, 0f, 0.4f)) {
            val got = FacePose()
            assertTrue(got.measure(FacePicture.drawnPoints(pose(0.3f, 1.1f, 0.2f, roll, yaw, pitch))))
            assertEquals(0.2f, got.size, 1e-3f)
            assertEquals(roll, got.roll, 0.01f)
            assertEquals(yaw, got.yaw, 0.01f)
            assertEquals(pitch, got.pitch, 0.01f)
            assertEquals(0.3f, got.x, 0.02f)
        }
    }

    @Test
    fun pointsThatAreNoFaceAreRefused() {
        assertFalse(FacePose().measure(FloatArray(FaceMap.COUNT * 3)))
        assertFalse(FacePose().measure(FloatArray(FaceMap.COUNT * 3) { Float.NaN }))
        found.count = 1
        found.points[0].fill(0.5f)
        tracker.add(found, 0L)
        assertFalse(tracker.hasFace)
    }

    @Test
    fun aHeadAtRestDoesNotShake() {
        val rest = pose()
        val x = mutableListOf<Float>()
        val roll = mutableListOf<Float>()
        // Half a percent of the face: more than the finder shakes.
        follow(3f, 66, noise = 0.002f, truth = { rest }) { now -> if (now > 2000) { x += tracker.faces[0].pose.x; roll += tracker.faces[0].pose.roll } }
        val steps = x.zipWithNext { a, b -> abs(a - b) }
        assertTrue("shakes by ${steps.max()}", steps.max() < 0.0007f)
        assertTrue("wanders by ${x.max() - x.min()}", x.max() - x.min() < 0.0025f)
        assertTrue(roll.max() - roll.min() < 0.015f)
    }

    @Test
    fun aMovingHeadIsNotLeftBehind() {
        // Half a face to each side and back, once in 1.6 seconds: quick for a selfie.
        val truth = { t: Float -> pose(x = 0.5f + 0.2f * sin(2 * PI * t / 1.6).toFloat()) }
        for (late in listOf(33L, 66L, 100L)) {
            tracker.clear()
            val mine = mutableListOf<Float>()
            val plain = mutableListOf<Float>()
            follow(4f, late, noise = 0.001f, truth = truth) { now ->
                if (now < 2000) return@follow
                mine += abs(tracker.faces[0].pose.x - truth(now / 1000f).x) / 0.4f
                plain += abs(truth((now - late) / 1000f).x - truth(now / 1000f).x) / 0.4f
            }
            println("late $late ms: off by ${mine.average()} of a face, at most ${mine.max()}; without looking ahead ${plain.average()}")
            assertTrue("$late ms: ${mine.average()}", mine.average() < plain.average() * 0.6)
        }
    }

    @Test
    fun itDoesNotFlyOnWhenAHeadStops() {
        val truth = { t: Float -> pose(x = 0.3f + 0.4f * (t - 1f).coerceIn(0f, 1f)) }
        var most = 0f
        follow(3f, 66, truth = truth) { most = maxOf(most, tracker.faces[0].pose.x) }
        assertTrue("goes ${(most - 0.7f) / 0.4f} of a face too far", most < 0.7f + 0.4f * 0.12f)
        assertEquals(0.7f, tracker.faces[0].pose.x, 0.004f)
    }

    @Test
    fun aHeadCanTurnOverWithoutASpin() {
        val truth = { t: Float -> pose(roll = 2.6f + (t - 1f) * 0.8f) }
        follow(1.5f, 33, truth = truth) { now ->
            if (now > 1200) assertEquals(1f, kotlin.math.cos(tracker.faces[0].pose.roll - truth(now / 1000f).roll), 0.02f)
        }
    }

    @Test
    fun idsStayWhenFacesComeInAnotherOrder() {
        val left = pose(x = 0.25f, size = 0.25f)
        val right = pose(x = 0.75f, size = 0.3f)
        find(0, 30, listOf(left, right)); tracker.moveTo(30 * MS)
        val ids = tracker.faces.take(2).map { it.id }
        assertEquals(2, ids.toSet().size)
        for (i in 1..10L) {
            find(i * 33, i * 33 + 30, if (i % 2 == 0L) listOf(left, right) else listOf(right, left))
            tracker.moveTo((i * 33 + 30) * MS)
            assertEquals(0.25f, tracker.faces.first { it.id == ids[0] }.pose.x, 0.02f)
            assertEquals(0.75f, tracker.faces.first { it.id == ids[1] }.pose.x, 0.02f)
        }
    }

    @Test
    fun aFourthFaceIsLeftOut() {
        for (ms in listOf(0L, 33L)) { find(ms, ms, List(3) { pose(x = 0.2f + it * 0.3f, size = 0.2f) }); tracker.moveTo(ms * MS) }
        assertEquals(3, tracker.faces.count { !it.isFree })
        find(66, 66, listOf(pose(x = 0.2f, y = 1.6f, size = 0.2f)))
        tracker.moveTo(66 * MS)
        assertEquals(3, tracker.faces.count { !it.isFree })
    }

    @Test
    fun oneMissDoesNotFlickerButALostFaceIsGoneSoon() {
        var ms = 0L
        fun step(isSeen: Boolean) {
            find(ms, ms + 30, if (isSeen) listOf(pose()) else emptyList())
            tracker.moveTo((ms + 30) * MS)
            ms += 33
        }
        repeat(10) { step(true) }
        val id = tracker.faces[0].id
        assertEquals(1f, tracker.faces[0].alpha, 0f)
        step(false)
        assertEquals("one miss", 1f, tracker.faces[0].alpha, 0f)
        step(true)
        assertEquals(id, tracker.faces[0].id)
        val fading = mutableListOf<Float>()
        while (tracker.hasFace && ms < 3000) { step(false); fading += tracker.faces[0].alpha }
        assertTrue("gone after ${fading.size} frames", fading.size in 3..8)
        assertEquals("only ever fainter", fading.sortedDescending(), fading)
        step(true)
        assertTrue("a new face", tracker.faces[0].id != id)
        assertTrue("fades in", tracker.faces[0].alpha < 1f)
    }

    @Test
    fun theMouthOpensAndTheHeadStaysTheSameSize() {
        for (i in 0..20L) {
            found.count = 1
            found.timeNs = i * 33 * MS
            FacePicture.drawnPoints(pose(), mouth = 1f).copyInto(found.points[0])
            tracker.add(found, i * 33 * MS)
            tracker.moveTo(i * 33 * MS)
        }
        assertTrue(tracker.faces[0].mouth > 0.9f)
        assertEquals(0.4f, tracker.faces[0].pose.size, 0.002f)
        assertEquals(0f, tracker.faces[0].pose.pitch, 0.01f)
    }

    @Test
    fun stickersSitWhereTheyBelong() {
        val pose = pose(x = 0.4f, y = 0.7f, size = 0.3f, roll = 0.6f)
        val points = FacePicture.drawnPoints(pose)
        val face = FacePicture.still(points)
        val mesh = StickerMesh()
        for (effect in FaceEffects.all) for (second in 0..20) {
            mesh.clear()
            mesh.add(effect, face, second * 0.37f, 1f, 16 / 9f)
            assertTrue(effect.id, mesh.corners in 6..StickerMesh.MOST_CORNERS / FoundFaces.MAX)
            for (i in 0 until mesh.corners) {
                // Nothing flies further off than one and a half faces.
                val away = hypot(mesh.places[i * 2] - 0.4f, mesh.places[i * 2 + 1] * 16 / 9f - 0.7f) / 0.3f
                assertTrue("${effect.id} $away", away < 1.9f)
                assertTrue(mesh.tones[i * 2] in 0f..1f && mesh.tones[i * 2 + 1] in 0f..1f)
                assertTrue(mesh.pictures[i * 2] in 0f..1f && mesh.pictures[i * 2 + 1] in 0f..1f)
            }
        }
    }

    @Test
    fun nothingRunsOverWithThreeFaces() {
        val faces = List(3) { FacePicture.still(FacePicture.drawnPoints(pose(x = 0.2f + 0.3f * it, size = 0.2f))) }
        val mesh = StickerMesh()
        for (effect in FaceEffects.all) {
            mesh.clear()
            val counts = faces.map { val before = mesh.corners; mesh.add(effect, it, 1f, 1f, 1f); mesh.corners - before }
            assertEquals("${effect.id}: all three get everything", 1, counts.toSet().size)
        }
        val mask = SkinMask()
        faces.forEach { mask.addFace(it, 1f) }
        faces.forEach { mask.addHoles(it, 1f) }
        assertEquals(3 * 84 * 9, mask.count)
    }

    @Test
    fun onlyTheNearArmOfTheGlassesIsSeen() {
        fun armSeen(yaw: Float): Float {
            val mesh = StickerMesh()
            mesh.add(FaceEffects.find("sunglasses")!!, FacePicture.still(FacePicture.drawnPoints(pose(yaw = yaw))), 1f, 1f, 1f)
            // The left arm comes first.
            return if (mesh.corners == 0) 0f else mesh.tones[0]
        }
        assertEquals("hidden from the front", 0f, armSeen(0f), 0.01f)
        assertEquals("hidden on the far side", 0f, armSeen(0.6f), 0.01f)
        assertTrue("seen on the near side", armSeen(-0.6f) > 0.9f)
    }

    private companion object {
        const val MS = 1_000_000L
    }

    @Test
    fun makeupStaysOnTheFacesAndSuitsTheirSkin() {
        val poses = listOf(pose(0.25f, 0.5f, 0.2f), pose(0.75f, 0.5f, 0.2f, 0.5f, 0.5f), pose(0.5f, 1.3f, 0.25f, 3f))
        for (skin in listOf(floatArrayOf(0.9f, 0.75f, 0.62f, 0.8f, 0.5f, 0.48f), floatArrayOf(0.3f, 0.17f, 0.11f, 0.3f, 0.15f, 0.13f), FloatArray(6))) {
            for (i in poses.indices) skin.copyInto(found.colors[i])
            repeat(20) { find(1000L + it * 33, 1000L + it * 33, poses); tracker.moveTo((1000L + it * 33) * MS) }
            for (makeup in Makeup.all) {
                val mesh = MakeupMesh()
                for (face in tracker.faces) if (face.alpha > 0f) mesh.add(makeup, face, 1f, 16 / 9f)
                assertTrue(mesh.count > 0 && mesh.count % 9 == 0)
                val one = mesh.count
                for (i in 0 until one) {
                    val at = i * MakeupMesh.SIZE
                    val x = mesh.corners[at]
                    val y = mesh.corners[at + 1] * 16 / 9f
                    assertTrue("$x $y is far from every face", poses.any { hypot(x - it.x, y - it.y) < it.size })
                    assertTrue(mesh.corners[at + 2] in 0f..1f)
                    for (c in 4..6) assertTrue("${makeup.id} ${mesh.corners[at + c]}", mesh.corners[at + c] in 0f..2f)
                }
                mesh.clear()
                for (face in tracker.faces) if (face.alpha > 0f) mesh.add(makeup, face, 0f, 16 / 9f)
                assertEquals(one, mesh.count)
                for (i in 0 until one) for (c in 4..6) assertEquals("no strength changes nothing", 1f, mesh.corners[i * MakeupMesh.SIZE + c], 0f)
            }
        }
    }

    @Test
    fun whatCountsAsALook() {
        assertFalse(FaceLook().isOn)
        assertFalse(FaceLook(makeupStrength = 1f).isOn)
        for (look in listOf(FaceLook("cat"), FaceLook(smooth = 0.1f), FaceLook(bright = 0.1f), FaceLook(makeupId = "rose"))) assertTrue(look.isOn)
        assertEquals(Makeup.all.size, Makeup.all.map { it.id }.toSet().size)
        assertEquals(null, Makeup.find("gone"))
    }

    @Test
    fun aFaceThatIsFoundOnlyNowAndThenDoesNotFlash() {
        for ((yaw, most) in listOf(0f to 1, 1.1f to 4)) for (row in 1..most) {
            tracker.clear()
            for (step in 0 until 60) {
                val now = 1000L + step * 33
                find(now, now, if (step % (row + 2) < row) listOf(pose(yaw = yaw)) else emptyList())
                tracker.moveTo(now * MS)
                assertTrue("yaw $yaw, $row in a row", tracker.faces.all { it.isFree || it.alpha == 0f })
            }
        }
        // One that stays is shown, also from the side.
        repeat(20) { find(9000L + it * 33, 9000L + it * 33, listOf(pose(yaw = 1.1f))); tracker.moveTo((9000L + it * 33) * MS) }
        assertEquals(1f, tracker.faces.maxOf { it.alpha }, 0f)
    }

    @Test
    fun theSkinOfATurnedHeadHasOneEdge() {
        for (yaw in listOf(-1.1f, -0.6f, 0f, 0.8f)) {
            val face = seen(pose(0.5f, 0.8f, 0.4f, 0.3f, yaw))
            val mask = SkinMask()
            mask.addFace(face, 1f)
            assertTrue(mask.count > 0 && mask.count % 9 == 0)
            // The middle of the cheek that is seen, and the nose, are inside; the middle triangles go round once.
            val at = if (yaw > 0f) FaceMap.RIGHT_CHEEK else FaceMap.LEFT_CHEEK
            val x = face.pose.pictureX(face.head[at * 3], face.head[at * 3 + 1], face.head[at * 3 + 2])
            val y = face.pose.pictureY(face.head[at * 3], face.head[at * 3 + 1], face.head[at * 3 + 2])
            var around = 0
            for (i in 0 until mask.count step 3) if (isIn(mask.corners, i, x, y)) around++
            assertEquals("yaw $yaw", 1, around)
        }
    }

    @Test
    fun makeupOnTheFarSideIsNotSeen() {
        val face = seen(pose(yaw = 1.1f))
        val mesh = MakeupMesh()
        mesh.add(Makeup.all[0], face, 1f, 1f)
        fun strongest(left: Boolean) = (0 until mesh.count).filter { mesh.corners[it * MakeupMesh.SIZE + 3] == MakeupMesh.ON_LASHES }
            .let { it.chunked(it.size / 2) }.let { if (left) it.first() else it.last() }.maxOf { mesh.corners[it * MakeupMesh.SIZE + 2] }
        assertTrue("the far eye", strongest(left = true) < 0.5f)
        assertTrue("the near eye", strongest(left = false) > 0.9f)
    }

    private fun seen(pose: FacePose): TrackedFace {
        repeat(30) { find(1000L + it * 33, 1000L + it * 33, listOf(pose)); tracker.moveTo((1000L + it * 33) * MS) }
        return tracker.faces.first { !it.isFree }
    }

    private fun isIn(corners: FloatArray, i: Int, x: Float, y: Float): Boolean {
        fun side(a: Int, b: Int): Boolean {
            val ax = corners[a * 3]; val ay = corners[a * 3 + 1]
            return (corners[b * 3] - ax) * (y - ay) - (corners[b * 3 + 1] - ay) * (x - ax) > 0
        }
        return side(i, i + 1) == side(i + 1, i + 2) && side(i + 1, i + 2) == side(i + 2, i)
    }
}
