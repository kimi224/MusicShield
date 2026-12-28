package io.github.kimi224.musicshield.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.util.TypedValue
import io.github.kimi224.musicshield.R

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
    const val LAND_ANGLE_DEG = 31f
}

internal class TurntablePainter(private val context: Context) {
    private val artwork = TurntableArtwork()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val rect = RectF()
    private val titleTypeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    private val subTypeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
    private var unitScale = 1f

    fun draw(
        canvas: Canvas,
        unitScale: Float,
        palette: UiPalette,
        tone: LedTone,
        armDeg: Float,
        spinDeg: Float,
        pressScale: Float
    ) {
        this.unitScale = unitScale
        artwork.drawSleeve(canvas, palette)
        artwork.drawVinylShadow(canvas, palette)
        drawRotatingDisc(canvas, palette, spinDeg, pressScale)
        drawLabel(canvas, palette)
        drawTonearm(canvas, armDeg)
        drawLed(canvas, palette, tone)
    }

    private fun drawRotatingDisc(canvas: Canvas, p: UiPalette, spinDeg: Float, pressScale: Float) {
        val cx = TurntableGeo.CX
        val cy = TurntableGeo.CY
        val r = TurntableGeo.RADIUS * pressScale
        canvas.save()
        canvas.rotate(spinDeg, cx, cy)

        fillPaint.shader = RadialGradient(cx, cy, r, p.vinylInner, p.vinylOuter, Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, r, fillPaint)
        fillPaint.shader = null

        val s = p.sheen
        fillPaint.shader = SweepGradient(
            cx, cy,
            intArrayOf(0x00000000, s, 0x00000000, 0x00000000, s, 0x00000000, 0x00000000),
            floatArrayOf(0f, .09f, .23f, .5f, .59f, .73f, 1f)
        )
        canvas.drawCircle(cx, cy, r, fillPaint)
        fillPaint.shader = null
        canvas.restore()

        strokePaint.style = Paint.Style.STROKE
        strokePaint.strokeWidth = 0.85f
        strokePaint.color = p.groove
        var gr = 55f
        while (gr <= 123f) {
            canvas.drawCircle(cx, cy, gr, strokePaint)
            gr += 2.8f
        }
        strokePaint.color = p.sheen
        strokePaint.strokeWidth = 1f
        for (trackR in floatArrayOf(70f, 92f, 112f)) {
            canvas.drawCircle(cx, cy, trackR, strokePaint)
        }
        strokePaint.color = 0x1AFFFFFF
        strokePaint.strokeWidth = 1f
        canvas.drawCircle(cx, cy, r - 0.8f, strokePaint)
    }

    private fun drawLabel(canvas: Canvas, p: UiPalette) {
        val cx = TurntableGeo.CX
        val cy = TurntableGeo.CY
        fillPaint.color = p.labelBg
        canvas.drawCircle(cx, cy, 53f, fillPaint)
        strokePaint.style = Paint.Style.STROKE
        strokePaint.strokeWidth = 1f
        strokePaint.color = 0x38FFFFFF
        canvas.drawCircle(cx, cy, 51.8f, strokePaint)

        textPaint.shader = null
        textPaint.style = Paint.Style.FILL
        textPaint.typeface = titleTypeface
        textPaint.textSize = spToVirtual(14.5f)
        textPaint.letterSpacing = 0.05f
        textPaint.color = p.labelInk
        canvas.drawText(context.getString(R.string.btn_open_music), cx, cy - 8f, textPaint)

        fillPaint.color = p.bg
        canvas.drawCircle(cx, cy + 14f, 3.4f, fillPaint)
        strokePaint.color = 0x55000000
        strokePaint.strokeWidth = 1.2f
        canvas.drawCircle(cx, cy + 14f, 4.4f, strokePaint)

        textPaint.typeface = subTypeface
        textPaint.textSize = spToVirtual(7.5f)
        textPaint.letterSpacing = 0.04f
        textPaint.color = p.labelInk
        textPaint.alpha = 232
        canvas.drawText("MusicShield", cx, cy + 31f, textPaint)
        textPaint.alpha = 255
    }

    private fun drawTonearm(canvas: Canvas, armDeg: Float) {
        val px = TurntableGeo.PIVOT_X
        val py = TurntableGeo.PIVOT_Y
        val tipX = px + (TurntableGeo.TIP_LOCAL_X - TurntableGeo.PIVOT_LOCAL_X)
        val tipY = py + (TurntableGeo.TIP_LOCAL_Y - TurntableGeo.PIVOT_LOCAL_Y)
        canvas.save()
        canvas.rotate(armDeg, px, py)

        strokePaint.style = Paint.Style.STROKE
        strokePaint.strokeCap = Paint.Cap.ROUND
        strokePaint.color = 0x30000000
        strokePaint.strokeWidth = 5.4f
        canvas.drawLine(px + 4f, py + 10f, tipX + 4f, tipY + 10f, strokePaint)

        strokePaint.color = rgb(0xCFC7BA)
        strokePaint.strokeWidth = 4.4f
        canvas.drawLine(px, py, tipX, tipY, strokePaint)
        strokePaint.color = 0xCCFFFDF8.toInt()
        strokePaint.strokeWidth = 1.1f
        canvas.drawLine(px - 0.7f, py - 0.7f, tipX - 0.7f, tipY - 0.7f, strokePaint)

        fillPaint.color = rgb(0xB7AEA0)
        rect.set(px - 10f, py - 21f, px + 10f, py - 10f)
        canvas.drawRoundRect(rect, 2.5f, 2.5f, fillPaint)
        strokePaint.color = 0x40000000
        strokePaint.strokeWidth = 1f
        canvas.drawRoundRect(rect, 2.5f, 2.5f, strokePaint)

        canvas.save()
        canvas.translate(tipX, tipY)
        canvas.rotate(3.2f)
        fillPaint.color = rgb(0x262320)
        rect.set(-6f, -13f, 6f, 11f)
        canvas.drawRoundRect(rect, 2f, 2f, fillPaint)
        fillPaint.color = rgb(0x4A453F)
        rect.set(-4f, -10f, 4f, -5f)
        canvas.drawRoundRect(rect, 1f, 1f, fillPaint)
        strokePaint.color = rgb(0xE24B30)
        strokePaint.strokeWidth = 2.2f
        canvas.drawLine(0f, 11f, 0f, 17f, strokePaint)
        canvas.restore()

        fillPaint.color = rgb(0xD8D1C5)
        canvas.drawCircle(px, py, 18f, fillPaint)
        strokePaint.color = 0x48000000
        strokePaint.strokeWidth = 1.2f
        canvas.drawCircle(px, py, 18f, strokePaint)
        strokePaint.color = 0x33000000
        canvas.drawCircle(px, py, 11.5f, strokePaint)
        fillPaint.color = rgb(0x2C2824)
        canvas.drawCircle(px, py, 6f, fillPaint)
        canvas.restore()
    }

    private fun drawLed(canvas: Canvas, p: UiPalette, tone: LedTone) {
        val color = when (tone) {
            LedTone.OK -> p.ok
            LedTone.WARN -> p.warn
            LedTone.MUTED -> p.faint
        }
        if (tone != LedTone.MUTED) {
            fillPaint.color = color
            fillPaint.alpha = 34
            canvas.drawCircle(297f, 41f, 8.5f, fillPaint)
            fillPaint.alpha = 56
            canvas.drawCircle(297f, 41f, 5.5f, fillPaint)
            fillPaint.alpha = 255
        }
        fillPaint.color = color
        canvas.drawCircle(297f, 41f, 3f, fillPaint)
    }

    private fun spToVirtual(sp: Float): Float {
        val physicalPx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP, sp, context.resources.displayMetrics
        )
        return physicalPx / unitScale.coerceAtLeast(0.1f)
    }
}
