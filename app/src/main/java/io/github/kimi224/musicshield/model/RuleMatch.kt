package io.github.kimi224.musicshield.model

enum class RuleKind { PROMO_MODAL, SPLASH_SKIP, REWARD_EXIT }

enum class ClickMethod { ACTION_CLICK, GESTURE_CENTER, GLOBAL_BACK }

/** Extra identity required to revalidate a textless splash button before acting. */
data class CountdownIdentity(val className: String, val adjacentViewId: String?)

/**
 * Immutable action plan.
 * [targetNodeIndex] receives ACTION_CLICK (candidate itself or narrow clickable wrapper).
 * [verifyNodeIndex] is the candidate close/skip node whose live identity is verified;
 * [left]..[bottom] and [targetViewId]/[targetTextHint] describe that candidate node.
 */
data class RuleMatch(
    val kind: RuleKind,
    val ruleId: String,
    val signature: String,
    val windowId: Int,
    val targetNodeIndex: Int,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val preferredMethod: ClickMethod,
    val verifyNodeIndex: Int = targetNodeIndex,
    val targetViewId: String? = null,
    val targetTextHint: String? = null,
    val gestureX: Int = (left + right) / 2,
    val gestureY: Int = (top + bottom) / 2,
    val allowGestureFallback: Boolean = true,
    val activityClass: String? = null,
    val countdown: CountdownIdentity? = null,
) {
    val centerX: Int get() = (left + right) / 2
    val centerY: Int get() = (top + bottom) / 2
}
