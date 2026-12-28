package io.github.kimi224.musicshield.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import io.github.kimi224.musicshield.R
import io.github.kimi224.musicshield.config.UserPreferences

internal class SettingsServiceRulesCards(
    private val context: Context,
    private val prefs: UserPreferences,
    private val p: UiPalette,
    onAccessibilityClick: () -> Unit,
    onAppDetailsClick: () -> Unit
) {
    private val w = SettingsWidgets(context)
    private lateinit var statusText: TextView
    private lateinit var statusDot: View
    private lateinit var accButton: Button
    private val switchViews = mutableListOf<Pair<PillSwitch, TextView>>()
    private val subRuleRows = mutableListOf<LinearLayout>()
    val serviceCard: LinearLayout
    val rulesCard: LinearLayout

    init {
        serviceCard = buildServiceCard(onAccessibilityClick, onAppDetailsClick)
        rulesCard = buildRulesCard()
    }

    private fun buildServiceCard(onAcc: () -> Unit, onDetails: () -> Unit): LinearLayout {
        val card = w.card(p)
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, context.dp(2), 0, 0)
        }
        statusDot = View(context).apply {
            background = circleBox(p.ok, context.dp(7))
        }
        row.addView(statusDot, LinearLayout.LayoutParams(context.dp(7), context.dp(7)).apply {
            marginEnd = context.dp(9)
        })
        statusText = w.text("", 12f, p.ok, true)
        row.addView(w.text(context.getString(R.string.svc_section_title), 12.5f, p.ink, true))
        row.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        row.addView(statusText)
        card.addView(row)

        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = context.dp(12) }
        }
        accButton = w.actionButton("", false, p)
        accButton.contentDescription = context.getString(R.string.btn_accessibility)
        accButton.setOnClickListener { onAcc() }
        val detailsBtn = w.actionButton(context.getString(R.string.btn_app_details_short), false, p)
        detailsBtn.contentDescription = context.getString(R.string.btn_app_settings)
        detailsBtn.setOnClickListener { onDetails() }
        btnRow.addView(accButton, LinearLayout.LayoutParams(0, context.dp(38), 1f).apply {
            marginEnd = context.dp(8)
        })
        btnRow.addView(detailsBtn, LinearLayout.LayoutParams(0, context.dp(38), 1f))
        card.addView(btnRow)

        val chevron = ImageView(context).apply {
            setImageResource(R.drawable.ic_chevron_down)
            imageTintList = ColorStateList.valueOf(p.muted)
        }
        val hintBody = w.text(context.getString(R.string.status_hint), 10.5f, p.muted).apply {
            visibility = View.GONE
            setPadding(context.dp(4), context.dp(4), context.dp(4), context.dp(2))
        }
        val hintHeader = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = context.dp(36)
            isClickable = true
            isFocusable = true
            filterTouchesWhenObscured = true
            background = rippleBox(context, p, Color.TRANSPARENT, 8)
            setPadding(context.dp(4), 0, context.dp(4), 0)
            addView(w.text(context.getString(R.string.restricted_hint_title), 10.5f, p.muted))
            addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
            addView(chevron, LinearLayout.LayoutParams(context.dp(14), context.dp(14)))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = context.dp(8) }
            contentDescription = context.getString(R.string.restricted_hint_title)
            setOnClickListener {
                val open = hintBody.visibility != View.VISIBLE
                hintBody.visibility = if (open) View.VISIBLE else View.GONE
                chevron.rotation = if (open) 180f else 0f
            }
        }
        card.addView(hintHeader)
        card.addView(hintBody)
        return card
    }

    private fun buildRulesCard(): LinearLayout {
        val card = w.card(p)
        val infoBtn = w.iconButton(R.drawable.ic_info, context.getString(R.string.rule_help_cd), p)
        card.addView(w.cardHeader(context.getString(R.string.rules_section_title), p, infoBtn))

        val helpBox = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBox(context, p.segBg, 10)
            setPadding(context.dp(11), context.dp(8), context.dp(11), context.dp(8))
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dp(10) }
        }
        val fullLines = listOf(
            context.getString(R.string.sw_target_music),
            context.getString(R.string.sw_promo_modal),
            context.getString(R.string.sw_splash_skip),
            context.getString(R.string.sw_jump_guard),
            context.getString(R.string.sw_reward_exit)
        )
        for (line in fullLines) {
            val dot = View(context).apply { background = circleBox(p.faint, context.dp(3)) }
            val lineRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, context.dp(3), 0, context.dp(3))
                addView(dot, LinearLayout.LayoutParams(context.dp(3), context.dp(3)).apply {
                    topMargin = context.dp(5)
                    marginEnd = context.dp(7)
                })
                addView(w.text(line, 10.5f, p.muted), LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
                ))
            }
            helpBox.addView(lineRow)
        }
        infoBtn.setOnClickListener {
            val open = helpBox.visibility != View.VISIBLE
            helpBox.visibility = if (open) View.VISIBLE else View.GONE
            infoBtn.alpha = if (open) 1f else 0.75f
        }
        card.addView(helpBox)

        val listBox = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val items = listOf<Pair<String, (Boolean) -> Unit>>(
            context.getString(R.string.sw_short_target) to { prefs.targetMusicEnabled = it },
            context.getString(R.string.sw_short_promo) to { prefs.promoModalEnabled = it },
            context.getString(R.string.sw_short_splash) to { prefs.splashSkipEnabled = it },
            context.getString(R.string.sw_short_jump) to { prefs.jumpGuardEnabled = it },
            context.getString(R.string.sw_short_reward) to { prefs.rewardExitEnabled = it }
        )
        items.forEachIndexed { idx, pair ->
            if (idx > 0) listBox.addView(w.divider(p))
            val (row, sw, tv) = w.switchRow(pair.first, pair.second, p)
            switchViews.add(sw to tv)
            if (idx > 0) subRuleRows.add(row)
            listBox.addView(row)
        }
        card.addView(listBox)
        return card
    }

    fun refreshService(level: ServiceLevel) {
        val dotColor = if (level == ServiceLevel.CONNECTED) p.ok else p.warn
        statusDot.background = circleBox(dotColor, context.dp(7))
        statusText.text = context.getString(
            when (level) {
                ServiceLevel.CONNECTED -> R.string.svc_short_connected
                ServiceLevel.PENDING -> R.string.svc_short_unbound
                ServiceLevel.OFF -> R.string.svc_short_off
            }
        )
        statusText.setTextColor(dotColor)
        statusText.contentDescription = when (level) {
            ServiceLevel.CONNECTED -> context.getString(R.string.status_enabled_connected)
            ServiceLevel.PENDING -> context.getString(R.string.status_enabled_not_bound)
            ServiceLevel.OFF -> context.getString(R.string.status_disabled)
        }

        val accent = level == ServiceLevel.OFF
        styleButton(
            accButton,
            context.getString(if (accent) R.string.btn_acc_go_short else R.string.btn_acc_settings_short),
            if (accent) p.onAccent else p.ink,
            rippleBox(context, p, if (accent) p.accent else p.buttonBg, 11, if (accent) null else p.buttonBorder),
            context
        )
    }

    fun refreshRules() {
        val values = listOf(
            prefs.targetMusicEnabled, prefs.promoModalEnabled, prefs.splashSkipEnabled,
            prefs.jumpGuardEnabled, prefs.rewardExitEnabled
        )
        switchViews.forEachIndexed { i, pair ->
            if (pair.first.isChecked != values[i]) pair.first.isChecked = values[i]
        }
        subRuleRows.forEach { (it.getChildAt(0) as TextView).alpha = if (values[0]) 1f else 0.45f }
    }
}
