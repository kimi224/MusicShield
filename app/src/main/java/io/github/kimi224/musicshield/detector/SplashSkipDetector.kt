package io.github.kimi224.musicshield.detector

import io.github.kimi224.musicshield.engine.SafetyFilters
import io.github.kimi224.musicshield.model.ClickMethod
import io.github.kimi224.musicshield.model.RuleKind
import io.github.kimi224.musicshield.model.RuleMatch
import io.github.kimi224.musicshield.model.ScreenSize
import io.github.kimi224.musicshield.model.WindowSnapshot
import io.github.kimi224.musicshield.rules.RuleSet
import io.github.kimi224.musicshield.rules.SplashRules

class SplashSkipDetector {

    fun detect(
        window: WindowSnapshot,
        rules: RuleSet,
        screen: ScreenSize,
        lastUserClickMs: Long,
        nowMs: Long,
    ): RuleMatch? {
        val cfg = rules.splash
        if (!cfg.enabled || window.packageName !in rules.enabledPackages) return null
        if (!window.isActive && !window.isFocused) return null
        if (window.nodes.isEmpty() || SafetyFilters.isProtectedWindow(window, rules.safety)) return null

        val cls = window.activityClass.orEmpty()
        if (cls.isNotEmpty() && cfg.excludeActivityKeywords.any { cls.contains(it, ignoreCase = true) }) return null
        if (!hasAdContext(window, cfg)) return null
        if (SafetyFilters.containsAny(window, cfg.rewardMarkerKeywords)) return null
        if (lastUserClickMs > 0L && nowMs - lastUserClickMs < cfg.userClickGraceMs) return null

        val maxW = (screen.width * cfg.maxNodeWidthFraction).toInt()
        val maxH = (screen.height * cfg.maxNodeHeightFraction).toInt()

        val best = window.nodes.asSequence()
            .filter { node ->
                val label = node.text.takeUnless { it.isNullOrBlank() } ?: node.contentDescription
                SafetyFilters.isUsableNode(node, screen.width, screen.height) &&
                    SafetyFilters.isSkipText(label) &&
                    node.width in cfg.minNodeWidthPx..maxW &&
                    node.height in cfg.minNodeHeightPx..maxH &&
                    isInCornerBand(node.centerX, node.centerY, cfg, screen)
            }
            .minByOrNull { it.area }
            ?: return SplashCountdown.detect(window, screen)

        val narrowClick = SafetyFilters.findNarrowClickableIndex(window.nodes, best)
        val actionIndex = if (best.clickable) best.index else (narrowClick ?: best.index)
        val method = if (best.clickable || narrowClick != null) {
            ClickMethod.ACTION_CLICK
        } else {
            ClickMethod.GESTURE_CENTER
        }

        return RuleMatch(
            kind = RuleKind.SPLASH_SKIP,
            ruleId = "splash_skip",
            signature = "splash|${window.windowId}|${best.shortViewId() ?: "skipNode"}",
            windowId = window.windowId,
            targetNodeIndex = actionIndex,
            verifyNodeIndex = best.index,
            left = best.left,
            top = best.top,
            right = best.right,
            bottom = best.bottom,
            preferredMethod = method,
            targetViewId = best.viewId,
            targetTextHint = if (best.viewId == null) "跳过" else null,
            gestureX = best.centerX,
            gestureY = best.centerY,
            allowGestureFallback = true,
            activityClass = window.activityClass,
        )
    }

    private fun hasAdContext(window: WindowSnapshot, cfg: SplashRules): Boolean {
        val cls = window.activityClass.orEmpty()
        if (cfg.activityContextKeywords.any { cls.contains(it, ignoreCase = true) }) return true
        return window.nodes.any { node ->
            val hasSkipId = node.shortViewId()?.contains("skip", ignoreCase = true) == true
            val isAdBadge = node.text?.trim() == "广告" || node.contentDescription?.trim() == "广告"
            hasSkipId || isAdBadge
        }
    }

    private fun isInCornerBand(cx: Int, cy: Int, cfg: SplashRules, screen: ScreenSize): Boolean {
        val inSideBand = cx <= screen.width * cfg.sideMarginFraction ||
            cx >= screen.width * (1.0 - cfg.sideMarginFraction)
        val inYBand = cy <= screen.height * cfg.topRegionMaxYFraction ||
            cy >= screen.height * cfg.bottomRegionMinYFraction
        return inSideBand && inYBand
    }
}
