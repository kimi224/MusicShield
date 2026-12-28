package io.github.kimi224.musicshield.ui

import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.PathInterpolator

internal class SheetDragHelper(
    view: View,
    private val sheet: View,
    private val onDragDismiss: () -> Unit
) : View.OnTouchListener {
    private var startRawY = 0f
    private var startTransY = 0f
    private var lastTransY = 0f
    private var moved = false
    private var velocityTracker: VelocityTracker? = null
    private val slop = ViewConfiguration.get(view.context).scaledTouchSlop
    private val easeOut = PathInterpolator(0.23f, 1f, 0.32f, 1f)

    init {
        view.setOnTouchListener(this)
    }

    override fun onTouch(v: View, event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                sheet.animate().cancel()
                velocityTracker?.recycle()
                velocityTracker = VelocityTracker.obtain()
                velocityTracker?.addMovement(event)
                startRawY = event.rawY
                startTransY = sheet.translationY
                lastTransY = startTransY
                moved = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                velocityTracker?.addMovement(event)
                val dy = event.rawY - startRawY
                if (!moved && kotlin.math.abs(dy) > slop) moved = true
                if (moved) {
                    val raw = startTransY + dy
                    lastTransY = if (raw < 0f) raw * 0.14f else raw
                    sheet.translationY = lastTransY
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                val tracker = velocityTracker
                velocityTracker = null
                var velocityY = 0f
                if (tracker != null) {
                    tracker.addMovement(event)
                    tracker.computeCurrentVelocity(1000)
                    velocityY = tracker.yVelocity
                    tracker.recycle()
                }
                if (!moved) v.performClick()
                if (moved) {
                    val threshold = sheet.height * 0.2f
                    if (lastTransY > threshold || velocityY > 1150f) {
                        onDragDismiss()
                        return true
                    }
                }
                springBack()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                velocityTracker?.recycle()
                velocityTracker = null
                springBack()
                return true
            }
        }
        return false
    }

    private fun springBack() {
        sheet.animate().translationY(0f).setDuration(240L).setInterpolator(easeOut).start()
    }
}
