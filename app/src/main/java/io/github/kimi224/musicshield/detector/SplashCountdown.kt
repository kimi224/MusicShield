package io.github.kimi224.musicshield.detector

import io.github.kimi224.musicshield.engine.SafetyFilters
import io.github.kimi224.musicshield.model.ClickMethod
import io.github.kimi224.musicshield.model.CountdownIdentity
import io.github.kimi224.musicshield.model.NodeData
import io.github.kimi224.musicshield.model.RuleKind
import io.github.kimi224.musicshield.model.RuleMatch
import io.github.kimi224.musicshield.model.ScreenSize
import io.github.kimi224.musicshield.model.WindowSnapshot
import io.github.kimi224.musicshield.rules.DefaultRules
import kotlin.math.abs

/** Narrow fallback for the top-left round skip control in HeyTap Music 40.17.7.1. */
internal object SplashCountdown {
    private val seconds = Regex("[0-9]{1,2}[sS秒]?")
    private val vipIds = setOf("com.heytap.music:id/free_vip_layout", "com.heytap.music:id/vip_no_ad_text")

    fun isSplashActivity(cls: String?): Boolean = when (cls) {
        "com.allsaints.music.SplashDefaultActivity",
        "com.allsaints.music.ui.splash.SplashActivity",
        "com.allsaints.ad.sjy.internal.splash.SplashActivity" -> true
        else -> false
    }

    fun detect(window: WindowSnapshot, screen: ScreenSize): RuleMatch? {
        if (window.packageName != DefaultRules.TARGET_MUSIC_PACKAGE || !isSplashActivity(window.activityClass)) {
            return null
        }
        val button = window.nodes.singleOrNull { isCandidate(it, screen) } ?: return null
        val cls = button.className ?: return null
        // Some SDK builds expose only a generic View. Require the separate, aligned VIP pill
        // as corroboration in that case. It is never the tap target.
        val markerId = if (isSdkCircle(cls)) null else {
            window.nodes.firstOrNull { isAdjacentMarker(button, it, screen) }?.viewId ?: return null
        }
        return RuleMatch(
            kind = RuleKind.SPLASH_SKIP,
            ruleId = if (markerId == null) "splash_circle" else "splash_circle_vip_row",
            signature = "splash|${window.windowId}|${button.shortViewId() ?: "skipNode"}",
            windowId = window.windowId,
            targetNodeIndex = button.index,
            left = button.left, top = button.top, right = button.right, bottom = button.bottom,
            preferredMethod = ClickMethod.ACTION_CLICK,
            targetViewId = button.viewId,
            activityClass = window.activityClass,
            countdown = CountdownIdentity(cls, markerId),
        )
    }

    fun matchesLive(
        match: RuleMatch,
        button: NodeData,
        markers: List<NodeData>,
        screen: ScreenSize,
    ): Boolean {
        val expected = match.countdown ?: return false
        if (!isSplashActivity(match.activityClass) || !isCandidate(button, screen)) return false
        if (button.className != expected.className || button.viewId != match.targetViewId) return false
        val tolerance = button.width / 8
        if (abs(match.left - button.left) > tolerance || abs(match.right - button.right) > tolerance ||
            abs(match.top - button.top) > tolerance || abs(match.bottom - button.bottom) > tolerance
        ) return false
        val markerId = expected.adjacentViewId ?: return isSdkCircle(expected.className)
        return markers.any { it.viewId == markerId && isAdjacentMarker(button, it, screen) }
    }

    private fun isSdkCircle(cls: String) = cls.endsWith(".TTCountdownViewForCircle")

    private fun isCandidate(node: NodeData, screen: ScreenSize): Boolean {
        if (!node.clickable || !SafetyFilters.isUsableNode(node, screen.width, screen.height)) return false
        val cls = node.className ?: return false
        if (!isSdkCircle(cls) && cls != "android.view.View") return false
        if (node.viewId != null && node.shortViewId()?.contains("skip", ignoreCase = true) != true) return false
        if (!isTimerLabel(node.text) || !isTimerLabel(node.contentDescription)) return false
        return node.left >= 0 && node.top >= 0 &&
            node.centerX.toDouble() in screen.width * 0.05..screen.width * 0.18 &&
            node.centerY.toDouble() in screen.height * 0.04..screen.height * 0.26 &&
            node.width.toDouble() in screen.width * 0.065..screen.width * 0.155 &&
            abs(node.width - node.height) <= node.width / 8
    }

    private fun isTimerLabel(label: String?): Boolean = label.isNullOrBlank() ||
        seconds.matches(label.trim().replace(" ", "")) || SafetyFilters.isSkipText(label)

    private fun isAdjacentMarker(button: NodeData, marker: NodeData, screen: ScreenSize): Boolean =
        marker.viewId in vipIds && SafetyFilters.isUsableNode(marker, screen.width, screen.height) &&
            marker.width >= button.width * 2 &&
            marker.left - button.right in 0..button.width &&
            abs(marker.centerY - button.centerY) <= button.height / 3
}
