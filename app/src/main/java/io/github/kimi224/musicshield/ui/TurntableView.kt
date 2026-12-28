package io.github.kimi224.musicshield.ui

import android.animation.ValueAnimator
import android.content.Context
import android.util.AttributeSet
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.FrameLayout
import io.github.kimi224.musicshield.R

internal class TurntableView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {
    private val sleeveLayer = SleeveLayerView(context)
    private val platterLayer = PlatterLayerView(context)
    private val overlayLayer = TurntableOverlayView(context)
    private var tone: LedTone = LedTone.OK

    private var armDeg = 0f
    private var pressScale = 1f
    private var platterDeg = 0f
    private var spinVelocity = 0f
    private var launchBoost = 0f
    private var loopRunning = false
    private var lastFrameNanos = 0L
    private var trackingTouch = false

    private val motion = HeroMotionAnimator()
    private val choreographer: Choreographer = Choreographer.getInstance()
    private val cruiseSpeedDegPerSec = 360f / 14f

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!loopRunning) return
            val dt = if (lastFrameNanos == 0L) 0f else
                ((frameTimeNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastFrameNanos = frameTimeNanos
            spinVelocity += (cruiseSpeedDegPerSec - spinVelocity) * (1f - kotlin.math.exp(-dt * 4f))
            val boostSpeed = if (launchBoost > 0f) {
                launchBoost = (launchBoost - dt).coerceAtLeast(0f)
                190f * (launchBoost / 0.65f)
            } else {
                0f
            }
            platterDeg = (platterDeg + (spinVelocity + boostSpeed) * dt) % 360f
            platterLayer.rotation = platterDeg
            if (loopRunning) choreographer.postFrameCallback(this)
        }
    }

    init {
        isClickable = true
        isFocusable = true
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        contentDescription = context.getString(R.string.btn_open_music)
        filterTouchesWhenObscured = true
        clipChildren = false
        addView(sleeveLayer)
        addView(platterLayer)
        addView(overlayLayer)
    }

    fun applyPalette(p: UiPalette, newTone: LedTone) {
        sleeveLayer.palette = p
        platterLayer.applyPalette(p)
        overlayLayer.palette = p
        overlayLayer.tone = newTone
        tone = newTone
        overlayLayer.invalidate()
    }

    fun onScreenResume() {
        spinVelocity = 0f
        lastFrameNanos = 0L
        motion.animateArm(armDeg, TurntableGeo.IDLE_ARM_DEG, 850L) {
            armDeg = it
            overlayLayer.armDeg = it
            overlayLayer.invalidate()
        }
        motion.animateScale(pressScale, 1f, 300L) { applyPressScale(it) }
        if (ValueAnimator.areAnimatorsEnabled() && !loopRunning) {
            loopRunning = true
            choreographer.postFrameCallback(frameCallback)
        }
    }

    fun onScreenPause() {
        loopRunning = false
        choreographer.removeFrameCallback(frameCallback)
        lastFrameNanos = 0L
        motion.cancelAll()
    }

    fun playLaunchAnimation() {
        motion.animateArm(armDeg, TurntableGeo.LAND_ANGLE_DEG, 480L) {
            armDeg = it
            overlayLayer.armDeg = it
            overlayLayer.invalidate()
        }
        motion.animateScale(pressScale, 1f, 140L) { applyPressScale(it) }
        if (loopRunning) launchBoost = 0.65f
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val maxW = context.dp(356)
        val desired = minOf(resolveSize(maxW, widthMeasureSpec), maxW)
        setMeasuredDimension(desired, desired)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        val scale = width / TurntableGeo.SPACE
        sleeveLayer.layout(0, 0, width, height)
        overlayLayer.layout(0, 0, width, height)
        val side = (2f * TurntableGeo.RADIUS * scale).toInt()
        val pl = (TurntableGeo.CX * scale - side / 2f).toInt()
        val pt = (TurntableGeo.CY * scale - side / 2f).toInt()
        platterLayer.pivotX = side / 2f
        platterLayer.pivotY = side / 2f
        platterLayer.layout(pl, pt, pl + side, pt + side)
        platterLayer.rotation = platterDeg
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (!isInsideVinyl(event.x, event.y)) return false
                trackingTouch = true
                isPressed = true
                setTouchPose(18f, 0.976f, 120L)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!trackingTouch) return false
                val inside = isInsideVinyl(event.x, event.y)
                if (isPressed != inside) {
                    isPressed = inside
                    setTouchPose(if (inside) 18f else TurntableGeo.IDLE_ARM_DEG, if (inside) 0.976f else 1f, 140L)
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (!trackingTouch) return false
                val fire = isPressed && isInsideVinyl(event.x, event.y)
                trackingTouch = false
                isPressed = false
                if (fire) performClick() else animateBackToIdle()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                trackingTouch = false
                isPressed = false
                animateBackToIdle()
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
        val action = AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK
        if (!info.actionList.contains(action)) info.addAction(action)
    }

    private fun animateBackToIdle() {
        setTouchPose(TurntableGeo.IDLE_ARM_DEG, 1f, 220L)
    }

    private fun setTouchPose(targetArm: Float, targetScale: Float, duration: Long) {
        motion.animateArm(armDeg, targetArm, duration) {
            armDeg = it
            overlayLayer.armDeg = it
            overlayLayer.invalidate()
        }
        motion.animateScale(pressScale, targetScale, duration) { applyPressScale(it) }
    }

    private fun applyPressScale(value: Float) {
        pressScale = value
        platterLayer.scaleX = value
        platterLayer.scaleY = value
        overlayLayer.labelScale = value
        overlayLayer.invalidate()
    }

    private fun isInsideVinyl(x: Float, y: Float): Boolean {
        val scale = width / TurntableGeo.SPACE
        val dx = x / scale - TurntableGeo.CX
        val dy = y / scale - TurntableGeo.CY
        val r = TurntableGeo.RADIUS + 8f
        return dx * dx + dy * dy <= r * r
    }

    override fun onDetachedFromWindow() {
        onScreenPause()
        super.onDetachedFromWindow()
    }
}
