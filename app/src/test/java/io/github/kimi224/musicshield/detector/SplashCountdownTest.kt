package io.github.kimi224.musicshield.detector

import io.github.kimi224.musicshield.model.ClickMethod
import io.github.kimi224.musicshield.model.NodeData
import io.github.kimi224.musicshield.model.RuleKind
import io.github.kimi224.musicshield.model.WindowSnapshot
import io.github.kimi224.musicshield.testsupport.Fixtures
import io.github.kimi224.musicshield.testsupport.Fixtures.node
import io.github.kimi224.musicshield.testsupport.Fixtures.window
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SplashCountdownTest {
    private val detector = SplashSkipDetector()
    private val splash = "com.allsaints.music.SplashDefaultActivity"
    // Reno13, music 40.17.7.1. The SDK paints its own circular countdown beside a VIP purchase link.
    private val circle = node(
        0, -1, clickable = true, className = "com.byazt.am.TTCountdownViewForCircle",
        left = 48, top = 315, right = 168, bottom = 435,
    )
    private val vip = node(
        1, -1, "com.heytap.music:id/free_vip_layout", clickable = true,
        left = 228, top = 321, right = 725, bottom = 429,
    )
    private val label = node(
        2, 1, "com.heytap.music:id/vip_no_ad_text", "会员免广告，限时低价",
        left = 264, top = 321, right = 689, bottom = 429,
    )
    private val generic = circle.copy(className = "android.view.View")

    private fun page(vararg nodes: NodeData) = window(nodes = nodes.toList()).copy(activityClass = splash)
    private fun detect(w: WindowSnapshot) = detector.detect(w, Fixtures.rules, Fixtures.screen, 0L, 10_000L)

    @Test
    fun `custom circle without id or skip label is targeted directly and not its neighbor`() {
        val match = checkNotNull(detect(page(circle, vip, label)))
        assertEquals(RuleKind.SPLASH_SKIP, match.kind)
        assertEquals(ClickMethod.ACTION_CLICK, match.preferredMethod)
        assertEquals(0, match.targetNodeIndex)
        assertEquals(0, match.verifyNodeIndex)
        assertEquals(108, match.gestureX)
        assertEquals(375, match.gestureY)
        assertNull(match.targetTextHint)
        assertNotNull(detect(page(circle.copy(text = "5s")).copy(
            activityClass = "com.allsaints.ad.sjy.internal.splash.SplashActivity",
        )))
    }

    @Test
    fun `generic view needs the adjacent music VIP marker and an unambiguous target`() {
        assertNotNull(detect(page(generic, vip, label)))
        assertNotNull(detect(page(generic, label.copy(index = 1, parentIndex = -1))))
        assertNull(detect(page(generic)))
        assertNull(detect(page(generic, vip.copy(viewId = "other:id/free_vip_layout"))))
        assertNull(detect(page(generic, vip.copy(top = 521, bottom = 629))))
        assertNull(detect(page(generic, vip.copy(left = 105))))
        assertNull(detect(page(generic, vip.copy(visible = false))))
        assertNull(detect(page(generic, vip, generic.copy(index = 2))))
        assertNull(detect(page(vip.copy(index = 0), label.copy(index = 1))))
    }

    @Test
    fun `rejects CTA lookalikes noninteractive nodes and geometry outside the captured pattern`() {
        for (bad in listOf(
            circle.copy(clickable = false), circle.copy(enabled = false), circle.copy(visible = false),
            circle.copy(text = "立即下载"), generic.copy(contentDescription = "开通会员"),
            generic.copy(viewId = vip.viewId), generic.copy(className = "android.widget.ImageButton"),
            circle.copy(right = 378), circle.copy(top = 1200, bottom = 1320),
            circle.copy(left = 520, right = 640), circle.copy(left = -20, right = 100),
        )) assertNull(bad.toString(), detect(page(bad, vip, label)))
    }

    @Test
    fun `recheck rejects replaced button moved target and missing or stale VIP anchor`() {
        val match = checkNotNull(detect(page(generic, vip)))
        fun valid(button: NodeData, markers: List<NodeData> = listOf(vip)) =
            SplashCountdown.matchesLive(match, button, markers, Fixtures.screen)

        assertTrue(valid(generic.copy(text = "3")))
        assertFalse(valid(generic.copy(viewId = "com.heytap.music:id/ad")))
        assertFalse(valid(generic.copy(text = "去看看")))
        assertFalse(valid(generic.copy(clickable = false)))
        assertFalse(valid(generic.copy(left = 68, right = 188)))
        assertFalse(valid(circle))
        assertFalse(valid(generic, emptyList()))
        assertFalse(valid(generic, listOf(vip.copy(left = 90))))
        assertFalse(valid(generic, listOf(vip.copy(visible = false))))
        val sdkMatch = checkNotNull(detect(page(circle)))
        assertTrue(SplashCountdown.matchesLive(sdkMatch, circle, emptyList(), Fixtures.screen))
        assertFalse(SplashCountdown.matchesLive(sdkMatch, generic, listOf(vip), Fixtures.screen))
    }

    @Test
    fun `keeps existing text priority and computes the center from fresh bounds`() {
        val skip = node(2, -1, text = "跳过 3", left = 850, top = 220, right = 1000, bottom = 280)
        assertEquals(2, checkNotNull(detect(page(circle, vip, skip))).targetNodeIndex)
        val moved = circle.copy(left = 66, top = 184, right = 172, bottom = 290)
        val result = checkNotNull(detect(page(moved)))
        assertEquals(119, result.gestureX)
        assertEquals(237, result.gestureY)
    }

    @Test
    fun `splash safety rules also apply to textless countdowns`() {
        val ad = page(circle, vip)
        for (cls in listOf(null, "com.allsaints.music.MainActivity", "RewardSplashActivity", "other.SplashActivity")) {
            assertNull(detect(ad.copy(activityClass = cls)))
        }
        assertNull(detect(ad.copy(isActive = false, isFocused = false)))
        assertNull(detect(ad.copy(packageName = "other.app")))
        assertNull(detect(page(circle, vip, label.copy(text = "立即支付"))))
        assertNull(detect(page(circle, vip, label.copy(text = "完成任务后获得奖励"))))
        assertNull(detector.detect(ad, Fixtures.rules, Fixtures.screen, 9_500L, 10_000L))
        val disabled = Fixtures.rules.copy(splash = Fixtures.rules.splash.copy(enabled = false))
        assertNull(detector.detect(ad, disabled, Fixtures.screen, 0L, 10_000L))
    }
}
