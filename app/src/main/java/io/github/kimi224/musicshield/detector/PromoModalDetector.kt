package io.github.kimi224.musicshield.detector

import io.github.kimi224.musicshield.engine.SafetyFilters
import io.github.kimi224.musicshield.model.ClickMethod
import io.github.kimi224.musicshield.model.RuleKind
import io.github.kimi224.musicshield.model.RuleMatch
import io.github.kimi224.musicshield.model.ScreenSize
import io.github.kimi224.musicshield.model.WindowSnapshot
import io.github.kimi224.musicshield.rules.RuleSet

class PromoModalDetector {

    fun detect(window: WindowSnapshot, rules: RuleSet, screen: ScreenSize): RuleMatch? {
        val cfg = rules.promoModal
        if (!cfg.enabled || window.packageName !in rules.enabledPackages) return null
        if (!window.isActive && !window.isFocused) return null
        if (window.nodes.isEmpty() || SafetyFilters.isProtectedWindow(window, rules.safety)) return null

        val strongAnchor = window.nodes.firstOrNull { node ->
            node.viewId in cfg.strongAnchorViewIds && SafetyFilters.isUsableNode(node, screen.width, screen.height)
        }
        val textAnchors = if (strongAnchor == null) {
            window.nodes.filter { node ->
                node.hasAnyText(cfg.anchorTextKeywords) && SafetyFilters.isUsableNode(node, screen.width, screen.height)
            }
        } else {
            emptyList()
        }
        if (strongAnchor == null && textAnchors.isEmpty()) return null

        val screenArea = (screen.width.toLong() * screen.height.toLong()).coerceAtLeast(1L)
        val maxCloseArea = (screenArea * cfg.maxCloseAreaFraction).toLong()

        val envelopeNodes = window.nodes.filter { node ->
            SafetyFilters.isUsableNode(node, screen.width, screen.height) &&
                (
                    node.viewId in cfg.modalContentViewIds ||
                        node.viewId in cfg.strongAnchorViewIds ||
                        (node.className?.contains("CardView") == true && node.area < screenArea * 0.8) ||
                        textAnchors.any { ta -> ta.index == node.index }
                )
        }
        if (envelopeNodes.isEmpty()) return null
        val m = cfg.modalEnvelopeMarginPx
        val minX = envelopeNodes.minOf { it.left } - m
        val minY = envelopeNodes.minOf { it.top } - m
        val maxX = envelopeNodes.maxOf { it.right } + m
        val maxY = envelopeNodes.maxOf { it.bottom } + m

        for (closeId in cfg.closeViewIds) {
            val candidate = window.nodes.firstOrNull { node ->
                node.viewId == closeId &&
                    SafetyFilters.isUsableNode(node, screen.width, screen.height) &&
                    node.area in 1..maxCloseArea &&
                    node.centerX in minX..maxX &&
                    node.centerY in minY..maxY
            } ?: continue

            val narrowClickIdx = SafetyFilters.findNarrowClickableIndex(window.nodes, candidate)
            val actionTarget = if (narrowClickIdx != null) window.nodes[narrowClickIdx] else candidate
            val anchorTag = strongAnchor?.shortViewId() ?: "textAnchor"

            return RuleMatch(
                kind = RuleKind.PROMO_MODAL,
                ruleId = "promo_modal_close",
                signature = "promo|${window.windowId}|$anchorTag|$closeId",
                windowId = window.windowId,
                targetNodeIndex = actionTarget.index,
                verifyNodeIndex = candidate.index,
                left = candidate.left,
                top = candidate.top,
                right = candidate.right,
                bottom = candidate.bottom,
                preferredMethod = if (narrowClickIdx != null) ClickMethod.ACTION_CLICK else ClickMethod.GESTURE_CENTER,
                targetViewId = candidate.viewId,
                gestureX = candidate.centerX,
                gestureY = candidate.centerY,
                allowGestureFallback = true,
                activityClass = window.activityClass,
            )
        }
        return null
    }
}
