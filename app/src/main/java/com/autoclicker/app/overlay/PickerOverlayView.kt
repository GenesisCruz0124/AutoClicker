package com.autoclicker.app.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View

/**
 * Full-screen transparent view for picking screen coordinates. In tap mode the user
 * taps one point; in swipe mode they tap a start then an end point. Recorded values are
 * raw screen pixels (matching what the gesture dispatchers expect).
 */
@SuppressLint("ViewConstructor")
class PickerOverlayView(
    context: Context,
    private val swipeMode: Boolean,
    private val onPointsChanged: (start: Point?, end: Point?) -> Unit
) : View(context) {

    data class Point(val x: Int, val y: Int)

    var start: Point? = null
        private set
    var end: Point? = null
        private set

    private val markerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFEA4335")
        style = Paint.Style.STROKE
        strokeWidth = 6f
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#66EA4335")
        style = Paint.Style.FILL
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF4285F4")
        style = Paint.Style.STROKE
        strokeWidth = 5f
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            val p = Point(event.rawX.toInt(), event.rawY.toInt())
            if (!swipeMode) {
                start = p
                end = null
            } else {
                // First tap sets start; second sets end; a third resets to a new start.
                if (start == null || end != null) {
                    start = p
                    end = null
                } else {
                    end = p
                }
            }
            onPointsChanged(start, end)
            invalidate()
            return true
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        start?.let { drawMarker(canvas, it) }
        end?.let { drawMarker(canvas, it) }
        val s = start
        val e = end
        if (s != null && e != null) {
            canvas.drawLine(s.x.toFloat(), s.y.toFloat(), e.x.toFloat(), e.y.toFloat(), linePaint)
        }
    }

    private fun drawMarker(canvas: Canvas, p: Point) {
        val cx = p.x.toFloat()
        val cy = p.y.toFloat()
        canvas.drawCircle(cx, cy, 28f, fillPaint)
        canvas.drawCircle(cx, cy, 28f, markerPaint)
        canvas.drawLine(cx - 40f, cy, cx + 40f, cy, markerPaint)
        canvas.drawLine(cx, cy - 40f, cx, cy + 40f, markerPaint)
    }
}
