package io.github.kimi224.musicshield.action

import io.github.kimi224.musicshield.model.ClickMethod
import io.github.kimi224.musicshield.model.RuleKind
import io.github.kimi224.musicshield.model.RuleMatch
import io.github.kimi224.musicshield.monitor.AttemptVerificationTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionLimiterAndVerificationTest {

    private fun match(sig: String = "s1") =
        RuleMatch(RuleKind.PROMO_MODAL, "r", sig, 1, 1, 10, 10, 60, 60, ClickMethod.ACTION_CLICK)

    @Test
    fun `limiter enforces cooldown and max attempts per signature window`() {
        val limiter = ActionLimiter(globalWindowMs = 60_000L, globalMaxPerWindow = 50)
        val m = match()

        assertTrue(limiter.canAttempt(m, 1_000L))
        limiter.recordAttempt(m, 1_000L)
        assertFalse(limiter.canAttempt(m, 1_100L))
        assertTrue(limiter.canAttempt(m, 1_500L))

        limiter.recordAttempt(m, 1_500L)
        limiter.recordAttempt(m, 2_000L)
        assertFalse(limiter.canAttempt(m, 3_000L))
        assertTrue(limiter.canAttempt(m, 9_500L))
    }

    @Test
    fun `limiter global cap protects against cross signature storms`() {
        val limiter = ActionLimiter(globalWindowMs = 60_000L, globalMaxPerWindow = 3)
        for (i in 0 until 3) {
            val m = match("sig-$i")
            assertTrue(limiter.canAttempt(m, 1_000L))
            limiter.recordAttempt(m, 1_000L)
        }
        assertFalse(limiter.canAttempt(match("sig-new"), 2_000L))
    }

    @Test
    fun `verification tracker ignores brief flicker and confirms sustained absence`() {
        val tracker = AttemptVerificationTracker(absentGraceMs = 60L, verifyTtlMs = 2_500L)
        tracker.onAttemptDispatched("a", 1_000L)
        tracker.onScan(setOf("a"), 1_040L)
        assertTrue(tracker.onScan(emptySet(), 1_060L).isEmpty())
        assertTrue(tracker.onScan(setOf("a"), 1_080L).isEmpty())

        tracker.onScan(emptySet(), 1_100L)
        tracker.onScan(emptySet(), 1_140L)
        val out = tracker.onScan(emptySet(), 1_205L)
        assertEquals(1, out.size)
        assertEquals(90L, out[0].firstSeenToGoneMs)
        assertTrue(tracker.onScan(emptySet(), 1_300L).isEmpty())
        assertFalse(tracker.hasPending)
    }

    @Test
    fun `verification tracker TTL expiry never leaves pending leak or false dismissal`() {
        val tracker = AttemptVerificationTracker(absentGraceMs = 60L, verifyTtlMs = 2_500L)
        tracker.onAttemptDispatched("stuck", 1_000L)
        assertTrue(tracker.hasPending)

        // Never disappears for 3 seconds -> TTL prunes it cleanly without emitting fake success.
        assertTrue(tracker.onScan(setOf("stuck"), 2_000L).isEmpty())
        assertTrue(tracker.onScan(setOf("stuck"), 3_600L).isEmpty())
        assertFalse("hasPending must clear after TTL to prevent infinite rescan", tracker.hasPending)

        // Static no-op scans after expiry stay empty forever.
        assertTrue(tracker.onScan(emptySet(), 10_000L).isEmpty())
        assertTrue(tracker.onScan(emptySet(), 60_000L).isEmpty())
    }

    @Test
    fun `multiple attempts tracked independently by all visible signatures`() {
        val tracker = AttemptVerificationTracker(absentGraceMs = 60L, verifyTtlMs = 2_500L)
        tracker.onAttemptDispatched("a", 1_000L)
        tracker.onAttemptDispatched("b", 1_000L)

        // 'b' still visible in all matched signatures while 'a' disappears: only 'a' resolves.
        tracker.onScan(setOf("b"), 1_100L)
        val out = tracker.onScan(setOf("b"), 1_200L)
        assertEquals(1, out.size)
        assertEquals("a", out[0].signature)
        assertTrue(tracker.hasPending) // 'b' still pending and visible

        assertTrue(tracker.onScan(emptySet(), 1_300L).isEmpty())
        assertEquals(1, tracker.onScan(emptySet(), 1_400L).size)
        assertFalse(tracker.hasPending)
    }
}
