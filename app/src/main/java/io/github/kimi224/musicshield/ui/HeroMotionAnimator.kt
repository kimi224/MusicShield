package io.github.kimi224.musicshield.ui

import android.animation.TimeInterpolator
import android.animation.ValueAnimator
import android.view.animation.PathInterpolator

internal class HeroMotionAnimator {
    private var armAnimator: ValueAnimator? = null
    private var scaleAnimator: ValueAnimator? = null
    private val easeOut: TimeInterpolator = PathInterpolator(0.23f, 1f, 0.32f, 1f)

    fun animateArm(from: Float, to: Float, duration: Long, onUpdate: (Float) -> Unit) {
        armAnimator?.cancel()
        if (!ValueAnimator.areAnimatorsEnabled()) {
            onUpdate(to)
            return
        }
        armAnimator = ValueAnimator.ofFloat(from, to).apply {
            this.duration = duration
            interpolator = easeOut
            addUpdateListener { onUpdate(it.animatedValue as Float) }
            start()
        }
    }

    fun animateScale(from: Float, to: Float, duration: Long, onUpdate: (Float) -> Unit) {
        scaleAnimator?.cancel()
        if (!ValueAnimator.areAnimatorsEnabled()) {
            onUpdate(to)
            return
        }
        scaleAnimator = ValueAnimator.ofFloat(from, to).apply {
            this.duration = duration
            interpolator = easeOut
            addUpdateListener { onUpdate(it.animatedValue as Float) }
            start()
        }
    }

    fun cancelAll() {
        armAnimator?.cancel()
        scaleAnimator?.cancel()
    }
}
