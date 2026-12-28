package io.github.kimi224.musicshield.ui

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.widget.Switch

internal class PillSwitch @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : Switch(context, attrs) {
    private var palette: UiPalette = UiPalette.Light
    private var fraction = if (isChecked) 1f else 0f
    private var animator: ValueAnimator? = null
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trackRect = RectF()
    private val argb = ArgbEvaluator()

    init {
        setButtonDrawable(null)
        text = ""
        setTextOn("")
        setTextOff("")
        background = null
        setPadding(0, 0, 0, 0)
        minimumWidth = context.dp(44)
        minimumHeight = context.dp(26)
        filterTouchesWhenObscured = true
    }

    fun applyPalette(p: UiPalette) {
        palette = p
        invalidate()
    }

    override fun setChecked(checked: Boolean) {
        val changed = checked != isChecked
        super.setChecked(checked)
        if (changed) animateTo(if (checked) 1f else 0f)
    }

    private fun animateTo(target: Float) {
        animator?.cancel()
        if (!isAttachedToWindow) {
            fraction = target
            invalidate()
            return
        }
        animator = ValueAnimator.ofFloat(fraction, target).apply {
            duration = 180L
            interpolator = android.view.animation.PathInterpolator(0.23f, 1f, 0.32f, 1f)
            addUpdateListener {
                fraction = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(context.dp(44), context.dp(26))
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val trackColor = argb.evaluate(fraction, palette.switchOff, palette.switchOn) as Int
        trackPaint.color = trackColor
        trackRect.set(0f, 1f, w, h - 1f)
        canvas.drawRoundRect(trackRect, (h - 2f) / 2f, (h - 2f) / 2f, trackPaint)

        val thumbD = h - 6f
        val travel = w - thumbD - 5f
        val cx = 2.5f + thumbD / 2f + travel * fraction
        val cy = h / 2f
        val thumbR = if (isPressed) thumbD / 2f + context.dpF(0.6f) else thumbD / 2f

        thumbPaint.color = 0x33000000
        canvas.drawCircle(cx, cy + 1f, thumbR, thumbPaint)
        thumbPaint.color = palette.switchThumb
        canvas.drawCircle(cx, cy, thumbR, thumbPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                isPressed = true
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP -> {
                val inside = event.x in 0f..width.toFloat() && event.y in 0f..height.toFloat()
                val wasPressed = isPressed
                isPressed = false
                invalidate()
                if (wasPressed && inside) performClick()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                isPressed = false
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }
}
