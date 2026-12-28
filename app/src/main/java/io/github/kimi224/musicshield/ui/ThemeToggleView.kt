package io.github.kimi224.musicshield.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import android.view.animation.PathInterpolator
import io.github.kimi224.musicshield.R

internal class ThemeToggleView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {
    private var dark = false
    private var progress = 0f
    private var animator: ValueAnimator? = null
    private var palette: UiPalette = UiPalette.Light
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val crescent = Path()
    private val crescentScratch = Path()

    init {
        isClickable = true
        isFocusable = true
        minimumWidth = context.dp(38)
        minimumHeight = context.dp(38)
        updateDescription()
    }

    fun applyPalette(p: UiPalette) {
        palette = p
        invalidate()
    }

    fun setDark(value: Boolean, animate: Boolean) {
        if (dark == value && animate) return
        dark = value
        updateDescription()
        animator?.cancel()
        if (!animate) {
            progress = if (dark) 1f else 0f
            invalidate()
            return
        }
        animator = ValueAnimator.ofFloat(progress, if (dark) 1f else 0f).apply {
            duration = 200L
            interpolator = PathInterpolator(0.23f, 1f, 0.32f, 1f)
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun updateDescription() {
        contentDescription = context.getString(if (dark) R.string.theme_to_light else R.string.theme_to_dark)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(context.dp(38), context.dp(38))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        drawSun(canvas, cx, cy)
        drawMoon(canvas, cx, cy)
    }

    private fun drawSun(canvas: Canvas, cx: Float, cy: Float) {
        if (progress >= 0.999f) return
        val alpha = ((1f - progress) * 255).toInt().coerceIn(0, 255)
        paint.style = Paint.Style.STROKE
        paint.color = palette.ink
        paint.alpha = alpha
        paint.strokeWidth = context.dpF(1.8f)
        canvas.save()
        canvas.rotate(progress * 50f, cx, cy)
        canvas.drawCircle(cx, cy, context.dpF(4.1f) * (1f - progress * 0.25f), paint)
        for (i in 0 until 8) {
            val angle = Math.toRadians((i * 45).toDouble())
            val r1 = context.dpF(7.3f)
            val r2 = context.dpF(9.8f) * (1f - progress * 0.2f)
            canvas.drawLine(
                (cx + kotlin.math.cos(angle) * r1).toFloat(),
                (cy + kotlin.math.sin(angle) * r1).toFloat(),
                (cx + kotlin.math.cos(angle) * r2).toFloat(),
                (cy + kotlin.math.sin(angle) * r2).toFloat(),
                paint
            )
        }
        canvas.restore()
    }

    private fun drawMoon(canvas: Canvas, cx: Float, cy: Float) {
        if (progress <= 0.001f) return
        val r = context.dpF(7.8f)
        crescent.reset()
        crescentScratch.reset()
        crescent.addCircle(cx, cy, r, Path.Direction.CW)
        crescentScratch.addCircle(cx + r * 0.44f, cy - r * 0.34f, r * 0.92f, Path.Direction.CW)
        crescent.op(crescentScratch, Path.Op.DIFFERENCE)
        paint.style = Paint.Style.FILL
        paint.color = palette.ink
        paint.alpha = (progress * 255).toInt().coerceIn(0, 255)
        canvas.save()
        canvas.rotate(-25f * (1f - progress), cx, cy)
        canvas.drawPath(crescent, paint)
        canvas.restore()
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }
}
