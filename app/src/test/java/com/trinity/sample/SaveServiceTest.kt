package com.trinity.sample

import android.app.Application
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import com.trinity.sample.engine.PcmCache
import com.trinity.sample.engine.PhoneSaveTools
import com.trinity.sample.engine.ProjectExporter
import com.trinity.sample.engine.SaveRequest
import com.trinity.sample.engine.SaveService
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 34, 36])
class SaveServiceTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private fun tools() = PhoneSaveTools(app, ProjectExporter(app, PcmCache(app)))

    // Without the app's own SaveCenter, which clears up at the start too.
    @Config(application = Application::class)
    @Test
    fun `a save that the phone cut short is found once and its half file is removed`() = runBlocking {
        val half = File(app.filesDir, "exports/saving.part").apply { parentFile!!.mkdirs() }
        val finished = File(app.filesDir, "exports/Chai.mp4").apply { writeText("video") }
        tools().onStart(SaveRequest("a", "Chai\nand more", emptyList(), emptyList()))
        half.writeText("half")

        assertEquals("a" to "Chai and more", tools().leftover())
        assertFalse(half.exists())
        assertTrue(finished.exists())
        assertNull(tools().leftover())
    }

    // Without the app's own SaveCenter, which clears up at the start too.
    @Config(application = Application::class)
    @Test
    fun `a save that ended leaves no trace and lets the phone sleep`() = runBlocking {
        val tools = tools()
        tools.onStart(SaveRequest("a", "Chai", emptyList(), emptyList()))
        tools.onEnd()
        assertNull(tools().leftover())
        assertFalse(org.robolectric.shadows.ShadowPowerManager.getLatestWakeLock().isHeld)
    }

    @Test
    fun `the service ends by itself when nothing is being saved, as after Stop`() {
        val service = Robolectric.buildService(SaveService::class.java).create().startCommand(0, 1)
        val shadow = shadowOf(service.get())
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertTrue(shadow.isStoppedBySelf)
        assertTrue(shadow.isForegroundStopped)
        service.destroy()
        assertEquals(2, app.getSystemService(NotificationManager::class.java).notificationChannels.size)
    }
}
