package com.autoclicker.app.data

import com.autoclicker.app.model.Macro
import com.autoclicker.app.model.MacroStep
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Single source of truth for macros, mapping between Room entities and domain models. */
class MacroRepository(private val dao: MacroDao) {

    val macros: Flow<List<Macro>> =
        dao.observeMacros().map { list -> list.map { it.toDomain() } }

    suspend fun getMacro(id: Long): Macro? = dao.getMacro(id)?.toDomain()

    /** Persists [macro] (insert or update) and returns its id. */
    suspend fun saveMacro(macro: Macro): Long {
        val entity = MacroEntity(
            id = macro.id,
            name = macro.name,
            loopCount = macro.loopCount,
            loopDelayMs = macro.loopDelayMs,
            engineMode = macro.engineMode
        )
        val stepEntities = macro.steps.mapIndexed { index, step -> step.toEntity(macro.id, index) }
        return dao.upsertMacroWithSteps(entity, stepEntities)
    }

    suspend fun deleteMacro(id: Long) = dao.deleteMacro(id)

    suspend fun duplicateMacro(id: Long): Long? {
        val existing = getMacro(id) ?: return null
        return saveMacro(existing.copy(id = 0L, name = "${existing.name} (copy)"))
    }
}

private fun MacroWithSteps.toDomain(): Macro = Macro(
    id = macro.id,
    name = macro.name,
    loopCount = macro.loopCount,
    loopDelayMs = macro.loopDelayMs,
    engineMode = macro.engineMode,
    steps = steps.sortedBy { it.position }.map { it.toDomain() }
)

private fun MacroStepEntity.toDomain(): MacroStep = MacroStep(
    id = id,
    type = type,
    x = x,
    y = y,
    endX = endX,
    endY = endY,
    durationMs = durationMs,
    repeatCount = repeatCount,
    repeatIntervalMs = repeatIntervalMs,
    postDelayMs = postDelayMs
)

private fun MacroStep.toEntity(macroId: Long, position: Int): MacroStepEntity = MacroStepEntity(
    id = 0L,
    macroId = macroId,
    position = position,
    type = type,
    x = x,
    y = y,
    endX = endX,
    endY = endY,
    durationMs = durationMs,
    repeatCount = repeatCount,
    repeatIntervalMs = repeatIntervalMs,
    postDelayMs = postDelayMs
)
