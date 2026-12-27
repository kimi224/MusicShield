package io.github.kimi224.musicshield.testsupport

import io.github.kimi224.musicshield.model.WindowSnapshot
import io.github.kimi224.musicshield.testsupport.Fixtures.node
import io.github.kimi224.musicshield.testsupport.Fixtures.window

/**
 * Sanitized structural fixtures decoded via aapt2 from the four real promo dialog layouts
 * in com.heytap.music 40.17.7.1 (preserving nesting, IDs and representative bounds).
 */
object ModalVariantFixtures {
    private const val P = "com.heytap.music:id/"

    val LAYOUT_FILES: List<String> = listOf(
        "dialog_free_listen_expiry_reminder.xml",
        "free_listening_recommend_dialog.xml",
        "free_vip_guide_dialog.xml",
        "free_vip_notice_dialog.xml",
    )

    private fun n(
        i: Int, p: Int, id: String?, txt: String?, clk: Boolean,
        l: Int, tp: Int, r: Int, b: Int, cls: String = "android.view.View",
    ) = node(i, p, viewId = id, text = txt, clickable = clk, left = l, top = tp, right = r, bottom = b, className = cls)

    fun byLayoutName(name: String): WindowSnapshot = when (name) {
        "dialog_free_listen_expiry_reminder.xml" -> expiryReminder()
        "free_listening_recommend_dialog.xml" -> recommendDialog()
        "free_vip_guide_dialog.xml" -> guideDialog()
        "free_vip_notice_dialog.xml" -> noticeDialog()
        else -> error("Unknown fixture layout: $name")
    }

    fun expiryReminder(windowId: Int = 11): WindowSnapshot = window(
        windowId = windowId,
        nodes = listOf(
            n(0, -1, null, null, false, 0, 0, 1080, 2373),
            n(1, 0, "${P}bg", null, false, 72, 860, 1008, 2130, "com.coui.appcompat.cardview.COUICardView"),
            n(2, 0, "${P}guide_top_pic", null, false, 200, 700, 880, 900),
            n(3, 0, "${P}tvTitle", "看视频领权益，VIP歌曲免费听", false, 160, 980, 920, 1040),
            n(4, 0, "${P}tvDesc", "再看一条广告可继续享受免费畅听", false, 200, 1060, 880, 1100),
            n(5, 0, "${P}btnFreeListening", null, false, 96, 2000, 984, 2165, "android.widget.LinearLayout"),
            n(6, 5, "${P}btnShowAd", "3 s后看视频", true, 96, 2013, 522, 2157, "android.widget.Button"),
            n(7, 5, "${P}btnActivateVip", "开通会员", true, 558, 2013, 984, 2157, "android.widget.Button"),
            n(8, 0, "${P}btnChangeAuto", "关闭自动倒计时", true, 378, 2180, 702, 2253),
            n(9, 0, "${P}close", null, true, 900, 1326, 1032, 1458, "android.widget.ImageView"),
        ),
    )

    fun recommendDialog(windowId: Int = 12): WindowSnapshot = window(
        windowId = windowId,
        nodes = listOf(
            n(0, -1, null, null, false, 0, 0, 1080, 2373),
            n(1, 0, "${P}bg", null, false, 72, 560, 1008, 2240),
            n(2, 0, "${P}title", "VIP 歌曲免费听 30 分钟", false, 180, 760, 900, 830),
            n(3, 0, "${P}btnFreeListening", "看视频免费听", true, 120, 1950, 560, 2070, "android.widget.Button"),
            n(4, 0, "${P}btnChangeAuto", "关闭自动倒计时", true, 378, 2140, 702, 2210),
            n(5, 0, "${P}btnCancel", "取消", true, 580, 1950, 900, 2070, "android.widget.Button"),
            n(6, 0, "${P}close", null, true, 920, 620, 1020, 720, "android.widget.ImageView"),
        ),
    )

    fun guideDialog(windowId: Int = 13): WindowSnapshot = window(
        windowId = windowId,
        nodes = listOf(
            n(0, -1, null, null, false, 0, 0, 1080, 2373, "androidx.core.widget.NestedScrollView"),
            n(1, 0, "${P}conLayout", null, false, 72, 600, 1008, 2000),
            n(2, 1, "${P}title", "免费畅听", false, 200, 700, 880, 770),
            n(3, 1, "${P}btnShowAd", "免费听歌", true, 120, 1750, 560, 1880),
            n(4, 1, "${P}btnClose", "取消", true, 580, 1750, 900, 1880),
            n(5, 1, "${P}btnChangeAuto", "关闭自动倒计时", true, 380, 1920, 700, 1980),
            n(6, 1, "${P}ivClose", null, true, 910, 660, 990, 740, "android.widget.ImageView"),
        ),
    )

    fun noticeDialog(windowId: Int = 14): WindowSnapshot = window(
        windowId = windowId,
        nodes = listOf(
            n(0, -1, null, null, false, 0, 0, 1080, 2373, "androidx.core.widget.NestedScrollView"),
            n(1, 0, "${P}conLayout", null, false, 72, 620, 1008, 2150),
            n(2, 1, "${P}title", "看视频领权益，VIP歌曲免费听", false, 180, 760, 900, 830),
            n(3, 1, "${P}btnShowAd", "3 s后看视频", true, 96, 1880, 522, 2010),
            n(4, 1, "${P}btnActivateVip", "超低价开会员，免广告畅听", true, 558, 1880, 984, 2010),
            n(5, 1, "${P}btnChangeAuto", "关闭自动倒计时", true, 378, 2070, 702, 2135),
            n(6, 1, "${P}ivCloseCongratulation", null, true, 920, 680, 1020, 780, "android.widget.ImageView"),
        ),
    )
}
