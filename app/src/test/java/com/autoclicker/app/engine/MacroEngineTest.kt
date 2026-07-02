package com.autoclicker.app.engine

import com.autoclicker.app.model.EngineMode
import com.autoclicker.app.model.Macro
import com.autoclicker.app.model.MacroStep
import com.autoclicker.app.model.StepType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MacroEngineTest {

    /** Records the gestures it receives so tests can assert order and counts. */
    private class FakeDispatcher(private val ready: Boolean = true) : GestureDispatcher {
        val events = mutableListOf<String>()
        override fun isReady() = ready
        override suspend fun tap(x: Int, y: Int) {
            events += "tap:$x,$y"
        }
        override suspend fun swipe(startX: Int, startY: Int, endX: Int, endY: Int, durationMs: Long) {
            events += "swipe:$startX,$startY->$endX,$endY@$durationMs"
        }
    }

    private fun engineWith(dispatcher: GestureDispatcher) = MacroEngine { dispatcher }

    @Test
    fun `repeats a tap the requested number of times and honors delays`() = runTest {
        val dispatcher = FakeDispatcher()
        val macro = Macro(
            name = "t",
            loopCount = 2,
            steps = listOf(
                MacroStep(
                    type = StepType.TAP, x = 10, y = 20,
                    repeatCount = 3, repeatIntervalMs = 100, postDelayMs = 500
                )
            )
        )

        engineWith(dispatcher).execute(macro)

        // 3 taps per loop * 2 loops.
        assertEquals(6, dispatcher.events.size)
        assertTrue(dispatcher.events.all { it == "tap:10,20" })
        // Per loop: 2 gaps of 100ms + 500ms post = 700ms; two loops, no loop delay.
        assertEquals(1400L, testScheduler.currentTime)
    }

    @Test
    fun `executes steps in order with correct gesture parameters`() = runTest {
        val dispatcher = FakeDispatcher()
        val macro = Macro(
            steps = listOf(
                MacroStep(type = StepType.TAP, x = 1, y = 2, repeatCount = 1, postDelayMs = 0),
                MacroStep(
                    type = StepType.SWIPE, x = 3, y = 4, endX = 5, endY = 6,
                    durationMs = 250, repeatCount = 1, postDelayMs = 0
                ),
                MacroStep(type = StepType.DELAY, postDelayMs = 300)
            )
        )

        engineWith(dispatcher).execute(macro)

        assertEquals(
            listOf("tap:1,2", "swipe:3,4->5,6@250"),
            dispatcher.events
        )
        assertEquals(300L, testScheduler.currentTime) // only the DELAY step's postDelay
    }

    @Test(expected = GestureDispatchException::class)
    fun `throws when dispatcher is not ready`() = runTest {
        val macro = Macro(steps = listOf(MacroStep(type = StepType.TAP)))
        engineWith(FakeDispatcher(ready = false)).execute(macro)
    }

    @Test
    fun `loopCount zero runs until cancelled and resets running state`() = runTest {
        val dispatcher = FakeDispatcher()
        val engine = engineWith(dispatcher)
        val macro = Macro(
            loopCount = 0,
            steps = listOf(MacroStep(type = StepType.TAP, repeatCount = 1, postDelayMs = 100))
        )

        val job = launch { engine.execute(macro) }
        advanceTimeBy(350)
        runCurrent()

        assertTrue(engine.state.value.running)
        assertTrue(dispatcher.events.size >= 3)

        job.cancelAndJoin()
        assertFalse(engine.state.value.running)
    }

    @Test
    fun `resolveDispatcher receives the macro engine mode`() = runTest {
        var requested: EngineMode? = null
        val dispatcher = FakeDispatcher()
        val engine = MacroEngine { mode -> requested = mode; dispatcher }

        engine.execute(Macro(engineMode = EngineMode.ROOT, steps = listOf(MacroStep(postDelayMs = 0))))

        assertEquals(EngineMode.ROOT, requested)
    }
}
