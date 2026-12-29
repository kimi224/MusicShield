package io.github.kimi224.musicshield.engine

import io.github.kimi224.musicshield.rules.DefaultRules
import io.github.kimi224.musicshield.stats.ActionHistory
import io.github.kimi224.musicshield.testsupport.FakeActionSink
import io.github.kimi224.musicshield.testsupport.FakeClock
import io.github.kimi224.musicshield.testsupport.FakeScheduler
import io.github.kimi224.musicshield.testsupport.FakeWindowSource
import io.github.kimi224.musicshield.testsupport.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class EngineCoordinatorTest {
    private val pkg = DefaultRules.TARGET_MUSIC_PACKAGE
    private lateinit var clock: FakeClock
    private lateinit var scheduler: FakeScheduler
    private lateinit var windowSource: FakeWindowSource
    private lateinit var actionSink: FakeActionSink
    private lateinit var logs: ArrayList<String>
    private lateinit var engine: EngineCoordinator

    @Before
    fun setUp() {
        ActionHistory.clear()
        clock = FakeClock(1_000L)
        scheduler = FakeScheduler(clock)
        windowSource = FakeWindowSource()
        actionSink = FakeActionSink()
        logs = ArrayList()
        engine = EngineCoordinator(
            ownPackage = "io.github.kimi224.musicshield",
            launcherPackages = setOf("com.android.launcher"),
            clock = clock,
            scheduler = scheduler,
            windowSource = windowSource,
            actionSink = actionSink,
            screenSize = { Fixtures.screen },
            logger = { line -> logs.add(line) },
            initialRules = DefaultRules.create(),
        )
    }

    private fun ev(
        kind: EventKind,
        packageName: String? = pkg,
        cls: String? = null,
        windowId: Int = 1,
        viewId: String? = null,
        cx: Int = -1,
        cy: Int = -1,
    ) = engine.onServiceEvent(kind, packageName, cls, windowId, viewId, cx, cy)

    private fun lateCircle(windowId: Int = 1) = Fixtures.window(
        windowId = windowId,
        nodes = listOf(Fixtures.node(
            0, -1, className = "com.byazt.am.TTCountdownViewForCircle", clickable = true,
            left = 48, top = 315, right = 168, bottom = 435,
        )),
    )

    @Test
    fun `late splash button is detected even with no new content event`() {
        ev(EventKind.WINDOW_STATE, cls = "com.allsaints.music.ui.splash.SplashActivity")
        scheduler.advanceBy(1_250L)
        assertTrue(actionSink.calls.isEmpty())
        windowSource.snapshots = listOf(lateCircle())
        actionSink.onCloseEffect = { windowSource.snapshots = emptyList() }
        scheduler.advanceBy(900L)
        assertEquals("splash_circle", actionSink.calls.single().ruleId)
        assertEquals(1, ActionHistory.closedCount)
        assertEquals(0, actionSink.backCount)
    }

    @Test
    fun `splash probes expire and never follow another window`() {
        val cls = "com.allsaints.music.SplashDefaultActivity"
        ev(EventKind.WINDOW_STATE, cls = cls)
        scheduler.advanceBy(3_000L)
        ev(EventKind.WINDOW_STATE, cls = cls)
        scheduler.advanceBy(1_100L)
        windowSource.snapshots = listOf(lateCircle())
        scheduler.advanceBy(5_000L)
        assertTrue(actionSink.calls.isEmpty())
        windowSource.snapshots = emptyList()
        ev(EventKind.WINDOW_STATE, cls = cls, windowId = 2)
        windowSource.snapshots = listOf(lateCircle(3).copy(activityClass = cls))
        scheduler.advanceBy(1_000L)
        assertTrue(actionSink.calls.isEmpty())
    }

    @Test
    fun `splash probes stop on interruption user click leaving or disabling the rule`() {
        val cls = "com.allsaints.music.ui.splash.SplashActivity"
        val cancel = listOf<() -> Unit>(
            { engine.onInterrupt() },
            { ev(EventKind.VIEW_CLICKED, viewId = "com.heytap.music:id/free_vip_layout") },
            { ev(EventKind.WINDOW_STATE, packageName = "com.android.launcher") },
            { engine.updateRules(Fixtures.rules.copy(splash = Fixtures.rules.splash.copy(enabled = false))) },
        )
        for (cancelProbe in cancel) {
            windowSource.snapshots = emptyList()
            ev(EventKind.WINDOW_STATE, cls = cls)
            cancelProbe()
            windowSource.snapshots = listOf(lateCircle())
            scheduler.advanceBy(5_000L)
            assertTrue(actionSink.calls.isEmpty())
        }
    }

    @Test
    fun `promo modal closes immediately and records verified latency`() {
        windowSource.snapshots = listOf(Fixtures.promoModalWindow(windowId = 7))
        actionSink.onCloseEffect = { windowSource.snapshots = emptyList() }

        ev(EventKind.WINDOW_STATE, cls = "androidx.appcompat.app.AlertDialog", windowId = 7)
        assertEquals(1, actionSink.calls.size)

        scheduler.advanceBy(300L)
        assertEquals(1, ActionHistory.closedCount)
        assertTrue(logs.any { it.contains("METRIC verified_close") })
    }

    @Test
    fun `user toggling btnChangeAuto suppresses auto close for configured duration`() {
        ev(EventKind.VIEW_CLICKED, viewId = "com.heytap.music:id/btnChangeAuto")
        windowSource.snapshots = listOf(Fixtures.promoModalWindow(windowId = 8))
        ev(EventKind.WINDOW_STATE, cls = "AlertDialog", windowId = 8)
        assertEquals(0, actionSink.calls.size)

        scheduler.advanceBy(30_200L)
        ev(EventKind.WINDOW_CONTENT, windowId = 8)
        assertTrue(actionSink.calls.isNotEmpty())
    }

    @Test
    fun `user tapping btnShowAd suppresses promo for 8s`() {
        ev(EventKind.VIEW_CLICKED, viewId = "com.heytap.music:id/btnShowAd")
        windowSource.snapshots = listOf(Fixtures.promoModalWindow(windowId = 9))
        ev(EventKind.WINDOW_STATE, cls = "AlertDialog", windowId = 9)
        assertEquals(0, actionSink.calls.size)
    }

    @Test
    fun `self click echo is not treated as user intent`() {
        windowSource.snapshots = listOf(Fixtures.promoModalWindow(windowId = 10))
        ev(EventKind.WINDOW_STATE, cls = "AlertDialog", windowId = 10)
        assertEquals(1, actionSink.calls.size)

        clock.now = 1_020L
        ev(EventKind.VIEW_CLICKED, viewId = "com.heytap.music:id/btnShowAd")

        scheduler.advanceBy(500L)
        assertTrue("self echo must not suppress promo for 8s", actionSink.calls.size >= 2)
    }

    @Test
    fun `lost gesture callback times out and stale callback cannot clear newer gesture`() {
        windowSource.snapshots = listOf(Fixtures.promoModalWindow(
            windowId = 11,
            closeId = "com.heytap.music:id/ivClose",
            closeClickable = false,
        ))
        actionSink.outcome = ActionOutcome.GESTURE_DISPATCHED

        ev(EventKind.WINDOW_STATE, windowId = 11)
        assertEquals(1, actionSink.calls.size)

        scheduler.advanceBy(1_500L)
        assertTrue(actionSink.calls.size >= 2)

        val before = actionSink.calls.size
        actionSink.completeStoredGesture(0, true)
        scheduler.advanceBy(100L)
        assertEquals(before, actionSink.calls.size)
    }

    @Test
    fun `TARGET_CHANGED outcome never emits fake close and stays rate limited`() {
        windowSource.snapshots = listOf(Fixtures.promoModalWindow(windowId = 12))
        actionSink.outcome = ActionOutcome.TARGET_CHANGED

        ev(EventKind.WINDOW_STATE, windowId = 12)
        scheduler.advanceBy(10_000L)

        assertTrue(actionSink.calls.size in 1..6)
        assertEquals(0, ActionHistory.closedCount)
    }

    @Test
    fun `user intent session during active guard window suppresses all auto actions until home`() {
        windowSource.foregroundPkg = pkg
        ev(EventKind.WINDOW_STATE, cls = "com.allsaints.music.MainActivity", windowId = 1) // arms guard 1000..11000

        // Top-right entry click sets reward intent without setting 8s promo suppression.
        clock.now = 1_100L
        ev(EventKind.VIEW_CLICKED, viewId = null, cx = 960, cy = 193)

        clock.now = 1_500L
        windowSource.snapshots = listOf(Fixtures.promoModalWindow(windowId = 98))
        ev(
            EventKind.WINDOW_STATE,
            cls = "com.bytedance.sdk.openadsdk.core.component.reward.activity.TTRewardVideoActivity",
            windowId = 77,
        )
        clock.now = 2_000L
        // Retention Dialog on a non-Reward class inside active guard window must not re-arm guard or close modal.
        ev(EventKind.WINDOW_STATE, cls = "androidx.appcompat.app.AlertDialog", windowId = 98)

        windowSource.foregroundPkg = "com.jingdong.app.mall"
        clock.now = 2_200L
        ev(EventKind.WINDOW_STATE, packageName = "com.jingdong.app.mall", cls = "MainActivity")
        scheduler.advanceBy(500L)

        assertEquals("session must block JumpGuard BACK while guard window is still active", 0, actionSink.backCount)
        assertTrue(actionSink.broughtFront.isEmpty())
        assertEquals("session must suppress promo close too", 0, actionSink.calls.size)

        // Positive control: returning to MainActivity ends session and restores normal handling.
        windowSource.foregroundPkg = pkg
        clock.now = 3_000L
        ev(EventKind.WINDOW_STATE, cls = "com.allsaints.music.MainActivity", windowId = 99)
        windowSource.snapshots = emptyList()
        windowSource.foregroundPkg = "com.heytap.market"
        ev(EventKind.WINDOW_STATE, packageName = "com.heytap.market", cls = "DetailActivity")
        scheduler.advanceBy(200L)
        assertTrue("guard works normally again after session ends on home", actionSink.backCount > 0)
    }

    @Test
    fun `ordinary non-intent click does not latch user reward session`() {
        ev(EventKind.VIEW_CLICKED, viewId = "com.heytap.music:id/play_pause")
        windowSource.snapshots = listOf(Fixtures.window(
            windowId = 78,
            nodes = listOf(Fixtures.node(0, -1), Fixtures.node(
                1,
                0,
                text = "立即前往",
                clickable = true,
                left = 120,
                top = 1300,
                right = 960,
                bottom = 1460,
            )),
            isActive = true,
        ))
        clock.now = 1_200L
        ev(
            EventKind.WINDOW_STATE,
            cls = "com.bytedance.sdk.openadsdk.core.component.reward.activity.TTRewardVideoActivity",
            windowId = 78,
        )

        scheduler.advanceBy(7_000L)
        ev(EventKind.WINDOW_CONTENT, windowId = 78)
        assertTrue(actionSink.backCount > 0)
    }
}
