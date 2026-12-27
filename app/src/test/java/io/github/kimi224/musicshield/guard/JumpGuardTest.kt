package io.github.kimi224.musicshield.guard

import io.github.kimi224.musicshield.engine.ForegroundWindow
import io.github.kimi224.musicshield.rules.JumpGuardRules
import io.github.kimi224.musicshield.testsupport.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JumpGuardTest {
    private val rules = Fixtures.rules
    private val cfg: JumpGuardRules = rules.jumpGuard
    private val launchers = setOf("com.android.launcher", "com.coloros.launcher")
    private val jd = "com.jingdong.app.mall"

    private fun newGuard() = JumpGuard("io.github.kimi224.musicshield", launchers)
    private fun fg(pkg: String, cls: String? = null) = ForegroundWindow(pkg, cls)

    private fun verifyOn(g: JumpGuard, pkg: String, incId: Long, now: Long, cls: String? = null) =
        g.onVerifyTick(rules, fg(pkg, cls), incId, now)

    private fun startVerify(
        g: JumpGuard, pkg: String, now: Long, cls: String = "Main",
    ): JumpGuard.Decision.VerifyExternal {
        val d = g.onExternalWindowEvent(rules, pkg, cls, now)
        return d as JumpGuard.Decision.VerifyExternal
    }

    @Test
    fun `external event alone never rescues and single incident emits one BACK`() {
        val g = newGuard()
        g.onTargetWindow(cfg, 1_000L)
        val v = startVerify(g, jd, 1_100L, "MainFrameActivity")

        assertEquals(JumpGuard.Decision.PressBack(v.incidentId), verifyOn(g, jd, v.incidentId, 1_200L))
        assertEquals(JumpGuard.Decision.None, verifyOn(g, jd, v.incidentId, 1_220L))
        assertEquals(JumpGuard.Decision.None, g.onExternalWindowEvent(rules, jd, "OtherPage", 1_250L))
        assertEquals(JumpGuard.Decision.BringTargetFront, g.onPostBackTick(rules, fg(jd), v.incidentId, 1_580L))
        assertEquals(JumpGuard.Decision.None, g.onPostBackTick(rules, fg(jd), v.incidentId, 2_000L))
    }

    @Test
    fun `permission install phone and alarm windows never trigger BACK`() {
        val g = newGuard()
        g.onTargetWindow(cfg, 1_000L)

        assertEquals(
            JumpGuard.Decision.None,
            g.onExternalWindowEvent(rules, "com.android.permissioncontroller", "Grant", 1_100L),
        )
        assertEquals(
            JumpGuard.Decision.None,
            g.onExternalWindowEvent(rules, "com.android.incallui", "InCallActivity", 1_200L),
        )
        assertEquals(
            JumpGuard.Decision.None,
            g.onExternalWindowEvent(rules, "com.android.server.telecom", "Call", 1_250L),
        )
        assertEquals(
            JumpGuard.Decision.None,
            g.onExternalWindowEvent(rules, "com.coloros.alarmclock", "AlarmAlert", 1_300L),
        )

        val v = startVerify(g, "com.some.vendorui", 1_350L, "Activity")
        val incall = fg("com.android.incallui", "com.android.incallui.InCallActivity")
        assertEquals(JumpGuard.Decision.None, g.onVerifyTick(rules, incall, v.incidentId, 1_440L))
    }

    @Test
    fun `launch and post-close deadlines do not stretch each other`() {
        val g = newGuard()
        g.onTargetWindow(cfg, 1_000L) // launch expires at 11_000
        g.onAdCloseAttempt(cfg, 10_000L) // close expires at 16_000 (6s), not 20_000

        val v = startVerify(g, jd, 12_000L)
        assertTrue(verifyOn(g, jd, v.incidentId, 12_100L) is JumpGuard.Decision.PressBack)
        assertEquals(JumpGuard.Decision.BringTargetFront, g.onPostBackTick(rules, fg(jd), v.incidentId, 12_480L))
        assertEquals(JumpGuard.Decision.None, g.onExternalWindowEvent(rules, jd, "Main", 16_500L))
    }

    @Test
    fun `transient launcher candidate reset by target window but sustained desktop disarms`() {
        val g = newGuard()
        g.onTargetWindow(cfg, 1_000L)
        val v = startVerify(g, "com.android.launcher", 1_050L, "Launcher")
        val chk = verifyOn(g, "com.android.launcher", v.incidentId, 1_140L) as JumpGuard.Decision.CheckLauncherAgain

        g.onTargetWindow(cfg, 1_200L)
        assertEquals(JumpGuard.Decision.None, g.onLauncherCheck(rules, fg("com.android.launcher"), chk.token, 1_900L))

        val g2 = newGuard()
        g2.onTargetWindow(cfg, 2_000L)
        val v2 = startVerify(g2, "com.android.launcher", 2_050L, "Launcher")
        val c2 = verifyOn(g2, "com.android.launcher", v2.incidentId, 2_140L) as JumpGuard.Decision.CheckLauncherAgain
        assertEquals(JumpGuard.Decision.Disarm, g2.onLauncherCheck(rules, fg("com.android.launcher"), c2.token, 2_900L))
        assertEquals(JumpGuard.Decision.None, g2.onExternalWindowEvent(rules, "com.tencent.mm", "Main", 3_000L))
    }

    @Test
    fun `user navigation outside cancels in-flight incident until next target window`() {
        val g = newGuard()
        g.onTargetWindow(cfg, 1_000L)
        val v = startVerify(g, jd, 1_050L)
        assertTrue(verifyOn(g, jd, v.incidentId, 1_100L) is JumpGuard.Decision.PressBack)

        g.onUserNavigatedOutside()
        assertEquals(JumpGuard.Decision.None, g.onPostBackTick(rules, fg(jd), v.incidentId, 1_500L))
        assertEquals(JumpGuard.Decision.None, g.onExternalWindowEvent(rules, "com.tencent.mm", "Main", 1_600L))

        g.onTargetWindow(cfg, 2_000L)
        assertTrue(g.onExternalWindowEvent(rules, jd, "Main", 2_100L) is JumpGuard.Decision.VerifyExternal)
    }

    @Test
    fun `user click grace and ad close attempt window work as documented`() {
        val g = newGuard()
        g.onTargetWindow(cfg, 1_000L)
        g.onUserClickInTarget(cfg, 1_500L)

        val v = startVerify(g, "com.tencent.mm", 1_600L, "ShareActivity")
        assertEquals(JumpGuard.Decision.None, verifyOn(g, "com.tencent.mm", v.incidentId, 1_690L))

        g.onAdCloseAttempt(cfg, 2_000L)
        val v2 = startVerify(g, "com.heytap.market", 2_100L, "DetailActivity")
        assertTrue(verifyOn(g, "com.heytap.market", v2.incidentId, 2_190L) is JumpGuard.Decision.PressBack)
    }

    @Test
    fun `rescue session cap disarms cleanly and reset clears all state`() {
        val g = newGuard()
        g.onTargetWindow(cfg, 1_000L)
        repeat(cfg.maxRescuesPerSession) { i ->
            val base = 2_000L + i * 2_000L
            val v = startVerify(g, jd, base)
            assertTrue(verifyOn(g, jd, v.incidentId, base + 100) is JumpGuard.Decision.PressBack)
            assertEquals(JumpGuard.Decision.BringTargetFront, g.onPostBackTick(rules, fg(jd), v.incidentId, base + 400))
        }
        assertEquals(JumpGuard.Decision.Disarm, g.onExternalWindowEvent(rules, jd, "Main", 9_000L))

        g.reset()
        assertEquals(JumpGuard.Decision.None, g.onExternalWindowEvent(rules, jd, "Main", 9_100L))
    }
}
