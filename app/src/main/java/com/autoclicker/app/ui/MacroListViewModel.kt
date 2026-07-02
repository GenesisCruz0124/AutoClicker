package com.autoclicker.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.autoclicker.app.AutoClickerApp
import com.autoclicker.app.model.Macro
import com.autoclicker.app.service.MacroForegroundService
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MacroListViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = (app as AutoClickerApp).repository

    val macros: StateFlow<List<Macro>> =
        repository.macros.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Creates a blank macro and returns its new id to the caller for navigation. */
    fun createMacro(onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            onCreated(repository.saveMacro(Macro(name = "Macro ${macros.value.size + 1}")))
        }
    }

    fun duplicate(id: Long) = viewModelScope.launch { repository.duplicateMacro(id) }

    fun delete(id: Long) = viewModelScope.launch { repository.deleteMacro(id) }

    /** Arms the macro: starts the foreground service and shows the floating control bubble. */
    fun run(id: Long) {
        MacroForegroundService.arm(getApplication(), id)
    }
}
