package com.autoclicker.app.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.autoclicker.app.R
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Owns the two on-screen overlays that let the user work outside the app:
 *  1. A draggable control bubble (play/stop + status + close).
 *  2. A full-screen coordinate picker for capturing tap/swipe points.
 *
 * All views are created programmatically to avoid inflating layouts from a Service context.
 */
class OverlayManager(private val context: Context) {

    /** Result of a coordinate pick. For a tap, only [startX]/[startY] are meaningful. */
    data class PickResult(
        val startX: Int,
        val startY: Int,
        val endX: Int,
        val endY: Int,
        val isSwipe: Boolean
    )

    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var bubbleView: View? = null
    private var bubbleIcon: ImageView? = null
    private var bubbleLabel: TextView? = null

    private var pickerView: View? = null

    private val overlayType: Int
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    // --- Control bubble ---------------------------------------------------------------

    fun showBubble(onToggle: () -> Unit, onClose: () -> Unit) {
        if (bubbleView != null) return

        val density = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).roundToInt()

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(Color.parseColor("#E6212121"))
            }
        }

        val icon = ImageView(context).apply {
            setImageResource(R.drawable.ic_play)
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
        }
        val label = TextView(context).apply {
            text = "Ready"
            setTextColor(Color.WHITE)
            textSize = 13f
            setPadding(dp(8), 0, dp(8), 0)
        }
        val close = ImageView(context).apply {
            setImageResource(R.drawable.ic_close)
            layoutParams = LinearLayout.LayoutParams(dp(22), dp(22))
            setOnClickListener { onClose() }
        }

        icon.setOnClickListener { onToggle() }
        container.addView(icon)
        container.addView(label)
        container.addView(close)

        bubbleIcon = icon
        bubbleLabel = label
        bubbleView = container

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(12)
            y = dp(120)
        }

        attachDragHandler(container, params)
        updateBubble(running = false, label = "Ready")
        windowManager.addView(container, params)
    }

    fun updateBubble(running: Boolean, label: String) {
        bubbleIcon?.setImageResource(if (running) R.drawable.ic_stop else R.drawable.ic_play)
        bubbleLabel?.text = label
    }

    fun hideBubble() {
        bubbleView?.let { runCatching { windowManager.removeView(it) } }
        bubbleView = null
        bubbleIcon = null
        bubbleLabel = null
    }

    private fun attachDragHandler(view: View, params: WindowManager.LayoutParams) {
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        view.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX + (event.rawX - touchX).toInt()
                    params.y = startY + (event.rawY - touchY).toInt()
                    runCatching { windowManager.updateViewLayout(view, params) }
                    // Only treat as drag once it moves past a small touch slop.
                    abs(event.rawX - touchX) > 12 || abs(event.rawY - touchY) > 12
                }
                MotionEvent.ACTION_UP -> {
                    val moved = abs(event.rawX - touchX) > 12 || abs(event.rawY - touchY) > 12
                    if (!moved) v.performClick()
                    moved
                }
                else -> false
            }
        }
    }

    // --- Coordinate picker ------------------------------------------------------------

    fun showPicker(
        swipeMode: Boolean,
        onConfirm: (PickResult) -> Unit,
        onCancel: () -> Unit
    ) {
        if (pickerView != null) return

        val density = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).roundToInt()

        val root = FrameLayout(context)
        val confirmButton = Button(context).apply {
            text = "Set"
            isEnabled = false
        }
        val picker = PickerOverlayView(context, swipeMode) { start, end ->
            confirmButton.isEnabled = if (swipeMode) start != null && end != null else start != null
        }
        root.addView(
            picker,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val bar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = GradientDrawable().apply { setColor(Color.parseColor("#CC000000")) }
        }
        val hint = TextView(context).apply {
            text = if (swipeMode) "Tap the swipe start, then the end point" else "Tap the target point"
            setTextColor(Color.WHITE)
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val cancelButton = Button(context).apply {
            text = "Cancel"
            setOnClickListener {
                hidePicker()
                onCancel()
            }
        }
        confirmButton.setOnClickListener {
            val s = picker.start ?: return@setOnClickListener
            val e = picker.end
            val result = if (swipeMode && e != null) {
                PickResult(s.x, s.y, e.x, e.y, isSwipe = true)
            } else {
                PickResult(s.x, s.y, s.x, s.y, isSwipe = false)
            }
            hidePicker()
            onConfirm(result)
        }
        bar.addView(hint)
        bar.addView(cancelButton)
        bar.addView(confirmButton)
        root.addView(
            bar,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            )
        )

        pickerView = root
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        windowManager.addView(root, params)
    }

    fun hidePicker() {
        pickerView?.let { runCatching { windowManager.removeView(it) } }
        pickerView = null
    }

    fun teardown() {
        hideBubble()
        hidePicker()
    }

    companion object {
        /** True when the user has granted the "draw over other apps" permission. */
        fun canDrawOverlays(context: Context): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
    }
}
