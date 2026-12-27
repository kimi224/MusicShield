package io.github.kimi224.musicshield.engine

import io.github.kimi224.musicshield.guard.JumpGuard
import io.github.kimi224.musicshield.rules.RuleSet
import io.github.kimi224.musicshield.stats.ActionHistory

/**
 * Single-threaded (worker) translator between pure JumpGuard decisions and Android side effects.
 * Resolves class hints from state events and reports honest Boolean outcomes.
 */
class GuardCoordinator(
    ownPackage: String,
    launcherPackages: Set<String>,
    initialRules: RuleSet,
    private val clock: Clock,
    private val scheduler: TaskScheduler,
    private val windowSource: WindowSource,
    private val actionSink: ActionSink,
    private val logger: ShieldLogger,
) {
    private val guard = JumpGuard(ownPackage, launcherPackages)
    private var currentRules: RuleSet = initialRules
    private val externalClassHints = HashMap<String, String>()

    fun onRulesChanged(rules: RuleSet) {
        currentRules = rules
        guard.reset()
    }

    fun onTargetWindow(rules: RuleSet, nowMs: Long) {
        currentRules = rules
        guard.onTargetWindow(rules.jumpGuard, nowMs)
    }

    fun onAdCloseAttempt(rules: RuleSet, nowMs: Long) {
        currentRules = rules
        guard.onAdCloseAttempt(rules.jumpGuard, nowMs)
    }

    fun onUserClickInTarget(rules: RuleSet, nowMs: Long) {
        currentRules = rules
        guard.onUserClickInTarget(rules.jumpGuard, nowMs)
    }

    fun onUserNavigatedOutside(rules: RuleSet) {
        currentRules = rules
        guard.onUserNavigatedOutside()
    }

    fun onExternalWindowEvent(rules: RuleSet, pkg: String, cls: String?, nowMs: Long) {
        currentRules = rules
        if (!cls.isNullOrBlank()) {
            if (externalClassHints.size > 64) externalClassHints.clear()
            externalClassHints[pkg] = cls
        }
        applyDecision(guard.onExternalWindowEvent(rules, pkg, cls, nowMs))
    }

    fun pauseForUserIntent() {
        guard.pauseForUserIntent()
    }

    fun onInterrupt() {
        guard.reset()
    }

    private fun applyDecision(decision: JumpGuard.Decision) {
        when (decision) {
            JumpGuard.Decision.None -> Unit
            JumpGuard.Decision.Disarm -> logger.log("METRIC jump_guard_disarm")
            is JumpGuard.Decision.VerifyExternal -> {
                for (delay in decision.delaysMs) {
                    scheduler.schedule(delay) {
                        val r = currentRules
                        applyDecision(guard.onVerifyTick(r, resolveForeground(), decision.incidentId, clock.nowMs()))
                    }
                }
            }
            is JumpGuard.Decision.CheckLauncherAgain -> {
                scheduler.schedule(760L) {
                    val r = currentRules
                    val fg = resolveForeground()
                    applyDecision(guard.onLauncherCheck(r, fg, decision.token, clock.nowMs()))
                }
            }
            is JumpGuard.Decision.PressBack -> {
                val ok = actionSink.globalBack()
                ActionHistory.recordAction("防跳转拦截", if (ok) "检测到误触外跳，已执行返回" else "返回指令未生效")
                logger.log("METRIC jump_guard_press_back ok=$ok inc=${decision.incidentId}")
                scheduler.schedule(380L) {
                    val r = currentRules
                    val fg = resolveForeground()
                    applyDecision(guard.onPostBackTick(r, fg, decision.incidentId, clock.nowMs()))
                }
            }
            JumpGuard.Decision.BringTargetFront -> {
                val targetPkg = currentRules.enabledPackages.firstOrNull()
                val ok = targetPkg != null && actionSink.bringTargetToFront(targetPkg)
                ActionHistory.recordAction("防跳转拦截", if (ok) "已拉回目标应用" else "拉回目标应用未成功")
                logger.log("METRIC jump_guard_bring_front ok=$ok")
            }
        }
    }

    private fun resolveForeground(): ForegroundWindow? {
        val fg = try {
            windowSource.currentForeground()
        } catch (t: Throwable) {
            null
        } ?: return null
        val hint = externalClassHints[fg.packageName] ?: fg.classHint
        return fg.copy(classHint = hint)
    }
}
