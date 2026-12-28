package io.github.kimi224.musicshield.ui

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.widget.LinearLayout
import io.github.kimi224.musicshield.R
import io.github.kimi224.musicshield.stats.ActionHistory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal class SettingsStatsCard(private val context: Context, private val p: UiPalette) {
    private val w = SettingsWidgets(context)
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)
    private var lastVersion = Long.MIN_VALUE
    private val metricCountBox = LinearLayout(context)
    private val metricMsBox = LinearLayout(context)
    private val historyBox = LinearLayout(context)
    val card: LinearLayout

    init {
        card = w.card(p)
        val clearBtn = w.text(context.getString(R.string.clear_stats_short), 11.5f, p.muted, true).apply {
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            filterTouchesWhenObscured = true
            background = rippleBox(context, p, Color.TRANSPARENT, 8)
            contentDescription = context.getString(R.string.btn_clear_stats)
            setOnClickListener {
                ActionHistory.clear()
                lastVersion = Long.MIN_VALUE
            }
        }
        card.addView(w.cardHeader(context.getString(R.string.stats_section_title), p, clearBtn))

        val metricRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            background = roundedBox(context, p.segBg, 12)
        }
        val vDiv = android.view.View(context).apply { setBackgroundColor(p.divider) }
        metricRow.addView(metricCountBox, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        metricRow.addView(vDiv, LinearLayout.LayoutParams(context.dp(1), LinearLayout.LayoutParams.MATCH_PARENT))
        metricRow.addView(metricMsBox, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        card.addView(metricRow)

        historyBox.orientation = LinearLayout.VERTICAL
        card.addView(historyBox, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = context.dp(8) })
    }

    fun refresh() {
        if (metricCountBox.childCount > 0 && lastVersion == ActionHistory.version) return
        rebuildMetrics()
        rebuildHistory()
        lastVersion = ActionHistory.version
    }

    private fun rebuildMetrics() {
        metricCountBox.removeAllViews()
        metricCountBox.addView(
            w.metricTile(ActionHistory.closedCount.toString(), "", context.getString(R.string.stat_closed_cap), p)
        )
        metricMsBox.removeAllViews()
        val hasMs = ActionHistory.lastDismissMs >= 0L
        metricMsBox.addView(
            w.metricTile(
                if (hasMs) ActionHistory.lastDismissMs.toString() else "—",
                if (hasMs) context.getString(R.string.stat_ms_unit) else "",
                context.getString(R.string.stat_ms_cap), p
            )
        )
    }

    private fun rebuildHistory() {
        historyBox.removeAllViews()
        val items = ActionHistory.snapshot().take(10)
        if (items.isEmpty()) {
            historyBox.addView(w.text(context.getString(R.string.history_empty), 11f, p.faint).apply {
                setPadding(0, context.dp(8), 0, context.dp(2))
            })
            return
        }
        items.forEachIndexed { idx, entry ->
            if (idx > 0) historyBox.addView(w.divider(p))
            val ts = timeFormat.format(Date(entry.timestampMs))
            historyBox.addView(w.historyRow(HistoryFormatter.toRow(ts, entry.label, entry.detail), p))
        }
    }
}
