package com.pckeyboard.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.PointF
import android.graphics.RectF
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Small floating touchpad. It only intercepts touches inside its own panel;
 * the rest of the screen remains available to the app underneath.
 */
class PcMouseAccessibilityService : AccessibilityService() {
    companion object {
        const val ACTION_TOGGLE = "com.pckeyboard.app.TOGGLE_MOUSE_TOUCHPAD"
    }

    private lateinit var windowManager: WindowManager
    private var padView: TouchpadView? = null
    private var pointerView: PointerView? = null
    private var padParams: WindowManager.LayoutParams? = null
    private var pointerParams: WindowManager.LayoutParams? = null
    private var pointerX = 0f
    private var pointerY = 0f
    private var downX = 0f
    private var downY = 0f
    private var downAt = 0L
    private var moved = false
    private var twoFinger = false
    private var twoFingerStartY = 0f
    private var twoFingerTotalY = 0f
    private var dragStartX = 0f
    private var dragStartY = 0f

    private val toggleReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_TOGGLE) toggleTouchpad()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val filter = IntentFilter(ACTION_TOGGLE)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(toggleReceiver, filter, RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") registerReceiver(toggleReceiver, filter)
        val metrics = resources.displayMetrics
        pointerX = metrics.widthPixels / 2f
        pointerY = metrics.heightPixels / 2f
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = hideTouchpad()

    override fun onDestroy() {
        try { unregisterReceiver(toggleReceiver) } catch (_: Exception) { }
        hideTouchpad()
        super.onDestroy()
    }

    private fun toggleTouchpad() {
        if (padView == null) showTouchpad() else hideTouchpad()
    }

    private fun showTouchpad() {
        if (padView != null) return
        val density = resources.displayMetrics.density
        val pad = TouchpadView(this)
        val params = WindowManager.LayoutParams(
            (176 * density).toInt(),
            (124 * density).toInt(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            x = (12 * density).toInt()
            y = (90 * density).toInt()
        }
        padView = pad
        padParams = params
        windowManager.addView(pad, params)
        showPointer()
    }

    private fun showPointer() {
        if (pointerView != null) return
        val density = resources.displayMetrics.density
        val dot = PointerView(this)
        val params = WindowManager.LayoutParams(
            (24 * density).toInt(),
            (32 * density).toInt(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = pointerX.toInt()
            y = pointerY.toInt()
        }
        pointerView = dot
        pointerParams = params
        windowManager.addView(dot, params)
    }

    private fun hideTouchpad() {
        padView?.let { try { windowManager.removeView(it) } catch (_: Exception) { } }
        pointerView?.let { try { windowManager.removeView(it) } catch (_: Exception) { } }
        padView = null
        pointerView = null
        padParams = null
        pointerParams = null
    }

    private fun movePointer(dx: Float, dy: Float) {
        val metrics = resources.displayMetrics
        pointerX = (pointerX + dx * 8.0f).coerceIn(2f, metrics.widthPixels - 2f)
        pointerY = (pointerY + dy * 8.0f).coerceIn(2f, metrics.heightPixels - 2f)
        pointerParams?.let {
            val density = resources.displayMetrics.density
            it.x = pointerX.toInt()
            it.y = pointerY.toInt()
            try { windowManager.updateViewLayout(pointerView, it) } catch (_: Exception) { }
        }
        padView?.invalidate()
    }

    private fun dispatchTap(longPress: Boolean) {
        val path = android.graphics.Path().apply { moveTo(pointerX, pointerY) }
        val duration = if (longPress) 420L else 65L
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, duration))
            .build()
        dispatchGesture(gesture, null, null)
    }

    private fun dispatchDrag(startX: Float, startY: Float, endX: Float, endY: Float) {
        // Send one continuous finger path. Avoid a separate hold gesture and
        // callback round-trip, which made selection feel delayed.
        val path = android.graphics.Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val distance = kotlin.math.hypot(endX - startX, endY - startY)
        val duration = (distance / 8.0f).toLong().coerceIn(45L, 110L)
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, duration))
            .build()
        dispatchGesture(gesture, null, null)
    }

    private fun dispatchScroll(deltaY: Float) {
        // Use the focused scrollable node instead of moving a simulated finger
        // underneath the pointer. This keeps the arrow stationary while content scrolls.
        val forward = deltaY < 0f
        val action = if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        val scrollHandled = rootInActiveWindow?.performAction(action) == true
        if (!scrollHandled) {
            // Fallback for apps that do not expose an accessibility scroll action.
            val distance = (abs(deltaY) * 5f).coerceIn(80f, 420f)
            val direction = if (deltaY > 0) -1f else 1f
            val path = android.graphics.Path().apply {
                moveTo(pointerX, pointerY)
                lineTo(pointerX, (pointerY + distance * direction).coerceIn(1f, resources.displayMetrics.heightPixels - 1f))
            }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, 140))
                .build()
            dispatchGesture(gesture, null, null)
        }
    }

    private inner class TouchpadView(context: Context) : View(context) {
        private val density = resources.displayMetrics.density
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val bounds = RectF()
        private var initialX = 0f
        private var initialY = 0f
        private var lastX = 0f
        private var lastY = 0f

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            bounds.set(0f, 0f, width.toFloat(), height.toFloat())
            paint.color = 0xEE171D2B.toInt()
            canvas.drawRoundRect(bounds, 18f * density, 18f * density, paint)
            bounds.inset(8f * density, 8f * density)
            paint.color = 0xFF34415C.toInt()
            canvas.drawRoundRect(bounds, 14f * density, 14f * density, paint)
            paint.color = 0xFFFFFFFF.toInt()
            paint.textSize = 12f * density
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText("PC MOUSE", width / 2f, 23f * density, paint)
            paint.color = 0xFF9FB3D9.toInt()
            paint.textSize = 10f * density
            canvas.drawText("Tap: Click  •  Hold + move: Select", width / 2f, height - 13f * density, paint)
            paint.color = 0xFF8054F6.toInt()
            canvas.drawCircle(width / 2f, height / 2f, 5f * density, paint)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = event.x
                    initialY = event.y
                    lastX = event.x
                    lastY = event.y
                    downX = event.x
                    downY = event.y
                    downAt = android.os.SystemClock.uptimeMillis()
                    dragStartX = pointerX
                    dragStartY = pointerY
                    moved = false
                    twoFinger = false
                    return true
                }
                MotionEvent.ACTION_POINTER_DOWN -> {
                    if (event.pointerCount >= 2) {
                        twoFinger = true
                        twoFingerStartY = (event.getY(0) + event.getY(1)) / 2f
                        twoFingerTotalY = 0f
                    }
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (twoFinger && event.pointerCount >= 2) {
                        val centerY = (event.getY(0) + event.getY(1)) / 2f
                        val delta = centerY - twoFingerStartY
                        if (abs(delta) > 6f * density) {
                            twoFingerTotalY += delta
                            twoFingerStartY = centerY
                        }
                    } else {
                        val dx = event.x - lastX
                        val dy = event.y - lastY
                        if (abs(event.x - initialX) + abs(event.y - initialY) > 8f * density) moved = true
                        movePointer(dx / density, dy / density)
                    }
                    lastX = event.x
                    lastY = event.y
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    val held = event.eventTime - downAt > 80L
                    if (twoFinger) {
                        if (abs(twoFingerTotalY) > 6f * density) dispatchScroll(twoFingerTotalY / density)
                        else dispatchTap(true)
                    } else if (moved && held) {
                        dispatchDrag(dragStartX, dragStartY, pointerX, pointerY)
                    } else if (!moved) {
                        dispatchTap(held)
                    }
                    return true
                }
                MotionEvent.ACTION_CANCEL -> return true
            }
            return true
        }
    }

    private class PointerView(context: Context) : View(context) {
        private val density = resources.displayMetrics.density
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            style = Paint.Style.FILL
        }
        private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF171D2B.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 1.6f * density
            strokeJoin = Paint.Join.ROUND
        }
        private val arrow = android.graphics.Path().apply {
            moveTo(1f * density, 1f * density)
            lineTo(1f * density, 27f * density)
            lineTo(7.5f * density, 21f * density)
            lineTo(12.5f * density, 31f * density)
            lineTo(17f * density, 28.5f * density)
            lineTo(12f * density, 18.5f * density)
            lineTo(22f * density, 18.5f * density)
            close()
        }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.drawPath(arrow, fill)
            canvas.drawPath(arrow, outline)
        }
    }
}