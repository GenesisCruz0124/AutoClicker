package com.autoclicker.app.engine

/**
 * Abstraction over "how a tap/swipe is delivered to the screen". Implementations
 * back onto either the AccessibilityService (non-root) or a root shell.
 */
interface GestureDispatcher {

    /** True when this dispatcher is currently able to deliver gestures. */
    fun isReady(): Boolean

    /** Performs a single tap at ([x], [y]) in raw screen pixels. */
    suspend fun tap(x: Int, y: Int)

    /**
     * Performs a swipe/slide from ([startX], [startY]) to ([endX], [endY])
     * over [durationMs] milliseconds.
     */
    suspend fun swipe(startX: Int, startY: Int, endX: Int, endY: Int, durationMs: Long)
}

/** Thrown when a dispatcher cannot deliver a gesture (e.g. service not connected, no root). */
class GestureDispatchException(message: String, cause: Throwable? = null) :
    Exception(message, cause)
