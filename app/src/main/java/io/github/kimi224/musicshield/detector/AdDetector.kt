package io.github.kimi224.musicshield.detector

import io.github.kimi224.musicshield.model.RuleKind
import io.github.kimi224.musicshield.model.RuleMatch
import io.github.kimi224.musicshield.model.ScreenSize
import io.github.kimi224.musicshield.model.WindowSnapshot
import io.github.kimi224.musicshield.rules.RuleSet

class AdDetector(
    private val promoDetector: PromoModalDetector = PromoModalDetector(),
    private val splashDetector: SplashSkipDetector = SplashSkipDetector(),
    private val rewardDetector: RewardExitDetector = RewardExitDetector(),
) {

    /** During a user-initiated reward session returns no auto-close matches of any kind. */
    fun detectAll(
        windows: List<WindowSnapshot>,
        rules: RuleSet,
        screen: ScreenSize,
        nowMs: Long,
        rewardWindowFirstSeenMs: Long,
        lastUserInteractionMs: Long,
        promoSuppressUntilMs: Long,
        rewardUserInitiatedSession: Boolean = false,
    ): List<RuleMatch> {
        if (rewardUserInitiatedSession) return emptyList()

        val candidates = windows
            .asSequence()
            .filter { it.packageName in rules.enabledPackages }
            .sortedWith(compareByDescending<WindowSnapshot> { it.isActive }.thenByDescending { it.isFocused })
            .toList()

        val matches = LinkedHashMap<String, RuleMatch>()
        for (window in candidates) {
            if (nowMs >= promoSuppressUntilMs) {
                promoDetector.detect(window, rules, screen)?.let { matches.putIfAbsent(it.signature, it) }
            }
            splashDetector.detect(window, rules, screen, lastUserInteractionMs, nowMs)?.let {
                matches.putIfAbsent(it.signature, it)
            }
            rewardDetector.detect(
                window = window,
                rules = rules,
                screen = screen,
                nowMs = nowMs,
                rewardWindowFirstSeenMs = rewardWindowFirstSeenMs,
                lastUserInteractionMs = lastUserInteractionMs,
                userInitiatedSession = rewardUserInitiatedSession,
            )?.let { matches.putIfAbsent(it.signature, it) }
        }
        return matches.values.toList()
    }

    fun bestOf(matches: List<RuleMatch>): RuleMatch? = matches.minByOrNull { priorityOf(it.kind) }

    private fun priorityOf(kind: RuleKind): Int = when (kind) {
        RuleKind.PROMO_MODAL -> 0
        RuleKind.SPLASH_SKIP -> 1
        RuleKind.REWARD_EXIT -> 2
    }
}
