package com.trinity.sample

import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.ExportProfile
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.Platform
import com.trinity.sample.data.repository.ExportResult
import com.trinity.sample.engine.SaveCenter
import com.trinity.sample.engine.SaveOutput
import com.trinity.sample.engine.SaveRequest
import com.trinity.sample.engine.SaveState
import com.trinity.sample.engine.SaveTools
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SaveCenterTest {
    /** Each video takes 10 seconds. */
    private class FakeTools(private val scope: TestScope) : SaveTools {
        var leftover: Pair<String, String>? = null
        var problem: String? = null
        var failing: Set<String> = emptySet()
        var isCrashing = false
        var running = 0
        val log = mutableListOf<String>()

        override suspend fun leftover() = leftover.also { log += "clear" }
        override suspend fun problem(request: SaveRequest) = problem
        override suspend fun make(request: SaveRequest, output: SaveOutput, onProgress: (Float) -> Unit): Result<ExportResult> {
            check(running++ == 0) { "Two saves at once" }
            try {
                if (isCrashing) throw IllegalStateException()
                for (step in 0..100) {
                    onProgress(step / 100f)
                    delay(100)
                }
            } finally {
                // Putting the half-made file away takes a moment.
                withContext(NonCancellable) { delay(50) }
                running--
            }
            log += "made ${output.title}"
            return if (output.title in failing) Result.failure(IOException("no ${output.title}")) else Result.success(ExportResult(output.title, 1L, 1L, true))
        }
        override suspend fun addCover(request: SaveRequest, output: SaveOutput, result: ExportResult) = output.project.cover != null
        override fun onStart(request: SaveRequest) { log += "start ${request.projectId}" }
        override fun onEnd() { log += "end" }
        override fun unknownProblem() = "unknown"
        override fun cutShort(title: String) = "cut short $title"
        override fun nowMs() = scope.testScheduler.currentTime
    }

    private fun request(id: String, vararg titles: String) = SaveRequest(
        id, "Title $id", emptyList(),
        titles.map { SaveOutput(listOf(Platform.GALLERY), EditorSnapshot(clips = listOf(MediaClip(durationMs = 5_000L))), it, ExportProfile()) }
    )

    @Test
    fun `it saves, tells how far it is and what came out`() = runTest {
        val tools = FakeTools(this)
        val center = SaveCenter(this, tools)
        assertTrue(center.start(request("a", "one")))
        assertEquals(0f, (center.state.value as SaveState.Working).progress)
        advanceTimeBy(2_000)
        assertNull("too early to say", (center.state.value as SaveState.Working).secondsLeft)
        advanceTimeBy(3_000)
        val half = center.state.value as SaveState.Working
        assertEquals(0.5f, half.progress, 0.05f)
        assertEquals("nearly done", 0, half.secondsLeft)
        advanceUntilIdle()
        assertEquals("one", (center.state.value as SaveState.Done).videos.single().file.outputPath)
        assertEquals(listOf("clear", "start a", "made one", "end"), tools.log)
    }

    @Test
    fun `only one save runs at a time`() = runTest {
        val center = SaveCenter(this, FakeTools(this))
        center.start(request("a", "one"))
        advanceTimeBy(1_000)
        assertFalse(center.start(request("b", "two")))
        assertEquals("a", center.state.value?.projectId)
        center.dismiss()
        assertTrue("a running save is not put away", center.state.value is SaveState.Working)
        advanceUntilIdle()
        assertTrue(center.start(request("b", "two")))
        advanceUntilIdle()
    }

    @Test
    fun `stop leaves nothing, and the next save waits until the file is gone`() = runTest {
        val tools = FakeTools(this)
        val center = SaveCenter(this, tools)
        center.start(request("a", "one"))
        advanceTimeBy(3_000)
        center.stop()
        assertNull(center.state.value)
        assertTrue(center.start(request("b", "two")))
        advanceUntilIdle()
        assertEquals("b", (center.state.value as SaveState.Done).projectId)
        assertEquals(listOf("clear", "start a", "end", "start b", "made two", "end"), tools.log)
    }

    @Test
    fun `stop in the very moment it starts`() = runTest {
        val center = SaveCenter(this, FakeTools(this))
        center.start(request("a", "one"))
        center.stop()
        advanceUntilIdle()
        assertNull(center.state.value)
    }

    @Test
    fun `no space is told before anything is made`() = runTest {
        val tools = FakeTools(this).apply { problem = "no space" }
        val center = SaveCenter(this, tools)
        center.start(request("a", "one"))
        advanceUntilIdle()
        assertEquals("no space", (center.state.value as SaveState.Failed).message)
        assertEquals(listOf("clear", "start a", "end"), tools.log)
        center.dismiss()
        assertNull(center.state.value)
    }

    @Test
    fun `a crash inside is a failed save and not the end of the app`() = runTest {
        val center = SaveCenter(this, FakeTools(this).apply { isCrashing = true })
        center.start(request("a", "one"))
        advanceUntilIdle()
        assertEquals("unknown", (center.state.value as SaveState.Failed).message)
    }

    @Test
    fun `a save cut short is told after the next start, but not over a new save`() = runTest {
        val tools = FakeTools(this).apply { leftover = "old" to "Chai" }
        val center = SaveCenter(this, tools)
        runCurrent()
        assertEquals(SaveState.Failed("old", "Chai", "cut short Chai"), center.state.value)

        val busy = SaveCenter(this, tools)
        busy.start(request("a", "one"))
        runCurrent()
        assertEquals("a", busy.state.value?.projectId)
        advanceUntilIdle()
    }

    @Test
    fun `of several videos the good ones are kept`() = runTest {
        val center = SaveCenter(this, FakeTools(this).apply { failing = setOf("two") })
        center.start(request("a", "one", "two", "three"))
        advanceTimeBy(15_000)
        val working = center.state.value as SaveState.Working
        assertEquals(2, working.video)
        assertEquals(0.5f, working.progress, 0.05f)
        advanceUntilIdle()
        val done = center.state.value as SaveState.Done
        assertEquals(listOf("one", "three"), done.videos.map { it.file.outputPath })
        assertEquals(listOf("no two"), done.problems)
    }

    @Test
    fun `when Android ends it, the reason is shown`() = runTest {
        val center = SaveCenter(this, FakeTools(this))
        center.fail("nothing runs")
        assertNull(center.state.value)
        center.start(request("a", "one"))
        advanceTimeBy(1_000)
        center.fail("six hours")
        advanceUntilIdle()
        assertEquals("six hours", (center.state.value as SaveState.Failed).message)
    }
}
