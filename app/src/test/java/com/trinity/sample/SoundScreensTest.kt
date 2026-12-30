package com.trinity.sample

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.data.repository.BundledSounds
import com.trinity.sample.data.repository.Song
import com.trinity.sample.data.repository.SoundSource
import com.trinity.sample.domain.engine.Balance
import com.trinity.sample.domain.engine.SoundPlace
import com.trinity.sample.engine.MixGroup
import com.trinity.sample.ui.components.bundledMood
import com.trinity.sample.ui.components.bundledName
import com.trinity.sample.ui.screens.EditorPanel
import com.trinity.sample.ui.screens.MusicActions
import com.trinity.sample.ui.screens.MusicLayout
import com.trinity.sample.ui.screens.MusicPage
import com.trinity.sample.ui.screens.PhoneAccess
import com.trinity.sample.ui.screens.SampleEditor
import com.trinity.sample.ui.screens.SoundActions
import com.trinity.sample.ui.screens.SoundEffectsLayout
import com.trinity.sample.ui.screens.SoundPanelLayout
import com.trinity.sample.ui.screens.SoundShaper
import com.trinity.sample.ui.screens.VoiceLayout
import com.trinity.sample.ui.theme.Ink
import com.trinity.sample.ui.theme.TrinityTheme
import com.trinity.sample.ui.viewmodel.VoicePhase
import com.trinity.sample.ui.viewmodel.VoiceState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs
import kotlin.math.sin

/** Draws everything about sound into app/build/reports/visual_tests/sound_*.png and checks what taps do. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SoundScreensTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val wave = List(1240) { (0.25f + 0.7f * abs(sin(it * 0.021f) * sin(it * 0.37f))).coerceIn(0f, 1f) }
    private val project = EditorSnapshot(
        clips = listOf(MediaClip(id = "c", path = "/c", durationMs = 20_000)),
        sounds = listOf(
            SoundItem(kind = SoundKind.MUSIC, path = "/m", sourceDurationMs = 20_000), SoundItem(kind = SoundKind.VOICE, path = "/v", sourceDurationMs = 5000),
            SoundItem(kind = SoundKind.EFFECT, path = "/e", sourceDurationMs = 400)
        ),
        voiceVolume = 1.4f, musicVolume = 0.6f, isEffectsMuted = true, duckMusic = true
    )
    private val phone = listOf(
        "Morning tabla" to "Ustad Kareem", "Monsoon drive" to "City Lights", "Chai at six" to "", "A very long recording name from the voice app 2026-03-14 18.22" to "Unknown",
        "Lahore nights" to "Sana", "Quiet hills" to "North", "Train song" to "Sana", "Last bus home" to "City Lights"
    ).mapIndexed { i, (title, artist) -> Song("p$i", title, artist, 62_000L + i * 31_000, SoundSource.Stored("/$i")) }
    private val ours by lazy {
        runBlocking { BundledSounds.list(composeRule.activity) }.filter { it.isMusic }.map {
            Song(it.id, composeRule.activity.getString(bundledName(it.id)!!), composeRule.activity.getString(bundledMood(it.id)!!), it.ms, SoundSource.Bundled(it.id), it.wave)
        }
    }

    private fun save(name: String) {
        composeRule.waitForIdle()
        val view = composeRule.activity.window.decorView.rootView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val file = File("build/reports/visual_tests").apply { mkdirs() }.resolve("sound_$name.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 95, it) }
        assertTrue(file.length() > 1024L)
    }

    private fun show(isRtl: Boolean = false, text: Float = 1f, content: @Composable () -> Unit) = composeRule.setContent {
        CompositionLocalProvider(
            LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr, LocalDensity provides Density(LocalDensity.current.density, text)
        ) { TrinityTheme { content() } }
    }

    private class SoundTaps : SoundActions {
        val calls = mutableListOf<String>()
        override fun addMusic() { calls += "music" }
        override fun recordVoice() { calls += "voice" }
        override fun addEffect() { calls += "effect" }
        override fun addFromVideo() { calls += "video" }
        override fun volume(group: MixGroup, volume: Float) { calls += "volume $group" }
        override fun toggle(group: MixGroup) { calls += "toggle $group" }
        override fun balance(balance: Balance) { calls += "balance $balance" }
        override fun duck(on: Boolean) { calls += "duck $on" }
        override fun duckLevel(level: Float) { calls += "duckLevel" }
        override fun findBeats() { calls += "beats" }
        override fun markBeat() { calls += "mark" }
        override fun cutOnBeats() { calls += "cut" }
        override fun clearBeats() { calls += "clear" }
    }

    private class MusicTaps : MusicActions {
        val calls = mutableListOf<String>()
        val parts = mutableListOf<LongRange>()
        override fun tab(next: Int) { calls += "tab $next" }
        override fun allow() { calls += "allow" }
        override fun openSettings() { calls += "settings" }
        override fun chooseFile() { calls += "file" }
        override fun play(song: Song) { calls += "play ${song.id}" }
        override fun part(next: LongRange) { parts += next }
        override fun place(next: SoundPlace) { calls += "place $next" }
        override fun add(song: Song) { calls += "add ${song.id}" }
    }

    @Composable
    private fun Mixer(project: EditorSnapshot, taps: SoundTaps = SoundTaps()) = SampleEditor(panel = EditorPanel.SOUND) {
        SoundPanelLayout(project, mapOf(MixGroup.VIDEO to 0.2f, MixGroup.MUSIC to 0.5f, MixGroup.VOICE to 0.4f), { floatArrayOf(0.2f, 0.4f, 0.7f, 0f) }, taps)
    }

    @Composable
    private fun Music(page: MusicPage, taps: MusicTaps = MusicTaps()) = MusicLayout(page, { 14_000L }, {}, taps)

    @Test
    fun `the sound panel`() {
        val taps = SoundTaps()
        show { Mixer(project, taps) }
        save("panel")
        val cards = mapOf("audio_open_music" to "music", "audio_open_effects" to "effect", "audio_from_video" to "video", "audio_start_voiceover" to "voice")
        for ((tag, call) in cards + mapOf("mute_music" to "toggle MUSIC", "mix_voice" to "volume VOICE")) {
            composeRule.onNodeWithTag(tag).performScrollTo().performClick()
            assertEquals(call, taps.calls.last())
        }
    }

    /** The panel scrolls, so this shows all of it. */
    @Test
    fun `everything in the sound panel`() {
        show {
            Box(Modifier.fillMaxSize().background(Ink)) {
                SoundPanelLayout(
                    project.copy(clips = project.clips + project.clips, beatMarkersMs = listOf(500)), mapOf(MixGroup.VIDEO to 0.2f, MixGroup.MUSIC to 0.5f, MixGroup.VOICE to 0.4f),
                    { floatArrayOf(0.2f, 0.4f, 0.7f, 0f) }, SoundTaps()
                )
            }
        }
        save("panel_all")
    }

    @Test
    fun `the sound panel of an empty project`() {
        show { Mixer(EditorSnapshot(clips = project.clips)) }
        save("panel_empty")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun `the sound panel on a small phone`() {
        show { Mixer(project) }
        save("panel_small")
    }

    @Test
    fun `the sound panel from right to left with large text`() {
        show(isRtl = true, text = 1.6f) { Mixer(project) }
        save("panel_rtl_large")
    }

    @Test
    fun `effects can be heard and added`() {
        val effects = runBlocking { BundledSounds.list(composeRule.activity) }.filterNot { it.isMusic }
        val calls = mutableListOf<String>()
        show { SampleEditor(panel = EditorPanel.SOUND_EFFECTS) { SoundEffectsLayout(effects, "swoosh", { 200L }, { calls += "hear ${it.id}" }, { calls += "add ${it.id}" }) } }
        save("effects")
        composeRule.onNodeWithTag("hear_whoosh_soft").performClick()
        composeRule.onNodeWithTag("add_whoosh_soft").performClick()
        assertEquals(listOf("hear whoosh_soft", "add whoosh_soft"), calls)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun `effects on a small phone with large text`() {
        val effects = runBlocking { BundledSounds.list(composeRule.activity) }.filterNot { it.isMusic }
        show(isRtl = true, text = 1.6f) { SampleEditor(panel = EditorPanel.SOUND_EFFECTS) { SoundEffectsLayout(effects, null, { 0L }, {}, {}) } }
        save("effects_small_large")
    }

    private fun voice(name: String, state: VoiceState, hasHeadphones: Boolean?, isRtl: Boolean = false, text: Float = 1f) {
        show(isRtl, text) { SampleEditor(panel = EditorPanel.VOICE) { VoiceLayout(state, 4200L, hasHeadphones) {} } }
        save("voice_$name")
    }

    @Test
    fun `voice ready`() = voice("ready", VoiceState(), false)

    @Test
    fun `voice counting`() = voice("counting", VoiceState(VoicePhase.COUNTING, 2), true)

    @Test
    fun `voice recording`() = voice("recording", VoiceState(VoicePhase.RECORDING, 0, wave.take(130)), true)

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun `voice after the end of the video`() = voice("overtime_small", VoiceState(VoicePhase.OVERTIME, 0, wave.take(500)), null, isRtl = true, text = 1.6f)

    @Test
    fun `one sound has its own panel`() {
        show {
            SampleEditor(panel = EditorPanel.VOLUME) {
                SoundShaper("/m", 62_000, 4000, 30_000, 26_000, 2.2f, false, 1500, 3000, { wave }, {}, { _, _ -> }, {}, {})
            }
        }
        save("shaper")
    }

    @Test
    fun `music of the app`() {
        val taps = MusicTaps()
        show { Music(MusicPage(ours = ours, openId = "upbeat", isPlaying = true, levels = wave.take(320), part = 3000L..14_000L), taps) }
        composeRule.onNodeWithTag("use_track_upbeat").performClick()
        composeRule.onNodeWithTag("place_whole_video").performClick()
        composeRule.onNodeWithTag("music_track_lofi").assertExists()
        assertEquals(listOf("add upbeat", "place WHOLE_VIDEO"), taps.calls)
        save("music_trinity")
    }

    @Test
    fun `music of the phone`() {
        show { Music(MusicPage(tab = 0, access = PhoneAccess.ALLOWED, phone = phone, openId = "p1", levels = wave.take(600), part = 10_000L..42_000L, place = SoundPlace.FROM_START)) }
        save("music_phone")
        composeRule.onNodeWithTag("music_search_input").assertIsDisplayed()
    }

    @Test
    fun `without permission a file can still be chosen`() {
        val taps = MusicTaps()
        show { Music(MusicPage(tab = 0), taps) }
        composeRule.onNodeWithTag("music_allow").performClick()
        composeRule.onNodeWithTag("import_audio_button").performClick()
        assertEquals(listOf("allow", "file"), taps.calls)
        save("music_ask")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun `permission refused on a small phone with large text`() {
        show(text = 1.6f) { Music(MusicPage(tab = 0, access = PhoneAccess.REFUSED)) }
        composeRule.onNodeWithTag("import_audio_button").assertIsDisplayed().assertHasClickAction()
        save("music_refused_small")
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun `music from right to left with large text`() {
        show(isRtl = true, text = 1.6f) {
            Music(MusicPage(used = phone.take(1), ours = ours, openId = "p0", levels = wave, part = 0L..20_000L, place = SoundPlace.WHOLE_VIDEO))
        }
        save("music_rtl_large")
    }

    @Test
    fun `a song that is being added cannot be added again`() {
        show { Music(MusicPage(ours = ours, openId = "lofi", part = 0L..10_000L, isAdding = true)) }
        composeRule.onNodeWithTag("use_track_lofi").assertIsNotEnabled()
    }

    private fun dragPart(isRtl: Boolean, from: Float, to: Float): LongRange {
        val taps = MusicTaps()
        show(isRtl) { Music(MusicPage(tab = 0, access = PhoneAccess.ALLOWED, phone = phone.take(1), openId = "p0", part = 15_500L..46_500L), taps) }
        composeRule.onNodeWithTag("music_part").performTouchInput { swipe(percentOffset(from, 0.5f), percentOffset(to, 0.5f)) }
        return taps.parts.last()
    }

    @Test
    fun `the end of the part is dragged`() {
        val part = dragPart(false, 0.75f, 0.9f)
        assertEquals(15_500L, part.first)
        assertTrue("$part", part.last in 50_000L..56_000L)
    }

    @Test
    fun `the start of the part never passes its end`() {
        val part = dragPart(false, 0.25f, 0.99f)
        assertEquals(46_000L..46_500L, part)
    }

    @Test
    fun `the whole part is moved and keeps its length, also from right to left`() {
        val part = dragPart(true, 0.5f, 0.02f)
        assertEquals(31_000L..62_000L, part)
    }

    @Test
    fun `every sound of the app has a name, a file and a shape`() {
        val sounds = runBlocking { BundledSounds.list(ApplicationProvider.getApplicationContext()) }
        val files = composeRule.activity.assets.list("sounds")!!.filter { it.endsWith(".ogg") }.map { it.removeSuffix(".ogg") }
        assertEquals(files.toSet(), sounds.map { it.id }.toSet())
        assertEquals(30, sounds.size)
        for (sound in sounds) {
            assertTrue(sound.id, bundledName(sound.id) != null && sound.ms > 0 && sound.wave.isNotEmpty())
            if (sound.isMusic) assertTrue(sound.id, bundledMood(sound.id) != null)
            else assertTrue(sound.id, sound.group in setOf("move", "tap", "sign", "fun"))
        }
    }

    @Test
    fun `a sound of the app is copied once`() = runBlocking {
        val path = BundledSounds.file(composeRule.activity, "pop")!!
        val time = File(path).apply { setLastModified(1000_000) }.lastModified()
        assertEquals(path, BundledSounds.file(composeRule.activity, "pop"))
        assertEquals(time, File(path).lastModified())
        assertEquals(null, BundledSounds.file(composeRule.activity, "not there"))
        assertEquals(1, File(path).parentFile!!.list()!!.size)
    }
}
