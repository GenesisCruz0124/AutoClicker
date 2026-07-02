package com.autoclicker.app.overlay

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * One-shot channel carrying a coordinate-pick result from the overlay picker (run inside the
 * foreground service) back to the editor screen that requested it. Kept as a process-wide
 * singleton because the picker runs in a service while the requester lives in an Activity.
 */
object PickerBus {
    private val _results = MutableSharedFlow<OverlayManager.PickResult>(extraBufferCapacity = 1)
    val results: SharedFlow<OverlayManager.PickResult> = _results.asSharedFlow()

    fun publish(result: OverlayManager.PickResult) {
        _results.tryEmit(result)
    }
}
