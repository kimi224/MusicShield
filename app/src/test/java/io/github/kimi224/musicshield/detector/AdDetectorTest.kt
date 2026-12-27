package io.github.kimi224.musicshield.detector
import io.github.kimi224.musicshield.model.ClickMethod
import io.github.kimi224.musicshield.model.RuleKind
import io.github.kimi224.musicshield.model.WindowSnapshot
import io.github.kimi224.musicshield.testsupport.Fixtures
import io.github.kimi224.musicshield.testsupport.Fixtures.node
import io.github.kimi224.musicshield.testsupport.Fixtures.promoModalWindow
import io.github.kimi224.musicshield.testsupport.Fixtures.window
import io.github.kimi224.musicshield.testsupport.ModalVariantFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
class AdDetectorTest {
    private val detector = AdDetector()
    private fun allMatches(window: WindowSnapshot, session: Boolean = false) = detector.detectAll(
        windows = listOf(window),
        rules = Fixtures.rules,
        screen = Fixtures.screen,
        nowMs = 10_000L,
        rewardWindowFirstSeenMs = 0L,
        lastUserInteractionMs = 0L,
        promoSuppressUntilMs = 0L,
        rewardUserInitiatedSession = session,
    )
    private fun detect(window: WindowSnapshot) = detector.bestOf(allMatches(window))
    @Test
    fun `all four real layout variants match their specific close ids`() {
        assertEquals(4, ModalVariantFixtures.LAYOUT_FILES.size)
        val expectedCloseIds = mapOf(
            "dialog_free_listen_expiry_reminder.xml" to "com.heytap.music:id/close",
            "free_listening_recommend_dialog.xml" to "com.heytap.music:id/close",
            "free_vip_guide_dialog.xml" to "com.heytap.music:id/ivClose",
            "free_vip_notice_dialog.xml" to "com.heytap.music:id/ivCloseCongratulation",
        )
        for ((layout, closeId) in expectedCloseIds) {
            val m = checkNotNull(detect(ModalVariantFixtures.byLayoutName(layout)))
            assertEquals("layout $layout", RuleKind.PROMO_MODAL, m.kind)
            assertEquals("layout $layout must not fall through to btnCancel/btnShowAd", closeId, m.targetViewId)
        }
    }
    @Test
    fun `invisible anchor is not accepted but visible text anchor fallback works`() {
        val w = ModalVariantFixtures.expiryReminder()
        val hiddenStrong = w.copy(
            nodes = w.nodes.map { if (it.shortViewId() == "btnChangeAuto") it.copy(visible = false) else it },
        )
        assertEquals("com.heytap.music:id/close", checkNotNull(detect(hiddenStrong)).targetViewId)
        val allHidden = w.copy(nodes = w.nodes.map { it.copy(visible = false, clickable = false) })
        assertNull(detect(allHidden))
    }
    @Test
    fun `close outside modal envelope is rejected while on-screen anchor remains valid`() {
        val base = promoModalWindow()
        assertNotNull("control fixture must match before moving close", detect(base))
        // Keep card and anchor exactly in place; move ONLY close icon above modal envelope (y center = 60).
        val farClose = base.copy(
            nodes = base.nodes.map { if (it.shortViewId() == "close") it.copy(top = 20, bottom = 100) else it },
        )
        assertNull(detect(farClose))
    }
    @Test
    fun `plain id close without promo anchor is never clicked`() {
        val plain = window(
            nodes = listOf(
                node(0, -1),
                node(
                    1,
                    0,
                    viewId = "com.heytap.music:id/close",
                    clickable = true,
                    left = 900,
                    top = 500,
                    right = 1032,
                    bottom = 632,
                ),
            ),
        )
        assertNull(detect(plain))
    }
    @Test
    fun `huge clickable ad container is never climbed and gesture uses candidate center`() {
        val huge = window(
            nodes = listOf(
                node(0, -1, clickable = true, left = 0, top = 0, right = 1080, bottom = 2373),
                node(1, 0, viewId = "com.heytap.music:id/bg", left = 72, top = 300, right = 1008, bottom = 2160),
                node(2, 1, text = "关闭自动倒计时", left = 378, top = 2000, right = 702, bottom = 2080),
                node(
                    3,
                    1,
                    viewId = "com.heytap.music:id/close",
                    clickable = false,
                    left = 920,
                    top = 400,
                    right = 980,
                    bottom = 460,
                ),
            ),
        )
        val m = checkNotNull(detect(huge))
        assertEquals(ClickMethod.GESTURE_CENTER, m.preferredMethod)
        assertEquals(m.targetNodeIndex, m.verifyNodeIndex)
        assertTrue(m.gestureX in 920..980 && m.gestureY in 400..460)
    }
    @Test
    fun `narrow clickable wrapper is ACTION_CLICK target but candidate child is verified`() {
        // Splash skip text with viewId=null inside an id-less clickable LinearLayout wrapper.
        val splash = window(
            nodes = listOf(
                node(0, -1, left = 0, top = 0, right = 1080, bottom = 2373),
                node(
                    1,
                    0,
                    clickable = true,
                    left = 40,
                    top = 190,
                    right = 210,
                    bottom = 270,
                    className = "android.widget.LinearLayout",
                ),
                node(
                    2,
                    1,
                    text = "跳过",
                    clickable = false,
                    left = 50,
                    top = 200,
                    right = 170,
                    bottom = 260,
                    className = "android.widget.TextView",
                ),
            ),
        ).copy(activityClass = "com.allsaints.music.ui.splash.SplashActivity")
        val m = checkNotNull(
            SplashSkipDetector().detect(splash, Fixtures.rules, Fixtures.screen, lastUserClickMs = 0L, nowMs = 10_000L),
        )
        assertEquals(ClickMethod.ACTION_CLICK, m.preferredMethod)
        assertEquals(1, m.targetNodeIndex) // ACTION_CLICK on wrapper
        assertEquals(2, m.verifyNodeIndex) // live identity verified on child TextView
        assertEquals(null, m.targetViewId)
        assertEquals("跳过", m.targetTextHint)
        assertEquals(50, m.left)
        assertEquals(110, m.gestureX)
        assertEquals(230, m.gestureY)
        // Promo equivalent: wrapper without viewId still verifies candidate close viewId.
        val promo = window(
            nodes = listOf(
                node(0, -1, left = 0, top = 0, right = 1080, bottom = 2373),
                node(1, 0, viewId = "com.heytap.music:id/bg", left = 72, top = 800, right = 1008, bottom = 2160),
                node(
                    2,
                    1,
                    viewId = "com.heytap.music:id/btnChangeAuto",
                    left = 378,
                    top = 2040,
                    right = 702,
                    bottom = 2110,
                ),
                node(3, 1, clickable = true, left = 890, top = 1310, right = 1042, bottom = 1470),
                node(
                    4,
                    3,
                    viewId = "com.heytap.music:id/close",
                    clickable = false,
                    left = 900,
                    top = 1326,
                    right = 1032,
                    bottom = 1458,
                ),
            ),
        )
        val pm = checkNotNull(PromoModalDetector().detect(promo, Fixtures.rules, Fixtures.screen))
        assertEquals(3, pm.targetNodeIndex)
        assertEquals(4, pm.verifyNodeIndex)
        assertEquals("com.heytap.music:id/close", pm.targetViewId)
    }
    @Test
    fun `user initiated reward session suppresses promo splash and reward matches`() {
        assertEquals(0, allMatches(promoModalWindow(), session = true).size)
    }
    @Test
    fun `payment permission keywords and non-active windows are never matched`() {
        val pay = promoModalWindow().let { w ->
            w.copy(nodes = w.nodes + node(4, 0, text = "确认支付", left = 100, top = 100, right = 300, bottom = 150))
        }
        assertNull(detect(pay))
        assertNull(detect(promoModalWindow().copy(activityClass = "com.android.settings.SettingsActivity")))
        assertNull(detect(promoModalWindow().copy(isActive = false, isFocused = false)))
    }

    @Test
    fun `ibClose works with anchor inside screen bounds`() {
        val inside = window(
            nodes = listOf(
                node(0, -1, left = 0, top = 0, right = 1080, bottom = 2373),
                node(1, 0, viewId = "com.heytap.music:id/bg", left = 72, top = 800, right = 1008, bottom = 2180),
                node(
                    2,
                    0,
                    viewId = "com.heytap.music:id/btnChangeAuto",
                    left = 400,
                    top = 2100,
                    right = 680,
                    bottom = 2160,
                ),
                node(
                    3,
                    0,
                    viewId = "com.heytap.music:id/ibClose",
                    clickable = true,
                    left = 1008,
                    top = 839,
                    right = 1080,
                    bottom = 911,
                ),
            ),
        )
        assertNotNull(detect(inside))
        val outside = inside.copy(nodes = inside.nodes.map { if (it.index == 3) it.copy(
            left = 1200,
            right = 1280,
        ) else it })
        assertNull(detect(outside))
    }
}
