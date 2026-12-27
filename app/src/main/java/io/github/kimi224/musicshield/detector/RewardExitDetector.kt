package io.github.kimi224.musicshield.detector

import io.github.kimi224.musicshield.engine.SafetyFilters
import io.github.kimi224.musicshield.model.ClickMethod
import io.github.kimi224.musicshield.model.NodeData
import io.github.kimi224.musicshield.model.RuleKind
import io.github.kimi224.musicshield.model.RuleMatch
import io.github.kimi224.musicshield.model.ScreenSize
import io.github.kimi224.musicshield.model.WindowSnapshot
import io.github.kimi224.musicshield.rules.RewardExitRules
import io.github.kimi224.musicshield.rules.RuleSet

/**
 * Safety net only: closes reward ads that auto-started without user intent.
 * Never clicks CTA buttons. Pacing is enforced by ActionLimiter.
 */
class RewardExitDetector {

    fun detect(
        window: WindowSnapshot,
        rules: RuleSet,
        screen: ScreenSize,
        nowMs: Long,
        rewardWindowFirstSeenMs: Long,
        lastUserInteractionMs: Long,
        userInitiatedSession: Boolean,
    ): RuleMatch? {
        val cfg = rules.rewardExit
        if (userInitiatedSession) return null
        if (!cfg.enabled || window.packageName !in rules.enabledPackages) return null
        if (!window.isActive && !window.isFocused) return null
        if (window.nodes.isEmpty() || SafetyFilters.isProtectedWindow(window, rules.safety)) return null

        val cls = window.activityClass.orEmpty()
        if (!cfg.classKeywords.any { cls.contains(it, ignoreCase = true) }) return null
        if (rewardWindowFirstSeenMs <= 0L || nowMs - rewardWindowFirstSeenMs !in 0..cfg.watchWindowMs) return null
        if (lastUserInteractionMs > 0L && nowMs - lastUserInteractionMs < cfg.userInteractionGraceMs) return null

        val closeNode = findRewardCloseNode(window, cfg, screen)
        if (closeNode != null) {
            val narrowClick = SafetyFilters.findNarrowClickableIndex(window.nodes, closeNode)
            val actionIndex = narrowClick ?: closeNode.index
            return RuleMatch(
                kind = RuleKind.REWARD_EXIT,
                ruleId = "reward_exit_close",
                signature = "rewardExit|${window.windowId}|close",
                windowId = window.windowId,
                targetNodeIndex = actionIndex,
                verifyNodeIndex = closeNode.index,
                left = closeNode.left,
                top = closeNode.top,
                right = closeNode.right,
                bottom = closeNode.bottom,
                preferredMethod = if (narrowClick != null) ClickMethod.ACTION_CLICK else ClickMethod.GESTURE_CENTER,
                targetViewId = closeNode.viewId,
                targetTextHint = if (closeNode.viewId == null) "关闭" else null,
                gestureX = closeNode.centerX,
                gestureY = closeNode.centerY,
                allowGestureFallback = true,
                activityClass = window.activityClass,
            )
        }

        return RuleMatch(
            kind = RuleKind.REWARD_EXIT,
            ruleId = "reward_exit_back",
            signature = "rewardExit|${window.windowId}|back",
            windowId = window.windowId,
            targetNodeIndex = -1,
            left = 0,
            top = 0,
            right = 0,
            bottom = 0,
            preferredMethod = ClickMethod.GLOBAL_BACK,
            allowGestureFallback = false,
            activityClass = window.activityClass,
        )
    }

    private fun findRewardCloseNode(window: WindowSnapshot, cfg: RewardExitRules, screen: ScreenSize): NodeData? {
        val maxArea = (screen.width.toLong() * screen.height * cfg.maxNodeAreaFraction).toLong()
        val forbiddenCta = listOf("立即前往", "去下载", "立即下载", "领取", "开通")
        return window.nodes
            .asSequence()
            .filter { node ->
                SafetyFilters.isUsableNode(node, screen.width, screen.height) &&
                    node.clickable &&
                    node.area in 1..maxArea &&
                    !node.hasAnyText(forbiddenCta)
            }
            .filter { node ->
                val idMatch = node.viewId?.let { id -> cfg.closeViewIdSuffixes.any { id.endsWith(it) } } == true
                val desc = node.contentDescription?.trim().orEmpty()
                val descMatch = cfg.closeDescriptionKeywords.any { d ->
                    d.isNotEmpty() && (desc == d || desc.startsWith("$d "))
                }
                idMatch || descMatch
            }
            .minByOrNull { it.area }
    }
}
