package io.github.kimi224.musicshield.detector

import io.github.kimi224.musicshield.engine.SafetyFilters
import io.github.kimi224.musicshield.model.RuleKind
import io.github.kimi224.musicshield.testsupport.Fixtures
import io.github.kimi224.musicshield.testsupport.Fixtures.node
import io.github.kimi224.musicshield.testsupport.Fixtures.window
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SplashAndRewardDetectorTest {
    private val splash = SplashSkipDetector()
    private val reward = RewardExitDetector()
    private val splashClass = "com.allsaints.music.ui.splash.SplashActivity"

    @Test
    fun `skip text matcher accepts patterns and rejects CTA traps`() {
        assertTrue(SafetyFilters.isSkipText("跳过"))
        assertTrue(SafetyFilters.isSkipText("跳过广告"))
        assertTrue(SafetyFilters.isSkipText("跳过 3"))
        assertTrue(SafetyFilters.isSkipText("跳过5s"))
        assertTrue(SafetyFilters.isSkipText("3s跳过"))
        assertFalse(SafetyFilters.isSkipText("立即跳过会员优惠"))
        assertFalse(SafetyFilters.isSkipText(null))
        assertFalse(SafetyFilters.isSkipText(""))
    }

    @Test
    fun `splash skip adapts to shifted Y and ignores adjacent decoys`() {
        for (top in listOf(200, 360)) {
            val w = window(
                nodes = listOf(
                    node(0, -1, left = 0, top = 0, right = 1080, bottom = 2373),
                    node(
                        1,
                        0,
                        text = "会员免广告，限时低价",
                        clickable = true,
                        left = 190,
                        top = top,
                        right = 560,
                        bottom = top + 60,
                    ),
                    node(2, 0, text = "跳过", clickable = false, left = 50, top = top, right = 170, bottom = top + 60),
                ),
            ).copy(activityClass = splashClass)
            val m = checkNotNull(splash.detect(
                w,
                Fixtures.rules,
                Fixtures.screen,
                lastUserClickMs = 0L,
                nowMs = 10_000L,
            ))
            assertEquals(RuleKind.SPLASH_SKIP, m.kind)
            assertTrue(m.gestureX in 50..170 && m.gestureY in top..(top + 60))
            assertEquals("跳过", m.targetTextHint)
        }
    }

    @Test
    fun `onboarding skip without ad context is never clicked`() {
        val guide = window(
            nodes = listOf(node(0, -1, text = "跳过", clickable = true, left = 50, top = 200, right = 170, bottom = 260)),
        ).copy(activityClass = "com.allsaints.music.MainActivity")
        assertNull(splash.detect(guide, Fixtures.rules, Fixtures.screen, 0L, 10_000L))

        val centerSkip = window(nodes = listOf(node(
            0,
            -1,
            text = "跳过",
            left = 480,
            top = 1100,
            right = 600,
            bottom = 1170,
        )))
            .copy(activityClass = splashClass)
        assertNull(splash.detect(centerSkip, Fixtures.rules, Fixtures.screen, 0L, 10_000L))

        val rewardTask = window(
            nodes = listOf(
                node(0, -1),
                node(1, 0, text = "完成任务后获得奖励", left = 40, top = 174, right = 440, bottom = 225),
                node(2, 0, text = "跳过", left = 50, top = 174, right = 149, bottom = 225),
            ),
        ).copy(activityClass = splashClass)
        assertNull(splash.detect(rewardTask, Fixtures.rules, Fixtures.screen, 0L, 10_000L))
    }

    @Test
    fun `user click grace suppresses splash briefly`() {
        val w = window(nodes = listOf(node(
            0,
            -1,
            text = "跳过",
            clickable = true,
            left = 50,
            top = 200,
            right = 170,
            bottom = 260,
        )))
            .copy(activityClass = splashClass)
        assertNull(splash.detect(w, Fixtures.rules, Fixtures.screen, lastUserClickMs = 9_500L, nowMs = 10_000L))
        assertNotNull(splash.detect(w, Fixtures.rules, Fixtures.screen, lastUserClickMs = 8_000L, nowMs = 10_000L))
    }

    @Test
    fun `reward exit only for active reward activity without user session or recent click`() {
        val rewardWin = window(
            nodes = listOf(
                node(0, -1),
                node(1, 0, text = "立即前往", clickable = true, left = 123, top = 1374, right = 957, bottom = 1533),
            ),
            isActive = true,
        ).copy(activityClass = "com.bytedance.sdk.openadsdk.core.component.reward.activity.TTRewardVideoActivity")

        val autoHit = checkNotNull(
            reward.detect(
                rewardWin,
                Fixtures.rules,
                Fixtures.screen,
                10_000L,
                8_000L,
                0L,
                userInitiatedSession = false,
            ),
        )
        assertEquals(RuleKind.REWARD_EXIT, autoHit.kind)
        assertFalse(
            "never target CTA",
            autoHit.preferredMethod == io.github.kimi224.musicshield.model.ClickMethod.ACTION_CLICK,
        )

        assertNull(reward.detect(rewardWin, Fixtures.rules, Fixtures.screen, 10_000L, 8_000L, 9_500L, false))
        assertNull(reward.detect(rewardWin, Fixtures.rules, Fixtures.screen, 60_000L, 8_000L, 0L, false))
        assertNull(reward.detect(
            rewardWin,
            Fixtures.rules,
            Fixtures.screen,
            10_000L,
            8_000L,
            0L,
            userInitiatedSession = true,
        ))

        val mainPage = rewardWin.copy(activityClass = "com.allsaints.music.MainActivity")
        assertNull(reward.detect(mainPage, Fixtures.rules, Fixtures.screen, 10_000L, 8_000L, 0L, false))
    }

    @Test
    fun `splash skip never touches reward-flow activities`() {
        val rewardBridge = window(
            nodes = listOf(node(0, -1, text = "跳过", clickable = true, left = 50, top = 200, right = 170, bottom = 260)),
        ).copy(activityClass = "com.allsaints.ad.sjy.internal.reward.SRewardLoadingActivity")
        assertNull(splash.detect(rewardBridge, Fixtures.rules, Fixtures.screen, 2_000L, 12_000L))
    }

    @Test
    fun `matchesLiveNodeIdentity enforces viewId and text hints`() {
        assertTrue(SafetyFilters.matchesLiveNodeIdentity("a:id/close", null, null, "a:id/close", null))
        assertFalse(SafetyFilters.matchesLiveNodeIdentity("a:id/other", null, null, "a:id/close", null))
        assertTrue(SafetyFilters.matchesLiveNodeIdentity(null, "跳过 3", null, null, "跳过"))
        assertFalse(SafetyFilters.matchesLiveNodeIdentity(null, "立即前往", null, null, "跳过"))
        assertFalse(SafetyFilters.matchesLiveNodeIdentity(null, null, null, null, null))
    }
}
