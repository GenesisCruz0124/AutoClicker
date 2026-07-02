package com.autoclicker.app.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/**
 * The accessibility service used purely as a gesture sink for
 * [android.accessibilityservice.AccessibilityService.dispatchGesture]. It does not
 * inspect window content or collect any user data.
 *
 * The running instance is exposed via [instance] so the gesture dispatcher can reach it.
 */
class ClickAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    // Not used: we only dispatch gestures, never react to events.
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    companion object {
        @Volatile
        var instance: ClickAccessibilityService? = null
            private set

        /** True when the user has enabled the service and the system has connected it. */
        val isConnected: Boolean get() = instance != null
    }
}
