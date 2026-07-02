package com.autoclicker.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.autoclicker.app.AutoClickerApp
import com.autoclicker.app.model.EngineMode
import com.autoclicker.app.model.Macro
import com.autoclicker.app.model.MacroStep
import com.autoclicker.app.model.StepType
import com.autoclicker.app.overlay.PickerBus
import com.autoclicker.app.service.MacroForegroundService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** A step being edited in the step-editor dialog. [index] is null for a not-yet-added step. */
data class StepDraft(val index: Int?, val step: MacroStep)

class MacroEditorViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = (app as AutoClickerApp).repository

    private val _macro = MutableStateFlow<Macro?>(null)
    val macro: StateFlow<Macro?> = _macro.asStateFlow()

    private val _draft = MutableStateFlow<StepDraft?>(null)
    val draft: StateFlow<StepDraft?> = _draft.asStateFlow()

    init {
        // Coordinate picks (delivered from the overlay picker) flow into the open draft.
        viewModelScope.launch {
            PickerBus.results.collect { result ->
                val current = _draft.value ?: return@collect
                _draft.value = current.copy(
                    step = current.step.copy(
                        type = if (result.isSwipe) StepType.SWIPE else current.step.type,
                        x = result.startX,
                        y = result.startY,
                        endX = result.endX,
                        endY = result.endY
                    )
                )
            }
        }
    }

    fun load(id: Long) {
        if (_macro.value?.id == id) return
        viewModelScope.launch { _macro.value = repository.getMacro(id) }
    }

    // --- Macro-level edits ------------------------------------------------------------

    private fun update(transform: (Macro) -> Macro) {
        _macro.value = _macro.value?.let(transform)
    }

    fun setName(name: String) = update { it.copy(name = name) }
    fun setLoopCount(count: Int) = update { it.copy(loopCount = count.coerceAtLeast(0)) }
    fun setLoopDelay(ms: Long) = update { it.copy(loopDelayMs = ms.coerceAtLeast(0)) }
    fun setEngineMode(mode: EngineMode) = update { it.copy(engineMode = mode) }

    fun moveStep(from: Int, to: Int) = update { macro ->
        val steps = macro.steps.toMutableList()
        if (from in steps.indices && to in steps.indices) {
            steps.add(to, steps.removeAt(from))
        }
        macro.copy(steps = steps)
    }

    fun removeStep(index: Int) = update { macro ->
        macro.copy(steps = macro.steps.filterIndexed { i, _ -> i != index })
    }

    // --- Step draft / dialog ----------------------------------------------------------

    fun newStep() {
        _draft.value = StepDraft(index = null, step = MacroStep())
    }

    fun editStep(index: Int) {
        val step = _macro.value?.steps?.getOrNull(index) ?: return
        _draft.value = StepDraft(index = index, step = step)
    }

    fun updateDraft(step: MacroStep) {
        _draft.value = _draft.value?.copy(step = step)
    }

    fun dismissDraft() {
        _draft.value = null
    }

    /** Launches the on-screen coordinate picker for the current draft. */
    fun pickForDraft(swipe: Boolean) {
        MacroForegroundService.pick(getApplication(), swipe)
    }

    fun commitDraft() {
        val draft = _draft.value ?: return
        update { macro ->
            val steps = macro.steps.toMutableList()
            if (draft.index == null) steps.add(draft.step) else steps[draft.index] = draft.step
            macro.copy(steps = steps)
        }
        _draft.value = null
    }

    fun save(onSaved: () -> Unit) {
        val macro = _macro.value ?: return onSaved()
        viewModelScope.launch {
            repository.saveMacro(macro)
            onSaved()
        }
    }
}
