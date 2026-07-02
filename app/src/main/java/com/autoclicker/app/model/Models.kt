package com.autoclicker.app.model

/** Which gesture backend a macro should run on. */
enum class EngineMode {
    /** Use the app's default (accessibility, falling back only if configured). */
    DEFAULT,

    /** Force the non-root AccessibilityService gesture dispatcher. */
    ACCESSIBILITY,

    /** Force the root `su`/`input` shell dispatcher. */
    ROOT
}

/** The kind of action a single macro step performs. */
enum class StepType {
    /** A tap at (x, y). */
    TAP,

    /** A swipe/slide from (startX, startY) to (endX, endY) over durationMs. */
    SWIPE,

    /** A pure wait; performs no gesture, only honors postDelayMs. */
    DELAY
}

/**
 * A single step ("job" / line) in a macro.
 *
 * A step is executed [repeatCount] times, waiting [repeatIntervalMs] between each
 * repeat, and finally waiting [postDelayMs] before the next step runs. For [StepType.DELAY]
 * only [postDelayMs] is meaningful.
 */
data class MacroStep(
    val id: Long = 0L,
    val type: StepType = StepType.TAP,
    // Tap coordinates (also used as swipe start).
    val x: Int = 0,
    val y: Int = 0,
    // Swipe end coordinates.
    val endX: Int = 0,
    val endY: Int = 0,
    /** Duration of a swipe gesture, in milliseconds. Ignored for taps/delays. */
    val durationMs: Long = 300L,
    /** How many times to perform this step ("times to click"). Minimum 1. */
    val repeatCount: Int = 1,
    /** Delay between repeats of this step, in milliseconds. */
    val repeatIntervalMs: Long = 100L,
    /** Delay after this step completes, before the next step ("interval before next job"). */
    val postDelayMs: Long = 500L
) {
    /** The swipe start coordinate is the shared (x, y) pair. */
    val startX: Int get() = x
    val startY: Int get() = y
}

/**
 * A named, ordered sequence of [MacroStep]s.
 *
 * The whole sequence is looped [loopCount] times (0 = loop forever until stopped),
 * waiting [loopDelayMs] between iterations.
 */
data class Macro(
    val id: Long = 0L,
    val name: String = "New Macro",
    val steps: List<MacroStep> = emptyList(),
    /** Number of times to run the whole step sequence. 0 means loop indefinitely. */
    val loopCount: Int = 1,
    /** Delay between loop iterations, in milliseconds. */
    val loopDelayMs: Long = 0L,
    val engineMode: EngineMode = EngineMode.DEFAULT
)
