package io.github.kimi224.musicshield.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.TypedValue
import android.view.View
import io.github.kimi224.musicshield.R

/** Static-over-platter drawing: upright label, tonearm and status LED. Redraws only when arm/label state changes. */
internal class TurntableOverlayView(context: Context) : View(context) {
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val rect = RectF()
    private val titleTypeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    private val subTypeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)

    var palette: UiPalette = UiPalette.Light
    var tone: LedTone = LedTone.OK
    var armDeg: Float = 0f
    var labelScale: Float = 1f
    var unitScale: Float = 1f

    init {
        isClickable = false
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        val scale = minOf(width, height) / TurntableGeo.SPACE
        unitScale = scale
        canvas.save()
        canvas.scale(scale, scale)
        drawLabel(canvas, palette)
        drawTonearm(canvas, armDeg)
        drawLed(canvas, palette, tone)
        canvas.restore()
    }

    private fun drawLabel(canvas: Canvas, p: UiPalette) {
        val cx = TurntableGeo.CX
        val cy = TurntableGeo.CY
        val r = 53f * labelScale
        fillPaint.color = p.labelBg
        canvas.drawCircle(cx, cy, r, fillPaint)
        strokePaint.style = Paint.Style.STROKE
        strokePaint.strokeWidth = 1f
        strokePaint.color = 0x38FFFFFF
        canvas.drawCircle(cx, cy, r - 1.2f, strokePaint)

        textPaint.shader = null
        textPaint.style = Paint.Style.FILL
        textPaint.typeface = titleTypeface
        textPaint.textSize = spToVirtual(14.5f)
        textPaint.letterSpacing = 0.05f
        textPaint.color = p.labelInk
        canvas.drawText(context.getString(R.string.btn_open_music), cx, cy - 8f * labelScale, textPaint)

        fillPaint.color = p.bg
        canvas.drawCircle(cx, cy + 14f * labelScale, 3.4f, fillPaint)
        strokePaint.color = 0x55000000
        strokePaint.strokeWidth = 1.2f
        canvas.drawCircle(cx, cy + 14f * labelScale, 4.4f, strokePaint)

        textPaint.typeface = subTypeface
        textPaint.textSize = spToVirtual(7.5f)
        textPaint.letterSpacing = 0.04f
        textPaint.color = p.labelInk
        textPaint.alpha = 232
        canvas.drawText("MusicShield", cx, cy + 31f * labelScale, textPaint)
        textPaint.alpha = 255
    }

    private fun drawTonearm(canvas: Canvas, deg: Float) {
        val px = TurntableGeo.PIVOT_X
        val py = TurntableGeo.PIVOT_Y
        val tipX = px + (TurntableGeo.TIP_LOCAL_X - TurntableGeo.PIVOT_LOCAL_X)
        val tipY = py + (TurntableGeo.TIP_LOCAL_Y - TurntableGeo.PIVOT_LOCAL_Y)
        canvas.save()
        canvas.rotate(deg, px, py)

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

    private fun drawLed(canvas: Canvas, p: UiPalette, t: LedTone) {
        val color = when (t) {
            LedTone.OK -> p.ok
            LedTone.WARN -> p.warn
            LedTone.MUTED -> p.faint
        }
        if (t != LedTone.MUTED) {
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
