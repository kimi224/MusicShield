package io.github.kimi224.musicshield.engine
import io.github.kimi224.musicshield.rules.DefaultRules
import io.github.kimi224.musicshield.stats.ActionHistory
import io.github.kimi224.musicshield.testsupport.FakeActionSink
import io.github.kimi224.musicshield.testsupport.FakeClock
import io.github.kimi224.musicshield.testsupport.FakeScheduler
import io.github.kimi224.musicshield.testsupport.FakeWindowSource
import io.github.kimi224.musicshield.testsupport.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
class EngineSafetyRegressionTest {
    private val pkg = DefaultRules.TARGET_MUSIC_PACKAGE
    private val rewardCls = "com.bytedance.sdk.openadsdk.core.component.reward.activity.TTRewardVideoActivity"
    private lateinit var clock: FakeClock
    private lateinit var scheduler: FakeScheduler
    private lateinit var windowSource: FakeWindowSource
    private lateinit var actionSink: FakeActionSink
    private lateinit var engine: EngineCoordinator
    @Before
    fun setUp() {
        ActionHistory.clear()
        clock = FakeClock(1_000L)
        scheduler = FakeScheduler(clock)
        windowSource = FakeWindowSource()
        actionSink = FakeActionSink()
        engine = EngineCoordinator(
            ownPackage = "io.github.kimi224.musicshield",
            launcherPackages = setOf("com.android.launcher"),
            clock = clock,
            scheduler = scheduler,
            windowSource = windowSource,
            actionSink = actionSink,
            screenSize = { Fixtures.screen },
            logger = { },
            initialRules = DefaultRules.create(),
        )
    }
    private fun ev(
        kind: EventKind,
        packageName: String? = pkg,
        cls: String? = null,
        windowId: Int = 1,
        viewId: String? = null,
    ) = engine.onServiceEvent(kind, packageName, cls, windowId, viewId, -1, -1)
    private fun rewardWindow(id: Int) = Fixtures.window(
        windowId = id,
        nodes = listOf(
            Fixtures.node(0, -1),
            Fixtures.node(1, 0, text = "立即前往", clickable = true, left = 120, top = 1300, right = 960, bottom = 1460),
        ),
        isActive = true,
    )
    @Test
    fun `onInterrupt cancels pending rescans and blocks actions until target window state`() {
        windowSource.snapshots = listOf(Fixtures.promoModalWindow(windowId = 31))
        ev(EventKind.WINDOW_STATE, windowId = 31)
        assertEquals(1, actionSink.calls.size)
        clock.now = 1_050L
        engine.onInterrupt()
        scheduler.advanceBy(1_000L)
        assertEquals(1, actionSink.calls.size)
        ev(EventKind.WINDOW_CONTENT, windowId = 31)
        assertEquals(1, actionSink.calls.size)
        ev(EventKind.WINDOW_STATE, cls = "AlertDialog", windowId = 31)
        assertTrue(actionSink.calls.size >= 2)
    }
    @Test
    fun `reward watch window anchored to first seen despite continuous content ticks`() {
        windowSource.snapshots = listOf(rewardWindow(55))
        ev(EventKind.WINDOW_STATE, cls = rewardCls, windowId = 55)
        repeat(26) {
            scheduler.advanceBy(1_000L)
            ev(EventKind.WINDOW_CONTENT, windowId = 55)
        }
        val backsAt26s = actionSink.backCount
        assertTrue("safety net acted initially with bounded pacing", backsAt26s in 1..4)
        repeat(4) {
            scheduler.advanceBy(1_000L)
            ev(EventKind.WINDOW_CONTENT, windowId = 55)
        }
        assertEquals("watch window must expire at 25s regardless of content ticks", backsAt26s, actionSink.backCount)
    }
    @Test
    fun `custom Dialog does not reset reward watch anchor`() {
        windowSource.snapshots = listOf(rewardWindow(57))
        ev(EventKind.WINDOW_STATE, cls = rewardCls, windowId = 57) // anchor at t=1000
        clock.now = 10_000L
        ev(EventKind.WINDOW_STATE, cls = "com.coui.appcompat.dialog.COUICustomDialog", windowId = 90)
        clock.now = 11_000L
        ev(EventKind.WINDOW_STATE, cls = rewardCls, windowId = 57)
        // Advance to t=27s: if custom Dialog had reset anchor, watch would run until t=36s instead of 26s.
        while (clock.now < 26_000L) {
            scheduler.advanceBy(1_000L)
            ev(EventKind.WINDOW_CONTENT, windowId = 57)
        }
        val backsAt26s = actionSink.backCount
        assertTrue("must have acted during watch window (non-vacuous test)", backsAt26s in 1..4)
        repeat(4) {
            scheduler.advanceBy(1_000L)
            ev(EventKind.WINDOW_CONTENT, windowId = 57)
        }
        assertEquals(backsAt26s, actionSink.backCount)
    }
    @Test
    fun `user reward session survives Dialog landing until home then clears`() {
        ev(EventKind.VIEW_CLICKED, viewId = "com.heytap.music:id/btnShowAd")
        windowSource.snapshots = listOf(rewardWindow(56))
        clock.now = 1_200L
        ev(EventKind.WINDOW_STATE, cls = rewardCls, windowId = 56)
        clock.now = 2_000L
        ev(EventKind.WINDOW_STATE, cls = "androidx.appcompat.app.AlertDialog", windowId = 98)
        clock.now = 3_000L
        ev(EventKind.WINDOW_STATE, cls = "com.heytap.music.ad.LandingWebActivity", windowId = 99)
        scheduler.advanceBy(12_000L)
        clock.now = 15_000L
        ev(EventKind.WINDOW_STATE, cls = rewardCls, windowId = 56)
        assertEquals(0, actionSink.backCount)
        assertTrue(actionSink.calls.isEmpty())
        // Now explicitly verify *MainActivity ends the session.
        windowSource.snapshots = listOf(rewardWindow(56))
        clock.now = 16_000L
        ev(EventKind.WINDOW_STATE, cls = "com.allsaints.music.MainActivity", windowId = 100)
        clock.now = 16_500L
        windowSource.snapshots = listOf(rewardWindow(101))
        ev(EventKind.WINDOW_STATE, cls = rewardCls, windowId = 101)
        assertTrue(
            "after MainActivity session must be cleared so non-intent reward exit works",
            actionSink.backCount > 0,
        )
    }
    @Test
    fun `per window Activity class cache not clobbered by Dialog and protects Settings`() {
        windowSource.snapshots = listOf(Fixtures.promoModalWindow(windowId = 1))
        ev(EventKind.WINDOW_STATE, cls = "com.heytap.music.ui.settings.SettingsActivity", windowId = 1)
        assertEquals(0, actionSink.calls.size)
        ev(EventKind.WINDOW_STATE, cls = "androidx.appcompat.app.AlertDialog", windowId = 2)
        scheduler.advanceBy(600L)
        assertEquals(0, actionSink.calls.size)
    }
    @Test
    fun `only attempted window credited when other matched windows remain visible`() {
        val w1 = Fixtures.promoModalWindow(windowId = 21)
        val w2 = Fixtures.promoModalWindow(windowId = 22)
        windowSource.snapshots = listOf(w1, w2)
        var firstCall = true
        actionSink.onCloseEffect = {
            if (firstCall) {
                firstCall = false
                windowSource.snapshots = listOf(w2)
                actionSink.outcome = ActionOutcome.TARGET_CHANGED
            }
        }
        ev(EventKind.WINDOW_STATE, windowId = 21)
        scheduler.advanceBy(400L)
        assertEquals(1, ActionHistory.closedCount)
    }
    @Test
    fun `incoming call never BACKed and SystemUI click disarms guard for user navigation`() {
        windowSource.foregroundPkg = pkg
        ev(EventKind.WINDOW_STATE, cls = "com.allsaints.music.MainActivity", windowId = 1)
        windowSource.foregroundPkg = "com.android.incallui"
        ev(EventKind.WINDOW_STATE, packageName = "com.android.incallui", cls = "com.android.incallui.InCallActivity")
        scheduler.advanceBy(600L)
        assertEquals(0, actionSink.backCount)
        // Re-arm via target window, start verify on external app, then user clicks notification in SystemUI.
        windowSource.foregroundPkg = pkg
        ev(EventKind.WINDOW_STATE, cls = "com.allsaints.music.MainActivity", windowId = 2)
        windowSource.foregroundPkg = "com.jingdong.app.mall"
        ev(EventKind.WINDOW_STATE, packageName = "com.jingdong.app.mall", cls = "MainFrameActivity")
        clock.now += 20L
        ev(EventKind.VIEW_CLICKED, packageName = "com.android.systemui", viewId = "notification_row")
        scheduler.advanceBy(1_000L)
        assertEquals(0, actionSink.backCount)
        assertTrue(actionSink.broughtFront.isEmpty())
    }
    @Test
    fun `permission external window never BACKed and disabling target resets guard`() {
        windowSource.foregroundPkg = pkg
        ev(EventKind.WINDOW_STATE, cls = "com.allsaints.music.MainActivity", windowId = 1)
        windowSource.foregroundPkg = "com.android.permissioncontroller"
        ev(EventKind.WINDOW_STATE, packageName = "com.android.permissioncontroller", cls = "GrantPermissionsActivity")
        scheduler.advanceBy(800L)
        assertEquals(0, actionSink.backCount)
        engine.updateRules(DefaultRules.create(enabledPackages = emptySet()))
        windowSource.foregroundPkg = "com.jingdong.app.mall"
        ev(EventKind.WINDOW_STATE, packageName = "com.jingdong.app.mall", cls = "MainFrameActivity")
        scheduler.advanceBy(800L)
        assertEquals(0, actionSink.backCount)
    }
    @Test
    fun `guard double timers never double BACK and failed pull back reported honestly`() {
        windowSource.foregroundPkg = pkg
        ev(EventKind.WINDOW_STATE, cls = "com.allsaints.music.MainActivity", windowId = 1)
        actionSink.bringFrontResult = false
        windowSource.foregroundPkg = "com.jingdong.app.mall"
        ev(EventKind.WINDOW_STATE, packageName = "com.jingdong.app.mall", cls = "DetailActivity")
        scheduler.advanceBy(120L)
        assertEquals(1, actionSink.backCount)
        scheduler.advanceBy(250L)
        assertEquals(1, actionSink.backCount)
        scheduler.advanceBy(250L)
        assertEquals(1, actionSink.broughtFront.size)
        val history = ActionHistory.snapshot()
        assertTrue(history.any { it.detail == "拉回目标应用未成功" })
        assertFalse(history.any { it.detail == "已拉回目标应用" })
    }
}
