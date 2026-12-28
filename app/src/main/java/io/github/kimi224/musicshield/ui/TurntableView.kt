package io.github.kimi224.musicshield.ui

import android.animation.TimeInterpolator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.view.animation.PathInterpolator
import android.widget.Button
import io.github.kimi224.musicshield.R

internal class TurntableView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {
    private val painter = TurntablePainter(context)
    private var palette: UiPalette = UiPalette.Light
    private var tone: LedTone = LedTone.OK
    private var armDeg = 0f
    private var spinDeg = 0f
    private var pressScale = 1f

    private var armAnimator: ValueAnimator? = null
    private var scaleAnimator: ValueAnimator? = null
    private var spinAnimator: ValueAnimator? = null
    private var trackingTouch = false

    init {
        isClickable = true
        isFocusable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        contentDescription = context.getString(R.string.btn_open_music)
        filterTouchesWhenObscured = true
    }

    fun applyPalette(p: UiPalette, newTone: LedTone) {
        palette = p
        tone = newTone
        invalidate()
    }

    fun resetToRest(animate: Boolean) {
        spinDeg %= 360f
        if (!animate) {
            armAnimator?.cancel()
            scaleAnimator?.cancel()
            spinAnimator?.cancel()
            armDeg = 0f
            pressScale = 1f
            invalidate()
            return
        }
        startAnim(CH_ARM, armDeg, 0f, 380L, easeOut) { armDeg = it }
        startAnim(CH_SCALE, pressScale, 1f, 280L, easeOut) { pressScale = it }
    }

    fun playLaunchAnimation() {
        startAnim(CH_ARM, armDeg, TurntableGeo.LAND_ANGLE_DEG, 560L, easeOut) { armDeg = it }
        startAnim(CH_SPIN, spinDeg, spinDeg + 160f, 1150L, spinInterpolator) { spinDeg = it }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val maxW = context.dp(356)
        val desired = minOf(resolveSize(maxW, widthMeasureSpec), maxW)
        setMeasuredDimension(desired, desired)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val scale = minOf(width, height) / TurntableGeo.SPACE
        canvas.save()
        canvas.scale(scale, scale)
        painter.draw(canvas, scale, palette, tone, armDeg, spinDeg, pressScale)
        canvas.restore()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (!isInsideVinyl(event.x, event.y)) return false
                trackingTouch = true
                isPressed = true
                animateToPressed(true)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!trackingTouch) return false
                val inside = isInsideVinyl(event.x, event.y)
                if (isPressed != inside) {
                    isPressed = inside
                    animateToPressed(inside)
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (!trackingTouch) return false
                val fire = isPressed && isInsideVinyl(event.x, event.y)
                trackingTouch = false
                isPressed = false
                if (fire) performClick() else animateToPressed(false)
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                trackingTouch = false
                isPressed = false
                animateToPressed(false)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        playLaunchAnimation()
        super.performClick()
        return true
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = Button::class.java.name
        info.isClickable = true
        val clickAction = AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK
        if (!info.actionList.contains(clickAction)) info.addAction(clickAction)
    }

    private fun isInsideVinyl(x: Float, y: Float): Boolean {
        val scale = minOf(width, height) / TurntableGeo.SPACE
        val dx = x / scale - TurntableGeo.CX
        val dy = y / scale - TurntableGeo.CY
        val r = TurntableGeo.RADIUS + 8f
        return dx * dx + dy * dy <= r * r
    }

    private fun animateToPressed(pressed: Boolean) {
        if (pressed) {
            startAnim(CH_ARM, armDeg, 10f, 120L, easeOut) { armDeg = it }
            startAnim(CH_SCALE, pressScale, 0.976f, 120L, easeOut) { pressScale = it }
        } else {
            startAnim(CH_ARM, armDeg, 0f, 220L, easeOut) { armDeg = it }
            startAnim(CH_SCALE, pressScale, 1f, 220L, easeOut) { pressScale = it }
        }
    }

    private fun startAnim(
        channel: Int,
        from: Float,
        to: Float,
        duration: Long,
        interpolator: TimeInterpolator,
        setter: (Float) -> Unit
    ) {
        when (channel) {
            CH_ARM -> armAnimator?.cancel()
            CH_SCALE -> scaleAnimator?.cancel()
            else -> spinAnimator?.cancel()
        }
        val anim = ValueAnimator.ofFloat(from, to).apply {
            this.duration = duration
            this.interpolator = interpolator
            addUpdateListener {
                setter(it.animatedValue as Float)
                invalidate()
            }
            start()
        }
        when (channel) {
            CH_ARM -> armAnimator = anim
            CH_SCALE -> scaleAnimator = anim
            else -> spinAnimator = anim
        }
    }

    override fun onDetachedFromWindow() {
        armAnimator?.cancel()
        scaleAnimator?.cancel()
        spinAnimator?.cancel()
        super.onDetachedFromWindow()
    }

    private companion object {
        const val CH_ARM = 1
        const val CH_SCALE = 2
        const val CH_SPIN = 3
        val easeOut = PathInterpolator(0.23f, 1f, 0.32f, 1f)
        val spinInterpolator = PathInterpolator(0.18f, 0.72f, 0.22f, 1f)
    }
}
