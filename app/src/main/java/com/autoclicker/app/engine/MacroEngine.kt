package com.autoclicker.app.engine

import com.autoclicker.app.model.EngineMode
import com.autoclicker.app.model.Macro
import com.autoclicker.app.model.MacroStep
import com.autoclicker.app.model.StepType
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.coroutines.coroutineContext
import kotlin.math.max

/** Snapshot of what the engine is currently doing, observed by the UI/overlay/notification. */
data class EngineState(
    val running: Boolean = false,
    val macroName: String? = null,
    val currentLoop: Int = 0,
    /** 0 means "loop forever". */
    val totalLoops: Int = 0,
    val currentStep: Int = 0,
    val totalSteps: Int = 0
)

/**
 * Executes a [Macro]: loops the step sequence [Macro.loopCount] times (0 = forever),
 * and for each step performs the gesture [MacroStep.repeatCount] times with
 * [MacroStep.repeatIntervalMs] between repeats, then waits [MacroStep.postDelayMs].
 *
 * Contains no Android dependencies so it can be unit-tested with a fake [GestureDispatcher]
 * and virtual time. Cancellation is cooperative: cancelling the running coroutine stops it.
 *
 * [resolveDispatcher] maps a macro's [EngineMode] to a concrete dispatcher (including any
 * root→accessibility fallback the caller wants).
 */
class MacroEngine(
    private val resolveDispatcher: (EngineMode) -> GestureDispatcher
) {
    private val _state = MutableStateFlow(EngineState())
    val state: StateFlow<EngineState> = _state.asStateFlow()

    /**
     * Runs [macro] to completion (or until the coroutine is cancelled).
     * @throws GestureDispatchException if the selected dispatcher is not ready.
     */
    suspend fun execute(macro: Macro) {
        val dispatcher = resolveDispatcher(macro.engineMode)
        if (!dispatcher.isReady()) {
            throw GestureDispatchException("No gesture backend is available for ${macro.engineMode}")
        }
        if (macro.steps.isEmpty()) return

        _state.value = EngineState(
            running = true,
            macroName = macro.name,
            totalLoops = macro.loopCount,
            totalSteps = macro.steps.size
        )
        try {
            var loop = 0
            while (macro.loopCount <= 0 || loop < macro.loopCount) {
                coroutineContext.ensureActive()
                loop++
                _state.value = _state.value.copy(currentLoop = loop)

                macro.steps.forEachIndexed { index, step ->
                    _state.value = _state.value.copy(currentStep = index + 1)
                    executeStep(step, dispatcher)
                }

                val moreLoops = macro.loopCount <= 0 || loop < macro.loopCount
                if (moreLoops && macro.loopDelayMs > 0) delay(macro.loopDelayMs)
            }
        } finally {
            _state.value = EngineState()
        }
    }

    private suspend fun executeStep(step: MacroStep, dispatcher: GestureDispatcher) {
        val repeats = max(1, step.repeatCount)
        for (i in 0 until repeats) {
            coroutineContext.ensureActive()
            when (step.type) {
                StepType.TAP -> dispatcher.tap(step.x, step.y)
                StepType.SWIPE ->
                    dispatcher.swipe(step.startX, step.startY, step.endX, step.endY, step.durationMs)
                StepType.DELAY -> Unit // no gesture; only postDelay applies
            }
            if (i < repeats - 1 && step.repeatIntervalMs > 0) delay(step.repeatIntervalMs)
        }
        if (step.postDelayMs > 0) delay(step.postDelayMs)
    }
}
