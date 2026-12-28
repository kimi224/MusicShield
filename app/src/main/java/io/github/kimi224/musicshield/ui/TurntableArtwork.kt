package io.github.kimi224.musicshield.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader

internal class TurntableArtwork {
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f
    }
    private val rect = RectF()

    fun drawSleeve(canvas: Canvas, p: UiPalette) {
        canvas.save()
        canvas.rotate(-4f, 143f, 167f)
        for (i in 4 downTo 1) {
            fillPaint.color = 0x09000000
            rect.set(24f - i * 1.2f, 48f + i * 4.5f, 262f + i * 1.2f, 286f + i * 4.5f)
            canvas.drawRoundRect(rect, 4f, 4f, fillPaint)
        }
        fillPaint.color = p.sleevePaper
        rect.set(24f, 48f, 262f, 286f)
        canvas.drawRoundRect(rect, 3f, 3f, fillPaint)

        canvas.save()
        canvas.clipRect(24f, 48f, 262f, 286f)
        canvas.translate(24f, 48f)
        fillPaint.color = p.accent
        rect.set(-92f, -92f, 92f, 92f)
        canvas.drawArc(rect, 0f, 90f, true, fillPaint)

        fillPaint.color = rgb(0x1E1A16)
        canvas.drawRect(22f, 114f, 29f, 210f, fillPaint)
        canvas.drawRect(112f, 20f, 208f, 26f, fillPaint)
        canvas.drawRect(112f, 34f, 178f, 40f, fillPaint)
        fillPaint.alpha = 115
        canvas.drawRect(112f, 48f, 192f, 51f, fillPaint)
        fillPaint.alpha = 255
        fillPaint.color = rgb(0x1D39F2)
        canvas.drawCircle(206f, 82f, 9f, fillPaint)
        canvas.restore()

        strokePaint.color = p.sleeveEdge
        rect.set(24f, 48f, 262f, 286f)
        canvas.drawRoundRect(rect, 3f, 3f, strokePaint)
        canvas.restore()
    }

    fun drawVinylShadow(canvas: Canvas, p: UiPalette) {
        val colors = intArrayOf(if (p.dark) 0x59000000 else 0x38000000, 0x16000000, 0x00000000)
        fillPaint.shader = RadialGradient(
            TurntableGeo.CX, TurntableGeo.CY + 14f, 150f,
            colors, floatArrayOf(0f, .66f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawCircle(TurntableGeo.CX, TurntableGeo.CY + 10f, 150f, fillPaint)
        fillPaint.shader = null
    }
}
