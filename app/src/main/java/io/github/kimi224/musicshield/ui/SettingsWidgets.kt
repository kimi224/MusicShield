package io.github.kimi224.musicshield.ui

import android.content.Context
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import io.github.kimi224.musicshield.R

internal class SettingsWidgets(private val context: Context) {
    fun text(label: CharSequence, sp: Float, color: Int, bold: Boolean = false): TextView =
        TextView(context).apply {
            text = label
            textSize = sp
            setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            includeFontPadding = false
        }

    fun card(p: UiPalette): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(context.dp(15), context.dp(14), context.dp(15), context.dp(14))
        background = roundedBox(context, p.card, 16, p.cardBorder)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = context.dp(11) }
    }

    fun cardHeader(title: CharSequence, p: UiPalette, trailing: View? = null): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dp(8) }
            addView(text(title, 12.5f, p.ink, true))
            if (trailing != null) {
                val spacer = View(context)
                addView(spacer, LinearLayout.LayoutParams(0, 1, 1f))
                addView(trailing)
            }
        }

    fun iconButton(iconRes: Int, cd: String, p: UiPalette): ImageButton = ImageButton(context).apply {
        setImageResource(iconRes)
        imageTintList = ColorStateList.valueOf(p.muted)
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        setPadding(context.dp(6), context.dp(6), context.dp(6), context.dp(6))
        background = rippleBox(context, p, 0x00000000, 10)
        contentDescription = cd
        isFocusable = true
        filterTouchesWhenObscured = true
        layoutParams = LinearLayout.LayoutParams(context.dp(28), context.dp(28))
    }

    fun actionButton(label: CharSequence, accent: Boolean, p: UiPalette): Button =
        Button(context).apply {
            val bg = if (accent) p.accent else p.buttonBg
            val border = if (accent) null else p.buttonBorder
            styleButton(this, label, if (accent) p.onAccent else p.ink, rippleBox(context, p, bg, 11, border), context)
        }

    fun switchRow(
        label: String,
        onToggle: (Boolean) -> Unit,
        p: UiPalette
    ): Triple<LinearLayout, PillSwitch, TextView> {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = context.dp(50)
            minimumWidth = context.dp(48)
            filterTouchesWhenObscured = true
        }
        val tv = text(label, 12.5f, p.ink)
        val sw = PillSwitch(context)
        tv.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            .apply { marginEnd = context.dp(12) }
        sw.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        sw.contentDescription = label
        row.addView(tv)
        row.addView(sw)
        sw.setOnCheckedChangeListener { _, checked -> onToggle(checked) }
        row.setOnClickListener { sw.performClick() }
        row.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        return Triple(row, sw, tv)
    }

    fun divider(p: UiPalette): View = View(context).apply {
        setBackgroundColor(p.divider)
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, context.dp(1))
    }

    fun metricTile(value: String, unit: String, caption: String, p: UiPalette): View =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(context.dp(13), context.dp(10), context.dp(13), context.dp(10))
            val row = LinearLayout(context).apply { gravity = Gravity.BOTTOM }
            val vTv = text(value, 23f, p.ink, true).apply {
                fontFeatureSettings = "tnum"
            }
            row.addView(vTv)
            if (unit.isNotEmpty()) {
                row.addView(View(context), LinearLayout.LayoutParams(context.dp(4), 1))
                val uTv = text(unit, 11f, p.muted)
                uTv.setPadding(0, 0, 0, context.dp(3))
                row.addView(uTv)
            }
            addView(row)
            val cap = text(caption, 10f, p.muted)
            cap.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = context.dp(4) }
            addView(cap)
        }

    fun historyRow(row: HistoryRowUi, p: UiPalette): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = context.dp(30)
        contentDescription = row.accessibilityText
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        val time = text(row.timeText, 10f, p.faint).apply {
            typeface = android.graphics.Typeface.MONOSPACE
            layoutParams = LinearLayout.LayoutParams(context.dp(54), LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        val dot = View(context).apply {
            background = circleBox(if (row.verified) p.accent else p.faint, context.dp(5))
            layoutParams = LinearLayout.LayoutParams(context.dp(5), context.dp(5)).apply {
                marginEnd = context.dp(8)
            }
        }
        val label = text(row.label, 11.5f, p.ink).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        val value = text(row.value, 10.5f, p.muted).apply {
            typeface = android.graphics.Typeface.MONOSPACE
            textAlignment = View.TEXT_ALIGNMENT_TEXT_END
            setPadding(context.dp(6), 0, 0, 0)
        }
        label.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        addView(time)
        addView(dot)
        addView(label)
        addView(value)
    }
}
