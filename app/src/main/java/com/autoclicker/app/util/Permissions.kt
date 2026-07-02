package com.autoclicker.app.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.autoclicker.app.overlay.OverlayManager
import com.autoclicker.app.service.ClickAccessibilityService

/** Helpers for the three runtime permissions the app depends on. */
object Permissions {

    /** True when the user has enabled the app's accessibility service. */
    fun isAccessibilityEnabled(context: Context): Boolean {
        val expected = ComponentName(context, ClickAccessibilityService::class.java)
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.split(':').any {
            ComponentName.unflattenFromString(it) == expected
        }
    }

    /** True when "draw over other apps" is granted. */
    fun canDrawOverlays(context: Context): Boolean = OverlayManager.canDrawOverlays(context)

    fun openAccessibilitySettings(context: Context) {
        context.startActivity(
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun openOverlaySettings(context: Context) {
        context.startActivity(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
