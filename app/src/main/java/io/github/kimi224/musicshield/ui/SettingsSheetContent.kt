package io.github.kimi224.musicshield.ui

import android.content.Context
import android.widget.LinearLayout
import io.github.kimi224.musicshield.config.UserPreferences

internal class SettingsSheetContent(
    context: Context,
    prefs: UserPreferences,
    p: UiPalette,
    onAccessibilityClick: () -> Unit,
    onAppDetailsClick: () -> Unit
) {
    private val topCards = SettingsServiceRulesCards(
        context, prefs, p, onAccessibilityClick, onAppDetailsClick
    )
    private val statsCard = SettingsStatsCard(context, p)
    val root: LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(context.dp(16), 0, context.dp(16), context.dp(24))
        addView(topCards.serviceCard)
        addView(topCards.rulesCard)
        addView(statsCard.card)
    }

    fun refresh(level: ServiceLevel) {
        topCards.refreshService(level)
        topCards.refreshRules()
        statsCard.refresh()
    }
}
