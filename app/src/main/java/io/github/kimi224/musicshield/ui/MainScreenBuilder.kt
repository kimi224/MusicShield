package io.github.kimi224.musicshield.ui

import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import io.github.kimi224.musicshield.R

internal class MainScreenBuilder(private val context: Context) {
    lateinit var contentColumn: LinearLayout
    lateinit var brandView: TextView
    lateinit var themeToggle: ThemeToggleView
    lateinit var settingsBtn: ImageButton
    lateinit var alertBadge: View
    lateinit var turntable: TurntableView

    fun buildInto(rootFrame: FrameLayout, initialDark: Boolean) {
        contentColumn = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        contentColumn.addView(buildTopBar(initialDark), LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, context.dp(58)
        ))

        val heroBox = FrameLayout(context)
        turntable = TurntableView(context)
        heroBox.addView(turntable, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER
        ))
        contentColumn.addView(heroBox, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        rootFrame.addView(contentColumn)
    }

    private fun buildTopBar(initialDark: Boolean): LinearLayout {
        val topBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(context.dp(22), 0, context.dp(18), 0)
        }
        brandView = TextView(context).apply {
            text = context.getString(R.string.app_name)
            textSize = 14f
            typeface = Typeface.create("serif", Typeface.ITALIC)
        }
        topBar.addView(brandView)
        topBar.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))

        themeToggle = ThemeToggleView(context).apply {
            setDark(initialDark, animate = false)
        }
        topBar.addView(themeToggle, LinearLayout.LayoutParams(context.dp(38), context.dp(38)))

        val settingsWrap = FrameLayout(context)
        settingsBtn = ImageButton(context).apply {
            setImageResource(R.drawable.ic_sliders)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(context.dp(9), context.dp(9), context.dp(9), context.dp(9))
            contentDescription = context.getString(R.string.settings_title)
            filterTouchesWhenObscured = true
        }
        alertBadge = View(context).apply {
            isClickable = false
            isFocusable = false
        }
        settingsWrap.addView(settingsBtn, FrameLayout.LayoutParams(context.dp(38), context.dp(38)))
        val badgeLp = FrameLayout.LayoutParams(
            context.dp(8), context.dp(8), Gravity.TOP or Gravity.END
        ).apply {
            topMargin = context.dp(7)
            marginEnd = context.dp(7)
        }
        settingsWrap.addView(alertBadge, badgeLp)
        topBar.addView(settingsWrap, LinearLayout.LayoutParams(context.dp(38), context.dp(38)).apply {
            marginStart = context.dp(9)
        })
        return topBar
    }
}
