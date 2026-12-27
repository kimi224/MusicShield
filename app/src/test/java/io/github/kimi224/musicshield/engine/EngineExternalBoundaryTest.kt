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

class EngineExternalBoundaryTest {
    private val pkg = DefaultRules.TARGET_MUSIC_PACKAGE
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

    @Test
    fun `user click inside external app disarms guard until target window returns`() {
        windowSource.foregroundPkg = pkg
        ev(EventKind.WINDOW_STATE, cls = "com.allsaints.music.MainActivity", windowId = 1)
        windowSource.foregroundPkg = "com.jingdong.app.mall"
        ev(EventKind.WINDOW_STATE, packageName = "com.jingdong.app.mall", cls = "DetailActivity")
        ev(EventKind.VIEW_CLICKED, packageName = "com.jingdong.app.mall", viewId = "product_buy_button")
        scheduler.advanceBy(800L)
        assertEquals(0, actionSink.backCount)
        // Further external browsing in another app stays untouched until user returns to target.
        windowSource.foregroundPkg = "com.tencent.mm"
        ev(EventKind.WINDOW_STATE, packageName = "com.tencent.mm", cls = "ChattingUI")
        scheduler.advanceBy(600L)
        assertEquals(0, actionSink.backCount)
        // Positive control: back in target, guard works again.
        windowSource.foregroundPkg = pkg
        ev(EventKind.WINDOW_STATE, cls = "com.allsaints.music.MainActivity", windowId = 2)
        windowSource.foregroundPkg = "com.heytap.market"
        ev(EventKind.WINDOW_STATE, packageName = "com.heytap.market", cls = "DetailActivity")
        scheduler.advanceBy(200L)
        assertTrue(actionSink.backCount > 0)
    }
    @Test
    fun `background target toast window event does not re-arm guard or clear user disarm`() {
        windowSource.foregroundPkg = pkg
        ev(EventKind.WINDOW_STATE, cls = "com.allsaints.music.MainActivity", windowId = 1)
        // User taps a notification in SystemUI -> guard disarmed.
        ev(EventKind.VIEW_CLICKED, packageName = "com.android.systemui", viewId = "notification_row")
        clock.now += 3_000L
        // Music in background emits a Toast window while user is in WeChat.
        windowSource.foregroundPkg = "com.tencent.mm"
        ev(EventKind.WINDOW_STATE, packageName = pkg, cls = "android.widget.Toast", windowId = 55)
        ev(EventKind.WINDOW_STATE, packageName = "com.tencent.mm", cls = "ChattingUI")
        scheduler.advanceBy(800L)
        assertEquals(0, actionSink.backCount)
        assertTrue(actionSink.broughtFront.isEmpty())
    }
    @Test
    fun `payment class keywords protect cashier without matching player`() {
        assertTrue(Fixtures.rules.safety.let { r ->
            io.github.kimi224.musicshield.engine.SafetyFilters.isProtectedClass("com.x.cashier.CashierActivity", r)
        })
        val sf = io.github.kimi224.musicshield.engine.SafetyFilters
        assertTrue(sf.isProtectedClass("com.x.wxapi.WXPayEntryActivity", Fixtures.rules.safety))
        assertFalse(sf.isProtectedClass("com.allsaints.music.ui.player.PlayerActivity", Fixtures.rules.safety))
        windowSource.foregroundPkg = pkg
        ev(EventKind.WINDOW_STATE, cls = "com.allsaints.music.MainActivity", windowId = 1)
        windowSource.foregroundPkg = "com.some.bank"
        ev(EventKind.WINDOW_STATE, packageName = "com.some.bank", cls = "com.some.bank.CashierActivity")
        scheduler.advanceBy(600L)
        assertEquals(0, actionSink.backCount)
    }
}
