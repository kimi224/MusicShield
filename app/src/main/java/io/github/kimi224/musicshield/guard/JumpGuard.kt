package io.github.kimi224.musicshield.guard

import io.github.kimi224.musicshield.engine.ForegroundWindow
import io.github.kimi224.musicshield.engine.SafetyFilters
import io.github.kimi224.musicshield.rules.JumpGuardRules
import io.github.kimi224.musicshield.rules.RuleSet

/**
 * Pure single-incident state machine (IDLE -> VERIFYING -> BACK_PENDING -> IDLE).
 * Launch window and post-close window have independent expiry deadlines.
 */
class JumpGuard(
    private val ownPackage: String,
    private val launcherPackages: Set<String>,
    private val launcherDisarmConfirmMs: Long = 700L,
) {
    private enum class Phase { IDLE, VERIFYING, BACK_PENDING }

    sealed class Decision {
        object None : Decision()
        object Disarm : Decision()
        data class VerifyExternal(val incidentId: Long, val delaysMs: List<Long>) : Decision()
        data class CheckLauncherAgain(val token: Long) : Decision()
        data class PressBack(val incidentId: Long) : Decision()
        object BringTargetFront : Decision()
    }

    private var phase: Phase = Phase.IDLE
    private var incidentId: Long = 0L
    private var lastTargetWindowMs: Long = 0L
    private var launchGuardUntilMs: Long = 0L
    private var closeGuardUntilMs: Long = 0L
    private var lastAdCloseAtMs: Long = 0L
    private var lastUserClickInTargetMs: Long = 0L
    private var launcherCandidateSinceMs: Long = 0L
    private var rescuesInSession: Int = 0
    private var disarmedByUserLeave: Boolean = false
    private val recentRescues = ArrayDeque<Long>()

    fun reset() {
        incidentId++
        phase = Phase.IDLE
        lastTargetWindowMs = 0L
        launchGuardUntilMs = 0L
        closeGuardUntilMs = 0L
        lastAdCloseAtMs = 0L
        lastUserClickInTargetMs = 0L
        launcherCandidateSinceMs = 0L
        rescuesInSession = 0
        disarmedByUserLeave = false
        recentRescues.clear()
    }

    fun onTargetWindow(rules: JumpGuardRules, nowMs: Long) {
        if (!rules.enabled) return
        if (nowMs - lastTargetWindowMs > 30_000L || lastTargetWindowMs == 0L) rescuesInSession = 0
        lastTargetWindowMs = nowMs
        launchGuardUntilMs = maxOf(launchGuardUntilMs, nowMs + rules.strictWindowAfterLaunchMs)
        disarmedByUserLeave = false
        launcherCandidateSinceMs = 0L
        phase = Phase.IDLE
        incidentId++
    }

    fun onUserClickInTarget(rules: JumpGuardRules, nowMs: Long) {
        lastUserClickInTargetMs = nowMs
        cancelIncidentOnly()
    }

    /** User clicked SystemUI/Launcher, entered Recents, or otherwise deliberately left target. */
    fun onUserNavigatedOutside() {
        disarmedByUserLeave = true
        cancelIncidentOnly()
    }

    fun onAdCloseAttempt(rules: JumpGuardRules, nowMs: Long) {
        if (!rules.enabled) return
        lastAdCloseAtMs = nowMs
        closeGuardUntilMs = maxOf(closeGuardUntilMs, nowMs + rules.windowAfterAdCloseMs)
    }

    fun pauseForUserIntent() {
        disarmedByUserLeave = true
        cancelIncidentOnly()
    }

    fun onExternalWindowEvent(rules: RuleSet, pkg: String, cls: String?, nowMs: Long): Decision {
        if (!canConsider(rules, nowMs) || disarmedByUserLeave || isProtectedTarget(pkg, cls, rules)) {
            return Decision.None
        }
        if (phase != Phase.IDLE) return Decision.None
        if (!hasRemainingCap(rules.jumpGuard, nowMs)) {
            disarmedByUserLeave = true
            return Decision.Disarm
        }
        phase = Phase.VERIFYING
        incidentId++
        return Decision.VerifyExternal(incidentId, rules.jumpGuard.verifyDelaysMs)
    }

    fun onVerifyTick(rules: RuleSet, fg: ForegroundWindow?, incId: Long, nowMs: Long): Decision {
        if (incId != incidentId || phase != Phase.VERIFYING) return Decision.None
        if (!canConsider(rules, nowMs) || disarmedByUserLeave) {
            phase = Phase.IDLE
            return Decision.None
        }
        val pkg = fg?.packageName
        if (pkg == null || pkg in rules.enabledPackages) {
            phase = Phase.IDLE
            launcherCandidateSinceMs = 0L
            return Decision.None
        }
        if (isProtectedTarget(pkg, fg.classHint, rules)) {
            phase = Phase.IDLE
            return Decision.None
        }
        if (pkg in launcherPackages) {
            phase = Phase.IDLE
            return markLauncherCandidate(nowMs)
        }
        if (isUserDrivenClickWindow(rules.jumpGuard, nowMs)) {
            phase = Phase.IDLE
            return Decision.None
        }
        return beginBackPending(rules.jumpGuard, nowMs)
    }

    fun onLauncherCheck(rules: RuleSet, fg: ForegroundWindow?, token: Long, nowMs: Long): Decision {
        if (token == 0L || launcherCandidateSinceMs != token) return Decision.None
        val pkg = fg?.packageName ?: return Decision.None
        if (pkg in rules.enabledPackages || isProtectedTarget(pkg, fg.classHint, rules)) {
            launcherCandidateSinceMs = 0L
            return Decision.None
        }
        if (pkg in launcherPackages && nowMs - launcherCandidateSinceMs >= launcherDisarmConfirmMs - 30L) {
            disarmedByUserLeave = true
            launcherCandidateSinceMs = 0L
            return Decision.Disarm
        }
        return Decision.None
    }

    fun onPostBackTick(rules: RuleSet, fg: ForegroundWindow?, incId: Long, nowMs: Long): Decision {
        if (incId != incidentId || phase != Phase.BACK_PENDING) return Decision.None
        phase = Phase.IDLE
        if (!canConsider(rules, nowMs) || disarmedByUserLeave) return Decision.None
        val pkg = fg?.packageName
        if (pkg == null || pkg in rules.enabledPackages || isProtectedTarget(pkg, fg?.classHint, rules)) {
            return Decision.None
        }
        if (pkg in launcherPackages) return Decision.None
        return Decision.BringTargetFront
    }

    private fun cancelIncidentOnly() {
        phase = Phase.IDLE
        incidentId++
    }

    private fun markLauncherCandidate(nowMs: Long): Decision {
        if (launcherCandidateSinceMs == 0L) {
            launcherCandidateSinceMs = nowMs
            return Decision.CheckLauncherAgain(launcherCandidateSinceMs)
        }
        return Decision.None
    }

    private fun beginBackPending(cfg: JumpGuardRules, nowMs: Long): Decision {
        if (!hasRemainingCap(cfg, nowMs)) {
            disarmedByUserLeave = true
            phase = Phase.IDLE
            return Decision.Disarm
        }
        rescuesInSession++
        recentRescues.addLast(nowMs)
        phase = Phase.BACK_PENDING
        return Decision.PressBack(incidentId)
    }

    private fun hasRemainingCap(cfg: JumpGuardRules, nowMs: Long): Boolean {
        pruneRescues(nowMs)
        return rescuesInSession < cfg.maxRescuesPerSession && recentRescues.size < cfg.maxRescuesPerMinute
    }

    private fun isUserDrivenClickWindow(cfg: JumpGuardRules, nowMs: Long): Boolean =
        lastUserClickInTargetMs > lastAdCloseAtMs &&
            lastUserClickInTargetMs > 0L &&
            nowMs - lastUserClickInTargetMs in 0 until cfg.userClickGraceMs

    private fun canConsider(rules: RuleSet, nowMs: Long): Boolean {
        if (!rules.jumpGuard.enabled || rules.enabledPackages.isEmpty()) return false
        val launchOk = lastTargetWindowMs > 0L && nowMs in lastTargetWindowMs..launchGuardUntilMs
        val closeOk = lastAdCloseAtMs > 0L && nowMs in lastAdCloseAtMs..closeGuardUntilMs
        return launchOk || closeOk
    }

    private fun isProtectedTarget(pkg: String, cls: String?, rules: RuleSet): Boolean =
        pkg.isBlank() || pkg == ownPackage ||
            SafetyFilters.isProtectedPackage(pkg, rules.safety) ||
            SafetyFilters.isProtectedClass(cls, rules.safety)

    private fun pruneRescues(nowMs: Long) {
        while (recentRescues.isNotEmpty() && nowMs - recentRescues.first() >= 60_000L) {
            recentRescues.removeFirst()
        }
    }
}
