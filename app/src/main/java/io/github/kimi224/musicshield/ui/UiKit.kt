package io.github.kimi224.musicshield.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout

internal fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()
internal fun Context.dpF(value: Float): Float = value * resources.displayMetrics.density

internal fun roundedBox(
    context: Context,
    fill: Int,
    radiusDp: Int,
    strokeColor: Int? = null,
    topRadiusOnly: Boolean = false
): GradientDrawable {
    val r = context.dpF(radiusDp.toFloat())
    val radii = if (topRadiusOnly) floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f) else null
    return GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        if (radii != null) setCornerRadii(radii) else cornerRadius = r
        setColor(fill)
        if (strokeColor != null) setStroke(context.dp(1), strokeColor)
    }
}

internal fun circleBox(fill: Int, sizePx: Int? = null): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    setColor(fill)
    if (sizePx != null) setSize(sizePx, sizePx)
}

internal fun rippleBox(
    context: Context,
    palette: UiPalette,
    fill: Int,
    radiusDp: Int,
    strokeColor: Int? = null,
    topRadiusOnly: Boolean = false
): RippleDrawable {
    val content = roundedBox(context, fill, radiusDp, strokeColor, topRadiusOnly)
    val mask = roundedBox(context, Color.WHITE, radiusDp, null, topRadiusOnly)
    return RippleDrawable(ColorStateList.valueOf(palette.ripple), content, mask)
}

internal fun styleButton(
    button: Button,
    label: CharSequence,
    textColor: Int,
    background: RippleDrawable,
    context: Context,
    textSizeSp: Float = 12f
): Button {
    button.text = label
    button.isAllCaps = false
    button.letterSpacing = 0f
    button.textSize = textSizeSp
    button.setTextColor(textColor)
    button.minWidth = 0
    button.minimumWidth = 0
    button.minHeight = 0
    button.minimumHeight = 0
    button.gravity = Gravity.CENTER
    button.elevation = 0f
    button.stateListAnimator = null
    button.background = background
    button.filterTouchesWhenObscured = true
    button.setPadding(context.dp(8), 0, context.dp(8), 0)
    return button
}

internal fun horizontalSpace(context: Context, widthDp: Int): View =
    View(context).apply { layoutParams = LinearLayout.LayoutParams(context.dp(widthDp), 1) }

internal fun weightSpace(context: Context, weight: Float = 1f): View =
    View(context).apply { layoutParams = LinearLayout.LayoutParams(0, context.dp(1), weight) }
