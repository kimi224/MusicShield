package io.github.kimi224.musicshield.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UiModelTest {
    @Test
    fun serviceLevelMatchesExistingThreeStates() {
        assertEquals(ServiceLevel.CONNECTED, UiStatusModel.level(true, true))
        assertEquals(ServiceLevel.PENDING, UiStatusModel.level(true, false))
        assertEquals(ServiceLevel.OFF, UiStatusModel.level(false, false))
        assertEquals(ServiceLevel.OFF, UiStatusModel.level(false, true))
    }

    @Test
    fun alertBadgeReflectsServiceConnectionOnly() {
        assertFalse(UiStatusModel.showAlertBadge(ServiceLevel.CONNECTED))
        assertTrue(UiStatusModel.showAlertBadge(ServiceLevel.PENDING))
        assertTrue(UiStatusModel.showAlertBadge(ServiceLevel.OFF))
    }

    @Test
    fun ledToneDistinguishesIntentionalMuteFromFault() {
        assertEquals(LedTone.OK, UiStatusModel.ledTone(ServiceLevel.CONNECTED, true))
        assertEquals(LedTone.WARN, UiStatusModel.ledTone(ServiceLevel.PENDING, true))
        assertEquals(LedTone.WARN, UiStatusModel.ledTone(ServiceLevel.OFF, true))
        assertEquals(LedTone.MUTED, UiStatusModel.ledTone(ServiceLevel.CONNECTED, false))
        assertEquals(LedTone.MUTED, UiStatusModel.ledTone(ServiceLevel.OFF, false))
    }

    @Test
    fun verifiedDismissFormatsCompactMsAndMarksVerified() {
        val row = HistoryFormatter.toRow("23:04:12", "开屏跳过", "已关闭，出现至消失 73ms")
        assertTrue(row.verified)
        assertEquals("73ms", row.value)
        assertEquals("23:04:12 · 开屏跳过\n已关闭，出现至消失 73ms", row.accessibilityText)
    }

    @Test
    fun jumpGuardBackDoesNotMasqueradeAsVerifiedClose() {
        val row = HistoryFormatter.toRow("23:04:20", "防跳转拦截", "检测到误触外跳，已执行返回")
        assertFalse(row.verified)
        assertEquals("BACK", row.value)
        assertTrue(row.accessibilityText.endsWith("检测到误触外跳，已执行返回"))
    }

    @Test
    fun failedBackAndOtherActionsKeepShortHonestLabels() {
        assertEquals("未生效", HistoryFormatter.toRow("t", "防跳转拦截", "返回指令未生效").value)
        assertEquals("未生效", HistoryFormatter.toRow("t", "意外激励页", "尝试退出意外激励页 (BACK=false)").value)
        assertEquals("手势", HistoryFormatter.toRow("t", "开屏跳过", "已注入手势点击").value)
        assertEquals("abcdef", HistoryFormatter.toRow("t", "x", "abcdefg").value)
        assertEquals("短文案", HistoryFormatter.toRow("t", "x", "短文案").value)
    }
}
