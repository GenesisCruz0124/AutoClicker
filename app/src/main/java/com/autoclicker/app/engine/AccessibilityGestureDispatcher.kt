package com.autoclicker.app.engine

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.max

/**
 * Delivers gestures through Android's [AccessibilityService.dispatchGesture].
 * Works on any device (API 24+) once the user enables the accessibility service.
 *
 * [serviceProvider] returns the currently connected service instance, or null when
 * the user has not enabled it (or the system has torn it down).
 */
class AccessibilityGestureDispatcher(
    private val serviceProvider: () -> AccessibilityService?
) : GestureDispatcher {

    override fun isReady(): Boolean = serviceProvider() != null

    override suspend fun tap(x: Int, y: Int) {
        // A tap is a very short stroke that stays on one point.
        val path = Path().apply { moveTo(x.toFloat(), y.toFloat()) }
        dispatch(path, durationMs = TAP_DURATION_MS)
    }

    override suspend fun swipe(startX: Int, startY: Int, endX: Int, endY: Int, durationMs: Long) {
        val path = Path().apply {
            moveTo(startX.toFloat(), startY.toFloat())
            lineTo(endX.toFloat(), endY.toFloat())
        }
        dispatch(path, durationMs = max(1L, durationMs))
    }

    private suspend fun dispatch(path: Path, durationMs: Long) {
        val service = serviceProvider()
            ?: throw GestureDispatchException("Accessibility service is not connected")

        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()

        val dispatched = suspendCancellableCoroutine { cont ->
            val callback = object : AccessibilityService.GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    if (cont.isActive) cont.resume(true)
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    if (cont.isActive) cont.resume(false)
                }
            }
            val accepted = service.dispatchGesture(gesture, callback, null)
            if (!accepted && cont.isActive) cont.resume(false)
        }

        if (!dispatched) {
            throw GestureDispatchException("Gesture was cancelled or rejected by the system")
        }
    }

    private companion object {
        const val TAP_DURATION_MS = 50L
    }
}
