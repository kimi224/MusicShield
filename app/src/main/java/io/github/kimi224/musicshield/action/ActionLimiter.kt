package io.github.kimi224.musicshield.action

import io.github.kimi224.musicshield.model.ClickMethod
import io.github.kimi224.musicshield.model.RuleKind
import io.github.kimi224.musicshield.model.RuleMatch

/**
 * Prevents tap storms, self-reopening ad loops and runaway automation.
 * Pure Kotlin and single-threaded (owned by the engine worker thread).
 */
class ActionLimiter(
    private val globalWindowMs: Long = 60_000L,
    private val globalMaxPerWindow: Int = 24,
) {
    private data class Record(val times: ArrayDeque<Long> = ArrayDeque())

    private val records = HashMap<String, Record>()
    private val globalTimes = ArrayDeque<Long>()

    fun canAttempt(match: RuleMatch, nowMs: Long): Boolean {
        pruneGlobal(nowMs)
        if (globalTimes.size >= globalMaxPerWindow) return false

        val (cooldownMs, maxAttempts, attemptWindowMs) = limitsFor(match)
        val rec = records.getOrPut(match.signature) { Record() }
        pruneRecord(rec, nowMs, attemptWindowMs)
        if (rec.times.isNotEmpty() && nowMs - rec.times.last() < cooldownMs) return false
        return rec.times.size < maxAttempts
    }

    fun recordAttempt(match: RuleMatch, nowMs: Long) {
        val (_, _, attemptWindowMs) = limitsFor(match)
        val rec = records.getOrPut(match.signature) { Record() }
        pruneRecord(rec, nowMs, attemptWindowMs)
        rec.times.addLast(nowMs)
        pruneGlobal(nowMs)
        globalTimes.addLast(nowMs)
        if (records.size > 256) {
            records.entries.removeIf { (_, r) ->
                r.times.isEmpty() || nowMs - r.times.last() > globalWindowMs
            }
        }
    }

    fun reset() {
        records.clear()
        globalTimes.clear()
    }

    private fun pruneRecord(rec: Record, nowMs: Long, windowMs: Long) {
        while (rec.times.isNotEmpty() && nowMs - rec.times.first() >= windowMs) {
            rec.times.removeFirst()
        }
    }

    private fun pruneGlobal(nowMs: Long) {
        while (globalTimes.isNotEmpty() && nowMs - globalTimes.first() >= globalWindowMs) {
            globalTimes.removeFirst()
        }
    }

    private fun limitsFor(match: RuleMatch): Triple<Long, Int, Long> = when (match.kind) {
        RuleKind.PROMO_MODAL -> Triple(450L, 3, 8_000L)
        RuleKind.SPLASH_SKIP ->
            if (match.preferredMethod == ClickMethod.GESTURE_CENTER) {
                Triple(600L, 4, 8_000L)
            } else {
                Triple(400L, 4, 8_000L)
            }
        RuleKind.REWARD_EXIT ->
            if (match.preferredMethod == ClickMethod.GLOBAL_BACK) {
                Triple(1_600L, 2, 20_000L)
            } else {
                Triple(1_200L, 3, 20_000L)
            }
    }
}
