package com.trinity.sample

import android.app.Application
import android.content.Context
import android.media.AudioManager
import androidx.test.core.app.ApplicationProvider
import com.trinity.sample.camera.FrameTimes
import com.trinity.sample.camera.HeardStart
import com.trinity.sample.camera.LiveSong
import com.trinity.sample.camera.SongPlan
import com.trinity.sample.camera.SongTake
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.data.model.VolumePoint
import com.trinity.sample.data.repository.SoundSource
import com.trinity.sample.domain.engine.SongGoesOn
import com.trinity.sample.domain.engine.SoundPlace
import com.trinity.sample.engine.PcmCache
import com.trinity.sample.ui.viewmodel.StudioUiState
import com.trinity.sample.ui.viewmodel.StudioViewModel
import com.trinity.sample.ui.viewmodel.addSound
import com.trinity.sample.ui.viewmodel.removeLastClip
import com.trinity.sample.ui.viewmodel.removeSongs
import com.trinity.sample.ui.viewmodel.toggleMicWithSong
import com.trinity.sample.ui.viewmodel.wantsMic
import java.io.File
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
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

/** Recording to a song: what plays, and where the clip begins afterwards. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], shadows = [NoEngine::class], instrumentedPackages = ["com.trinity.sample.engine"])
class SongRecordingTest {
    private fun song(from: Long = 10_000L, to: Long = 40_000L, at: Long = 0L, length: Long = 60_000L) =
        SoundItem(id = "song", path = "/song.mp3", title = "Song", sourceDurationMs = length, startMs = at, trimStartMs = from, trimEndMs = to)

    private fun clip(ms: Long, speed: Float = 1f) = MediaClip(path = "/c.mp4", durationMs = ms, speed = speed)
    private fun project(vararg clips: MediaClip, sounds: List<SoundItem> = listOf(song())) = EditorSnapshot(clips = clips.toList(), sounds = sounds)

    // --- What plays ---

    @Test
    fun `the first clip begins with the chosen part`() {
        val plan = SongPlan.of(project(), 1f, 30_000L)!!
        assertEquals(0L, plan.fromMs)
        assertEquals(10_000L to 30_000L, plan.clips.single().run { sourceStartMs to sourceLengthMs })
    }

    @Test
    fun `the song goes on where the last clip ended, and back when that is deleted`() {
        val one = project(clip(4_000L))
        assertEquals(4_000L, SongPlan.of(one, 1f, 30_000L)!!.fromMs)
        val two = one.copy(clips = one.clips + clip(6_000L, 2f))
        assertEquals(7_000L, SongPlan.of(two, 1f, 30_000L)!!.fromMs)
        assertEquals(4_000L, SongPlan.of(two.copy(clips = two.clips.dropLast(1)), 1f, 30_000L)!!.fromMs)
    }

    @Test
    fun `for a clip that plays faster the song plays slower`() {
        val sounds = listOf(song(at = 1_000L).copy(fadeInMs = 400L, fadeOutMs = 1_000L, envelope = listOf(VolumePoint(500L, 0.5f))))
        val fast = SongPlan.of(project(clip(4_000L), sounds = sounds), 2f, 30_000L)!!
        assertEquals(8_000L, fast.fromMs)
        fast.clips.single().run {
            assertEquals(2_000L, startMs)
            assertEquals(listOf(0.5f, 0.5f), speed.map { it.second })
            assertEquals(listOf(800L, 2_000L, 1_000L), listOf(fadeInMs, fadeOutMs, envelope.single().atMs))
            // The part of the song itself is the same.
            assertEquals(10_000L to 30_000L, sourceStartMs to sourceLengthMs)
        }
        val slow = SongPlan.of(project(clip(4_000L), sounds = sounds), 0.25f, 30_000L)!!
        assertEquals(1_000L to 4f, slow.fromMs to slow.clips.single().speed.first().second)
    }

    @Test
    fun `without music there is nothing to play`() {
        assertNull(SongPlan.of(project(sounds = emptyList()), 1f, 30_000L))
        assertNull(SongPlan.of(project(sounds = listOf(song().copy(isMuted = true))), 1f, 30_000L))
        assertNull(SongPlan.of(project().copy(isMusicMuted = true), 1f, 30_000L))
        assertNull(SongPlan.of(project(sounds = listOf(song().copy(kind = SoundKind.VOICE))), 1f, 30_000L))
        assertNull("the video is full", SongPlan.of(project(clip(30_000L)), 1f, 30_000L))
        assertNull("it was ended before on purpose", SongPlan.of(project(clip(9_000L), sounds = listOf(song(0L, 5_000L))), 1f, 30_000L))
    }

    // --- The song under a longer video ---

    @Test
    fun `a song that was cut off at the end of the video goes on, once`() {
        val before = project(clip(4_000L), sounds = listOf(song(10_000L, 14_000L).copy(fadeOutMs = 1_000L)))
        val after = SongGoesOn.until(before, 4_000L, 9_000L).sounds.single()
        assertEquals("song", after.id)
        assertEquals(listOf(0L, 10_000L, 60_000L, 1_000L), listOf(after.startMs, after.trimStartMs, after.trimEndMs, after.fadeOutMs))
    }

    @Test
    fun `a chosen part that is long enough stays as it is`() {
        val before = project(clip(4_000L))
        assertEquals(before, SongGoesOn.until(before, 4_000L, 29_000L))
    }

    @Test
    fun `a song that is over begins again with its chosen part`() {
        val before = project(clip(4_000L), sounds = listOf(song(10_000L, 16_000L).copy(fadeInMs = 300L, fadeOutMs = 500L)))
        val sounds = SongGoesOn.until(before, 4_000L, 15_000L).sounds
        assertEquals(listOf(0L, 6_000L, 12_000L), sounds.map { it.startMs })
        assertTrue(sounds.all { it.trimStartMs == 10_000L && it.trimEndMs == 16_000L })
        assertEquals("soft only at the two ends", listOf(300L to 0L, 0L to 0L, 0L to 500L), sounds.map { it.fadeInMs to it.fadeOutMs })
        assertEquals(3, sounds.map { it.id }.toSet().size)
        // The next clip begins exactly where the second round ends: it is still the part that goes round, not the rest of the song.
        val next = SongGoesOn.until(before.copy(sounds = sounds.take(2)), 12_000L, 20_000L).sounds
        assertEquals(listOf(0L, 6_000L, 12_000L, 18_000L), next.map { it.startMs })
        assertTrue(next.all { it.trimEndMs == 16_000L })
    }

    @Test
    fun `other sounds and a song that ended on purpose are left alone`() {
        val voice = song().copy(id = "voice", kind = SoundKind.VOICE)
        val ended = project(clip(9_000L), sounds = listOf(voice, song(0L, 5_000L)))
        assertEquals(ended, SongGoesOn.until(ended, 9_000L, 20_000L))
        val both = SongGoesOn.until(project(clip(5_000L), sounds = listOf(voice, song(0L, 5_000L, length = 5_000L))), 5_000L, 9_000L)
        assertEquals(voice, both.sounds.first())
        assertEquals(3, both.sounds.size)
    }

    // --- When it was heard ---

    @Test
    fun `one wrong report does not move the start`() {
        val heard = HeardStart(48_000)
        assertNull(heard.atNs)
        heard.add(5_000_000_000L, 0L)
        assertNull("nothing was heard yet", heard.atNs)
        heard.add(9_000_000_000L, 480L)
        for (i in 1..9) heard.add(1_000_000_000L + i * 20_000_000L + i % 3 * 1_000L, i * 960L)
        assertEquals(1_000_000_000.0, heard.atNs!!.toDouble(), 2_000.0)
    }

    // --- Which picture was the first ---

    /** Times as the phone hands them on, and the file that keeps [kept] of them. */
    private fun film(count: Int, everyNs: Long, jitterNs: Int = 0): LongArray {
        val times = FrameTimes()
        val random = Random(5)
        times.restart()
        repeat(count) { i -> (7_000_000_000L + i * everyNs + if (jitterNs > 0) random.nextInt(jitterNs) else 0).let { times.send(it, it + 40_000_000L) } }
        return times.taken(0L)
    }

    private fun file(sent: LongArray, kept: List<Int>) = LongArray(kept.size) { i ->
        // The file counts in ninetieths of a millisecond.
        val us = (sent[kept[i]] - sent[kept[0]]) / 1000.0
        (Math.round(us * 0.09) / 0.09).toLong()
    }

    @Test
    fun `the first picture is found although they come like clockwork`() {
        val sent = film(200, 33_333_333L)
        for (first in listOf(0, 1, 7, 23, 60)) for (length in listOf(8, 30, 90)) {
            assertEquals("$first, $length", first, FrameTimes.firstOf(file(sent, (first until first + length).toList()), sent))
        }
    }

    @Test
    fun `it is found when the encoder left some out`() {
        val sent = film(200, 16_666_667L, jitterNs = 30_000)
        assertEquals(9, FrameTimes.firstOf(file(sent, (9 until 99).filter { it % 5 != 2 && it !in 40..46 }), sent))
    }

    @Test
    fun `it says so when it cannot tell`() {
        val sent = film(50, 33_333_333L)
        assertNull(FrameTimes.firstOf(LongArray(0), sent))
        assertNull(FrameTimes.firstOf(file(sent, listOf(3, 4, 5)), sent))
        assertNull(FrameTimes.firstOf(LongArray(40) { it * 41_000L }, sent))
        assertNull(FrameTimes.firstOf(LongArray(40) { it * 33_333L }, LongArray(0)))
    }

    @Test
    fun `the marks keep the order and are not seen`() {
        val marks = List(500) { FrameTimes.mark(it) }
        assertTrue(marks.all { it in 0..700_000L })
        assertEquals(8, marks.toSet().size)
    }

    @Test
    fun `times of a camera that counts sleep are put right`() {
        val asleep = 50_000_000_000L
        // It says it does not, but the pictures would be from the future.
        val wrong = FrameTimes().apply { send(1_000_000_000L + asleep, 1_040_000_000L) }
        assertEquals(1_000_000_000L + FrameTimes.mark(0), wrong.taken(asleep).single())
        val right = FrameTimes().apply {
            isBootTime = true
            send(1_000_000_000L, 1_040_000_000L)
        }
        assertEquals(1_000_000_000L + FrameTimes.mark(0), right.taken(asleep).single())
        // The clocks are too close to see it, so the camera is believed.
        val close = FrameTimes().apply {
            isBootTime = true
            send(1_030_000_000L, 1_040_000_000L)
        }
        assertEquals(1_000_000_000L + FrameTimes.mark(0), close.taken(30_000_000L).single())
    }

    // --- The clip ---

    @Test
    fun `the clip begins where the song was heard`() {
        val sent = film(200, 33_333_333L)
        val file = file(sent, (12 until 160).toList())
        val take = SongTake(sent[12] + 240_000_000L, sent, Long.MAX_VALUE)
        assertEquals(240L, take.leadMs(file))
        val whole = clip(4_900L, 0.5f)
        take.place(whole, file, 60_000L)!!.run {
            assertEquals(240L to 4_900L, trimStartMs to trimEndMs)
            assertEquals(9_320L, effectiveDurationMs)
        }
        // Not longer than the video may be, although the recorder ran on a little.
        take.place(whole, file, 2_000L)!!.run { assertEquals(240L to 2_240L, trimStartMs to trimEndMs) }
        // A file whose picture starts later than its sound.
        assertEquals(290L, take.leadMs(LongArray(file.size) { file[it] + 50_000L }))
    }

    @Test
    fun `without marks the reports of the recorder have to do`() {
        val take = SongTake(5_200_000_000L, LongArray(0), 5_000_000_000L)
        assertEquals(200L, take.leadMs(LongArray(30) { it * 33_333L }))
        assertEquals("never before the file", 0L, SongTake(4_000_000_000L, LongArray(0), 5_000_000_000L).leadMs(LongArray(0)))
    }

    @Test
    fun `stopped before the song was heard there is no clip`() {
        assertNull(SongTake(null, LongArray(0), 0L).place(clip(900L), LongArray(0), 9_000L))
        assertNull(SongTake(700_000_000L, LongArray(0), 0L).place(clip(900L), LongArray(0), 9_000L))
    }

    // --- The project ---

    private fun withModel(work: suspend (StudioViewModel) -> Unit) {
        val model = StudioViewModel(ApplicationProvider.getApplicationContext<Application>())
        try {
            runBlocking { work(model) }
        } finally {
            model.player.close()
        }
    }

    @Test
    fun `a song from the camera goes under the whole video in place of the one before`() = withModel { model ->
        model.addClip(clip(4_000L))
        model.edit { it.copy(sounds = listOf(song(), song().copy(id = "voice", kind = SoundKind.VOICE))) }
        model.isSongForCamera = true
        assertTrue(model.addSound(SoundSource.Stored("/new.mp3"), "New", 50_000L, 5_000L..50_000L, SoundPlace.AT_LINE, SoundKind.MUSIC))
        val sounds = model.uiState.value.project.sounds
        assertEquals(listOf("voice", "New"), sounds.map { if (it.kind == SoundKind.VOICE) it.id else it.title })
        assertEquals(listOf(0L, 5_000L, 50_000L), sounds.last().run { listOf(startMs, trimStartMs, trimEndMs) })
        model.undo()
        assertEquals("one Undo brings the old one back", "Song", model.uiState.value.selectedMusic?.title)
        // In the editor songs are added, as before.
        model.isSongForCamera = false
        model.addSound(SoundSource.Stored("/new.mp3"), "New", 50_000L, 5_000L..50_000L, SoundPlace.FROM_START, SoundKind.MUSIC)
        assertEquals(2, model.uiState.value.project.sounds.count { it.kind == SoundKind.MUSIC })
    }

    @Test
    fun `removing the song keeps the clips and can be undone`() = withModel { model ->
        model.addClip(clip(4_000L))
        model.edit { it.copy(sounds = listOf(song())) }
        model.removeSongs()
        assertNull(model.uiState.value.selectedMusic)
        assertEquals(1, model.uiState.value.clips.size)
        model.undo()
        assertNotNull(model.uiState.value.selectedMusic)
        model.removeLastClip()
        assertNotNull("a clip goes without its song", model.uiState.value.selectedMusic)
    }

    @Test
    fun `with a song the microphone is off until it is asked for`() = withModel { model ->
        val state = StudioUiState()
        assertTrue(state.wantsMic(hasSong = false))
        assertFalse(state.wantsMic(hasSong = true))
        model.toggleMicWithSong()
        assertTrue(model.uiState.value.wantsMic(hasSong = true))
        assertFalse("the usual microphone stays as it was", model.uiState.value.isMuted)
        assertEquals("there are no headphones", ApplicationProvider.getApplicationContext<Application>().getString(R.string.camera_song_silent), model.uiState.value.statusToast)
    }

    // --- The player ---

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val sound = shadowOf(app.getSystemService(Context.AUDIO_SERVICE) as AudioManager)
    private var lost = 0

    private fun open(isThere: Boolean = true): Pair<LiveSong?, LiveSong.Trouble?> {
        val file = File(app.cacheDir, "song.mp3").apply { if (isThere) writeText("song") else delete() }
        val cache = PcmCache(app).apply { decoder = { _, out -> out.write(ByteArray(48_000)) } }
        val plan = SongPlan.of(project(sounds = listOf(song().copy(path = file.path))), 1f, 30_000L)!!
        return runBlocking { LiveSong.open(app, cache, plan, true) { lost++ } }
    }

    @Test
    fun `during a call there is no song`() {
        sound.setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        assertEquals(null to LiveSong.Trouble.BUSY, open())
    }

    @Test
    fun `a song whose file is gone is not played`() = assertEquals(null to LiveSong.Trouble.BROKEN, open(isThere = false))

    @Test
    fun `a song that never began was never heard`() {
        val song = open().first!!
        assertEquals(0L, song.playedMs)
        assertNull(song.end())
        song.begin()
        assertNull("it is over", song.end())
        assertNotNull("others get the sound back", sound.lastAbandonedAudioFocusListener)
    }

    @Test
    fun `another app that takes the sound ends it once`() {
        val song = open().first!!
        song.begin()
        val listener = sound.lastAudioFocusRequest.listener
        listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)
        assertEquals("a short beep of the phone does not matter", 0, lost)
        listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        assertEquals(1, lost)
        assertNotNull(song.end())
        listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS)
        assertEquals(1, lost)
    }
}
