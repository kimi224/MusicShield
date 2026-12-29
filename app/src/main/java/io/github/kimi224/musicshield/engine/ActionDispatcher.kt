package io.github.kimi224.musicshield.engine

import io.github.kimi224.musicshield.action.ActionLimiter
import io.github.kimi224.musicshield.model.ClickMethod
import io.github.kimi224.musicshield.model.RuleKind
import io.github.kimi224.musicshield.model.RuleMatch
import io.github.kimi224.musicshield.monitor.AttemptVerificationTracker
import io.github.kimi224.musicshield.stats.ActionHistory

/**
 * Single-threaded (worker) executor for RuleMatch decisions: rate limiting, verified close
 * execution, gesture timeout recovery and TTL-bounded verified close accounting.
 */
class ActionDispatcher(
    private val clock: Clock,
    private val scheduler: TaskScheduler,
    private val actionSink: ActionSink,
    private val logger: ShieldLogger,
    private val rescanCallback: (Long) -> Unit,
    private val onAutomationAction: () -> Unit,
    private val onAdCloseAttempt: () -> Unit,
) {
    private val limiter = ActionLimiter()
    private val verification = AttemptVerificationTracker(absentGraceMs = 60L, verifyTtlMs = 2_500L)

    private var generation: Int = 0
    private var gestureToken: Int = 0
    private var gestureInFlight: Boolean = false

    fun reset() {
        generation++
        gestureToken++
        gestureInFlight = false
        verification.reset()
    }

    fun onScanResult(bestMatch: RuleMatch?, allMatchedSigs: Set<String>, nowMs: Long) {
        val dismissals = verification.onScan(allMatchedSigs, nowMs)
        if (bestMatch != null && !gestureInFlight && limiter.canAttempt(bestMatch, nowMs)) {
            executeMatch(bestMatch, nowMs)
        }

        for (d in dismissals) {
            val label = labelFor(d.signature)
            ActionHistory.recordVerifiedDismiss(label, d.firstSeenToGoneMs)
            logger.log("METRIC verified_close label=$label first_to_gone_ms=${d.firstSeenToGoneMs}")
        }

        if (verification.hasPending) {
            rescanCallback(80L)
        }
    }

    private fun executeMatch(match: RuleMatch, now: Long) {
        limiter.recordAttempt(match, now)
        if (match.kind == RuleKind.PROMO_MODAL || match.kind == RuleKind.SPLASH_SKIP) {
            onAdCloseAttempt()
        }
        val label = labelFor(match.signature)

        when (match.preferredMethod) {
            ClickMethod.GLOBAL_BACK -> {
                val ok = actionSink.globalBack()
                ActionHistory.recordAction(label, "尝试退出意外激励页 (BACK=$ok)")
                logger.log("METRIC action label=$label method=GLOBAL_BACK ok=$ok")
                if (ok) onAttemptVerifiedStart(match.signature, now)
                rescanCallback(180L)
            }
            ClickMethod.ACTION_CLICK, ClickMethod.GESTURE_CENTER -> {
                val gen = generation
                val token = ++gestureToken
                val outcome = actionSink.executeClose(match) { completed ->
                    scheduler.schedule(0L) { onGestureFinished(completed, label, gen, token) }
                }
                logger.log(
                    "METRIC action label=$label outcome=$outcome method=${match.preferredMethod} rule=${match.ruleId}",
                )
                gestureInFlight = outcome == ActionOutcome.GESTURE_DISPATCHED
                when (outcome) {
                    ActionOutcome.ACTION_CLICK_OK,
                    ActionOutcome.GESTURE_DISPATCHED,
                    -> {
                        onAttemptVerifiedStart(match.signature, now)
                        onAutomationAction()
                        rescanCallback(80L)
                        if (outcome == ActionOutcome.GESTURE_DISPATCHED) {
                            scheduleGestureTimeout(gen, token, label)
                        }
                    }
                    ActionOutcome.TARGET_CHANGED -> rescanCallback(40L)
                    ActionOutcome.GESTURE_REJECTED -> {
                        ActionHistory.recordAction(label, "手势注入被系统拒绝")
                        rescanCallback(120L)
                    }
                }
            }
        }
    }

    private fun onAttemptVerifiedStart(signature: String, now: Long) {
        verification.onAttemptDispatched(signature, now)
        scheduler.schedule(2_600L) { verification.pruneExpired(clock.nowMs()) }
    }

    private fun scheduleGestureTimeout(gen: Int, token: Int, label: String) {
        scheduler.schedule(1_200L) {
            if (gen == generation && token == gestureToken && gestureInFlight) {
                gestureInFlight = false
                logger.log("METRIC gesture_timeout_reset label=$label")
                rescanCallback(80L)
            }
        }
    }

    private fun onGestureFinished(completed: Boolean, label: String, gen: Int, token: Int) {
        if (gen != generation || token != gestureToken) return
        gestureInFlight = false
        onAutomationAction()
        ActionHistory.recordAction(label, if (completed) "已注入手势点击" else "手势未完成")
        logger.log("METRIC gesture_done label=$label completed=$completed")
        rescanCallback(100L)
    }

    private fun labelFor(sig: String): String = when {
        sig.startsWith("promo") -> "免费畅听弹窗"
        sig.startsWith("splash") -> "开屏跳过"
        else -> "意外激励页"
    }
}
