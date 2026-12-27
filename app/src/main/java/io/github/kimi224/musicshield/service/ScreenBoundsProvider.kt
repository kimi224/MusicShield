package io.github.kimi224.musicshield.service

import android.content.Context
import android.graphics.Point
import android.os.Build
import android.view.WindowManager
import io.github.kimi224.musicshield.model.ScreenSize

/** Returns physical display pixel bounds (independent of density overrides like 480 dpi). */
class ScreenBoundsProvider(private val context: Context) {

    @Suppress("DEPRECATION")
    fun current(): ScreenSize {
        val wm = context.getSystemService(WindowManager::class.java) ?: return ScreenSize(1080, 2373)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = wm.currentWindowMetrics.bounds
            ScreenSize(b.width().coerceAtLeast(1), b.height().coerceAtLeast(1))
        } else {
            val p = Point()
            wm.defaultDisplay.getRealSize(p)
            ScreenSize(p.x.coerceAtLeast(1), p.y.coerceAtLeast(1))
        }
    }
}
