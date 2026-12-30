package com.trinity.sample

import android.os.Looper
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.data.repository.SoundSource
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.SoundPlace
import com.trinity.sample.engine.Layer
import com.trinity.sample.engine.MixGroup
import com.trinity.sample.engine.SoundMixer
import com.trinity.sample.ui.viewmodel.StudioViewModel
import com.trinity.sample.ui.viewmodel.addSound
import com.trinity.sample.ui.viewmodel.addVoice
import com.trinity.sample.ui.viewmodel.setGroupVolume
import com.trinity.sample.ui.viewmodel.toggleGroup
import com.trinity.sample.ui.viewmodel.toggleSoundMuted
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements

/** The C++ engine is not there in these tests. What it would mix is not checked here. */
@Implements(className = "com.trinity.sample.engine.NativeEngine", isInAndroidSdk = false)
class SilentEngine {
    @Implementation
    fun clipStride() = SoundMixer.CLIP_STRIDE

    @Implementation
    fun layerStride() = Layer.STRIDE
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], shadows = [SilentEngine::class], instrumentedPackages = ["com.trinity.sample.engine"])
class SoundActionsTest {
    private lateinit var vm: StudioViewModel
    private val project: EditorSnapshot get() = vm.uiState.value.project

    @Before
    fun open() {
        vm = StudioViewModel(RuntimeEnvironment.getApplication())
        vm.edit { it.copy(clips = listOf(MediaClip(id = "c", path = "/c", durationMs = 60_000))) }
    }

    @After
    fun close() = vm.player.close()

    private fun wait(work: suspend () -> Unit) {
        val job = CoroutineScope(Dispatchers.Main).launch { work() }
        val end = System.currentTimeMillis() + 10_000
        while (!job.isCompleted && System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
        assertTrue(job.isCompleted)
    }

    @Test
    fun `a song for the whole video is one step to undo`() {
        wait { assertTrue(vm.addSound(SoundSource.Bundled("lofi"), "Late chai", 25_000, 0L..25_000L, SoundPlace.WHOLE_VIDEO, SoundKind.MUSIC)) }
        assertEquals(3, project.sounds.size)
        assertEquals(1, project.sounds.map { it.path }.toSet().size)
        assertEquals(60_000L, project.sounds.last().endMs)
        assertEquals(ItemKind.SOUND, vm.uiState.value.selection?.kind)
        vm.undo()
        assertEquals(emptyList<SoundItem>(), project.sounds)
        assertEquals(1, project.clips.size)
    }

    @Test
    fun `a sound that cannot be read changes nothing`() {
        val before = project
        wait { assertFalse(vm.addSound(SoundSource.Bundled("missing"), "?", 1000, 0L..1000L, SoundPlace.AT_LINE, SoundKind.EFFECT)) }
        assertEquals(before, project)
        assertTrue(vm.uiState.value.statusToast != null)
    }

    @Test
    fun `dragging a volume is one step to undo`() {
        val before = project.musicVolume
        for (i in 1..20) vm.setGroupVolume(MixGroup.MUSIC, 1f + i / 10f)
        vm.endGesture()
        assertEquals(2f, project.musicVolume, 0f)
        vm.toggleGroup(MixGroup.MUSIC)
        assertTrue(project.isMusicMuted && project.musicVolume == 2f)
        vm.undo()
        assertFalse(project.isMusicMuted)
        vm.undo()
        assertEquals(before, project.musicVolume, 0f)
    }

    @Test
    fun `voices are numbered and a muted sound comes back as loud as it was`() {
        repeat(2) { vm.addVoice(SoundItem(kind = SoundKind.VOICE, path = "/v$it", sourceDurationMs = 1000, volume = 1.8f)) }
        assertEquals(2, project.sounds.map { it.title }.toSet().size)
        val id = project.sounds.first().id
        vm.toggleSoundMuted(id)
        assertTrue(project.sounds.first().isMuted)
        vm.toggleSoundMuted(id)
        assertEquals(1.8f, project.sounds.first().volume, 0f)
        assertFalse(project.sounds.first().isMuted)
    }
}
