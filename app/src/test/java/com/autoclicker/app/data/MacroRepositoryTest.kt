package com.autoclicker.app.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.autoclicker.app.model.EngineMode
import com.autoclicker.app.model.Macro
import com.autoclicker.app.model.MacroStep
import com.autoclicker.app.model.StepType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MacroRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: MacroRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
        repository = MacroRepository(db.macroDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `saves and reloads a macro with ordered steps`() = runBlocking {
        val id = repository.saveMacro(
            Macro(
                name = "Farm",
                engineMode = EngineMode.ROOT,
                loopCount = 5,
                steps = listOf(
                    MacroStep(type = StepType.TAP, x = 1, y = 2, repeatCount = 4),
                    MacroStep(type = StepType.SWIPE, x = 3, y = 4, endX = 5, endY = 6, durationMs = 200)
                )
            )
        )

        val loaded = repository.getMacro(id)
        assertNotNull(loaded)
        assertEquals("Farm", loaded!!.name)
        assertEquals(EngineMode.ROOT, loaded.engineMode)
        assertEquals(2, loaded.steps.size)
        assertEquals(StepType.TAP, loaded.steps[0].type)
        assertEquals(4, loaded.steps[0].repeatCount)
        assertEquals(StepType.SWIPE, loaded.steps[1].type)
        assertEquals(6, loaded.steps[1].endY)
    }

    @Test
    fun `re-saving replaces steps instead of appending`() = runBlocking {
        val id = repository.saveMacro(
            Macro(name = "M", steps = listOf(MacroStep(type = StepType.TAP)))
        )
        val loaded = repository.getMacro(id)!!
        repository.saveMacro(loaded.copy(steps = listOf(MacroStep(type = StepType.DELAY, postDelayMs = 42))))

        val reloaded = repository.getMacro(id)!!
        assertEquals(1, reloaded.steps.size)
        assertEquals(StepType.DELAY, reloaded.steps[0].type)
        assertEquals(42L, reloaded.steps[0].postDelayMs)
    }

    @Test
    fun `observeMacros returns saved macros sorted by name`() = runBlocking {
        repository.saveMacro(Macro(name = "Zebra"))
        repository.saveMacro(Macro(name = "Alpha"))

        val names = repository.macros.first().map { it.name }
        assertEquals(listOf("Alpha", "Zebra"), names)
    }

    @Test
    fun `duplicate copies steps and appends copy suffix`() = runBlocking {
        val id = repository.saveMacro(
            Macro(name = "Orig", steps = listOf(MacroStep(type = StepType.TAP, x = 9, y = 9)))
        )

        val copyId = repository.duplicateMacro(id)!!
        val copy = repository.getMacro(copyId)!!
        assertTrue(copy.name.endsWith("(copy)"))
        assertEquals(1, copy.steps.size)
        assertEquals(9, copy.steps[0].x)
    }

    @Test
    fun `delete removes the macro`() = runBlocking {
        val id = repository.saveMacro(Macro(name = "Temp"))
        repository.deleteMacro(id)
        assertNull(repository.getMacro(id))
    }
}
