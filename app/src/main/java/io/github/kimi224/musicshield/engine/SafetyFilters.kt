package io.github.kimi224.musicshield.engine

import io.github.kimi224.musicshield.model.NodeData
import io.github.kimi224.musicshield.model.WindowSnapshot
import io.github.kimi224.musicshield.rules.SafetyRules

object SafetyFilters {
    private val COUNTDOWN_AFTER_SKIP = Regex("[0-9]+[sS秒]")
    private val COUNTDOWN_BEFORE_SKIP = Regex("[0-9]+[sS秒]跳过")

    fun isProtectedPackage(pkg: String?, safety: SafetyRules): Boolean =
        pkg != null && pkg in safety.protectedPackages

    fun isProtectedWindow(window: WindowSnapshot, safety: SafetyRules): Boolean {
        if (isProtectedPackage(window.packageName, safety)) return true
        if (isProtectedClass(window.activityClass, safety)) return true
        return window.nodes.any { node -> node.hasAnyText(safety.protectedTextKeywords) }
    }

    fun isProtectedClass(className: String?, safety: SafetyRules): Boolean {
        if (className.isNullOrBlank()) return false
        return safety.protectedWindowClassKeywords.any { keyword -> className.contains(keyword, ignoreCase = true) }
    }

    /**
     * Matches "跳过", "跳过广告", "跳过 3", "跳过5s", "3s跳过" and similar,
     * without matching CTA phrases like "立即跳过会员优惠".
     */
    fun isSkipText(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        val s = raw.trim().replace(" ", "")
        if (s == "跳过" || s == "跳过广告") return true
        if (COUNTDOWN_BEFORE_SKIP.matches(s)) return true
        if (s.startsWith("跳过")) {
            val rest = s.removePrefix("跳过")
            return rest.isNotEmpty() && rest.all { it.isDigit() } || COUNTDOWN_AFTER_SKIP.matches(rest)
        }
        return false
    }

    fun isUsableNode(node: NodeData, screenW: Int, screenH: Int): Boolean {
        if (!node.visible || !node.enabled) return false
        if (node.width <= 0 || node.height <= 0) return false
        if (node.centerX !in 0..screenW || node.centerY !in 0..screenH) return false
        return true
    }

    /** Only accepts narrow clickable wrappers, never full-card or ad-body containers. */
    fun findNarrowClickableIndex(nodes: List<NodeData>, node: NodeData): Int? {
        var curIndex = node.index
        var steps = 0
        while (steps <= 2) {
            val cur = nodes.getOrNull(curIndex)?.takeIf { it.index == curIndex } ?: return null
            if (cur.clickable) {
                val ratio = cur.area.toDouble() / node.area.coerceAtLeast(1)
                return if (ratio <= 3.0 && cur.width <= node.width * 3) cur.index else null
            }
            curIndex = cur.parentIndex
            steps++
        }
        return null
    }

    fun containsAny(window: WindowSnapshot, keywords: List<String>): Boolean =
        window.nodes.any { it.hasAnyText(keywords) }

    /** Pure predicate used by AndroidActionSink after refresh() to verify live node identity. */
    fun matchesLiveNodeIdentity(
        liveViewId: String?,
        liveText: String?,
        liveDesc: String?,
        expectedViewId: String?,
        textHint: String?,
    ): Boolean {
        if (expectedViewId != null && liveViewId != expectedViewId) return false
        if (expectedViewId == null && textHint.isNullOrEmpty()) return false
        if (!textHint.isNullOrEmpty()) {
            val t = liveText.orEmpty()
            val d = liveDesc.orEmpty()
            if (!t.contains(textHint) && !d.contains(textHint)) return false
        }
        return true
    }
}
