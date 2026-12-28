package io.github.kimi224.musicshield.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.PathInterpolator
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import io.github.kimi224.musicshield.R
import io.github.kimi224.musicshield.config.UserPreferences

internal class SettingsSheetDialog(
    context: Context,
    prefs: UserPreferences,
    palette: UiPalette,
    onAccessibilityClick: () -> Unit,
    onAppDetailsClick: () -> Unit,
    private val onDialogDismissed: () -> Unit
) : Dialog(context, R.style.Theme_MusicShield_Sheet) {
    private val p = palette
    private val sheetColumn: LinearLayout
    private val grabHeader: LinearLayout
    private val content: SettingsSheetContent
    private val drawerEase = PathInterpolator(0.32f, 0.72f, 0f, 1f)
    private var closeAnimator: ValueAnimator? = null

    init {
        setCancelable(true)
        setCanceledOnTouchOutside(true)

        val surface = MaxHeightLinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBox(context, p.sheet, 26, p.cardBorder, topRadiusOnly = true)
        }
        sheetColumn = surface

        grabHeader = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val handleBox = android.widget.FrameLayout(context)
        val handle = View(context).apply { background = roundedBox(context, p.handle, 3) }
        handleBox.addView(
            handle, android.widget.FrameLayout.LayoutParams(context.dp(36), context.dp(5), Gravity.CENTER)
        )
        grabHeader.addView(handleBox, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, context.dp(22)
        ))

        val headerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(context.dp(20), 0, context.dp(16), context.dp(8))
        }
        val title = TextView(context).apply {
            text = context.getString(R.string.settings_title)
            textSize = 18f
            setTextColor(p.ink)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        val closeBtn = ImageButton(context).apply {
            setImageResource(R.drawable.ic_close)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(context.dp(8), context.dp(8), context.dp(8), context.dp(8))
            imageTintList = ColorStateList.valueOf(p.muted)
            background = rippleBox(context, p, 0x121E1A16, 16)
            contentDescription = context.getString(R.string.close_settings)
            filterTouchesWhenObscured = true
            setOnClickListener { dismiss() }
        }
        headerRow.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        headerRow.addView(closeBtn, LinearLayout.LayoutParams(context.dp(32), context.dp(32)))
        grabHeader.addView(headerRow)

        content = SettingsSheetContent(context, prefs, p, onAccessibilityClick, onAppDetailsClick)
        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            isFillViewport = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            addView(content.root)
        }

        sheetColumn.addView(grabHeader, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        sheetColumn.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        surface.maxHeightPx = (context.resources.displayMetrics.heightPixels * 0.85f).toInt()

        setContentView(sheetColumn)
        SheetDragHelper(grabHeader, sheetColumn) { dismissAfterDrag() }

        setOnDismissListener {
            closeAnimator?.cancel()
            sheetColumn.translationY = 0f
            onDialogDismissed()
        }
    }

    fun showSheet() {
        closeAnimator?.cancel()
        window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            statusBarColor = Color.TRANSPARENT
            navigationBarColor = Color.TRANSPARENT
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(0.42f)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                isNavigationBarContrastEnforced = false
            }
            setWindowAnimations(R.style.MusicShieldSheetAnimation)
            val lp = attributes
            lp.gravity = Gravity.BOTTOM
            lp.width = WindowManager.LayoutParams.MATCH_PARENT
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT
            attributes = lp
        }
        super.show()
        window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
        window?.decorView?.post {
            window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
        }
    }

    fun refreshContent(level: ServiceLevel) {
        content.refresh(level)
    }

    private fun dismissAfterDrag() {
        if (closeAnimator != null) return

        val target = maxOf(sheetColumn.height.toFloat(), context.dpF(300f))
        closeAnimator = ValueAnimator.ofFloat(sheetColumn.translationY, target).apply {
            duration = 190L
            interpolator = PathInterpolator(0.4f, 0f, 1f, 1f)
            addUpdateListener { sheetColumn.translationY = it.animatedValue as Float }
            addListener(object : AnimatorListenerAdapter() {
                private var finished = false
                override fun onAnimationEnd(animation: Animator) {
                    if (finished) return
                    finished = true
                    if (isShowing) {
                        window?.setWindowAnimations(0)
                        dismiss()
                        window?.setWindowAnimations(R.style.MusicShieldSheetAnimation)
                    }
                }
            })
            start()
        }
    }

    private class MaxHeightLinearLayout(context: Context) : LinearLayout(context) {
        var maxHeightPx: Int = Int.MAX_VALUE
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val mode = MeasureSpec.getMode(heightMeasureSpec)
            val size = MeasureSpec.getSize(heightMeasureSpec)
            val cap = if (mode == MeasureSpec.UNSPECIFIED) maxHeightPx else minOf(size, maxHeightPx)
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(cap.coerceAtLeast(0), MeasureSpec.AT_MOST))
        }
    }
}
