package io.github.kimi224.musicshield.ui

import android.content.Context
import android.graphics.Canvas
import android.view.View

internal class SleeveLayerView(context: Context) : View(context) {
    private val artwork = TurntableArtwork()
    var palette: UiPalette = UiPalette.Light
        set(value) {
            field = value
            invalidate()
        }

    init {
        isClickable = false
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        val scale = minOf(width, height) / TurntableGeo.SPACE
        canvas.save()
        canvas.scale(scale, scale)
        artwork.drawSleeve(canvas, palette)
        artwork.drawVinylShadow(canvas, palette)
        canvas.restore()
    }
}
