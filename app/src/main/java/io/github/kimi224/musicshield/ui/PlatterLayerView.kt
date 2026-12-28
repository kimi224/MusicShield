package io.github.kimi224.musicshield.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.SweepGradient
import android.graphics.Shader
import android.view.View

internal object TurntableGeo {
    const val SPACE = 360f
    const val CX = 194f
    const val CY = 226f
    const val RADIUS = 128f
    const val PIVOT_X = 326f
    const val PIVOT_Y = 24f
    const val PIVOT_LOCAL_X = 84f
    const val PIVOT_LOCAL_Y = 24f
    const val TIP_LOCAL_X = 76f
    const val TIP_LOCAL_Y = 170f
    const val IDLE_ARM_DEG = 24f
    const val LAND_ANGLE_DEG = 31f
}

/** Vinyl disc cached as a hardware texture; rotation/scale only transform the layer. */
internal class PlatterLayerView(context: Context) : View(context) {
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val rectArc = android.graphics.RectF()
    private var p: UiPalette = UiPalette.Light
    private var discShader: Shader? = null
    private var sheenShader: Shader? = null

    init {
        isClickable = false
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        setLayerType(View.LAYER_TYPE_HARDWARE, null)
    }

    fun applyPalette(palette: UiPalette) {
        p = palette
        rebuildShaders()
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildShaders()
    }

    private fun rebuildShaders() {
        if (width <= 0 || height <= 0) return
        val cx = width / 2f
        val cy = height / 2f
        val r = minOf(width, height) / 2f - 2f
        discShader = RadialGradient(cx, cy, r, p.vinylInner, p.vinylOuter, Shader.TileMode.CLAMP)
        val s = p.sheen
        sheenShader = SweepGradient(
            cx, cy, sheenColors(s), SHEEN_POS
        )
    }

    private fun sheenColors(s: Int): IntArray =
        intArrayOf(0x00000000, s, 0x00000000, 0x00000000, s, 0x00000000, 0x00000000)

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = minOf(width, height) / 2f - 2f

        fillPaint.shader = discShader
        canvas.drawCircle(cx, cy, r, fillPaint)

        fillPaint.shader = sheenShader
        canvas.drawCircle(cx, cy, r, fillPaint)
        fillPaint.shader = null

        strokePaint.style = Paint.Style.STROKE
        strokePaint.strokeWidth = r / TurntableGeo.RADIUS * 0.85f
        strokePaint.color = p.groove
        var gr = r * (55f / TurntableGeo.RADIUS)
        val maxGroove = r * (123f / TurntableGeo.RADIUS)
        while (gr <= maxGroove) {
            canvas.drawCircle(cx, cy, gr, strokePaint)
            gr += r * (2.8f / TurntableGeo.RADIUS)
        }
        strokePaint.color = p.sheen
        strokePaint.strokeWidth = r / TurntableGeo.RADIUS * 1.05f
        for (ratio in floatArrayOf(70f, 92f, 112f)) {
            canvas.drawCircle(cx, cy, r * (ratio / TurntableGeo.RADIUS), strokePaint)
        }
        strokePaint.color = 0x1AFFFFFF
        strokePaint.strokeWidth = 1.5f
        canvas.drawCircle(cx, cy, r - 1f, strokePaint)

        if (p.dark) {
            fillPaint.color = p.labelInk
            canvas.drawCircle(cx, cy - r * (61f / TurntableGeo.RADIUS), r * (2.1f / TurntableGeo.RADIUS), fillPaint)
            fillPaint.color = p.accent
            canvas.drawCircle(cx + r * (118f / TurntableGeo.RADIUS), cy, r * (1.8f / TurntableGeo.RADIUS), fillPaint)
        } else {
            fillPaint.color = p.labelInk
            canvas.drawCircle(cx, cy - r * (61f / TurntableGeo.RADIUS), r * (3.1f / TurntableGeo.RADIUS), fillPaint)
            strokePaint.color = p.accent
            strokePaint.strokeWidth = r * (2.8f / TurntableGeo.RADIUS)
            strokePaint.strokeCap = Paint.Cap.ROUND
            rectArc.set(cx - r * (117f / TurntableGeo.RADIUS), cy - r * (117f / TurntableGeo.RADIUS),
                cx + r * (117f / TurntableGeo.RADIUS), cy + r * (117f / TurntableGeo.RADIUS))
            canvas.drawArc(rectArc, -6f, 12f, false, strokePaint)
        }
    }

    override fun onDetachedFromWindow() {
        setLayerType(View.LAYER_TYPE_NONE, null)
        super.onDetachedFromWindow()
    }

    private companion object {
        val SHEEN_POS = floatArrayOf(0f, .09f, .23f, .5f, .59f, .73f, 1f)
    }
}
