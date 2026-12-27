package io.github.kimi224.musicshield.rules

data class PromoModalRules(
    val enabled: Boolean = true,
    val strongAnchorViewIds: Set<String> = setOf("com.heytap.music:id/btnChangeAuto"),
    val anchorTextKeywords: List<String> = listOf("关闭自动倒计时", "后看视频", "再看一条广告", "看视频领权益"),
    val modalContentViewIds: Set<String> = setOf(
        "com.heytap.music:id/bg",
        "com.heytap.music:id/conLayout",
        "com.heytap.music:id/btnShowAd",
        "com.heytap.music:id/btnActivateVip",
        "com.heytap.music:id/btnFreeListening",
        "com.heytap.music:id/tvDesc",
        "com.heytap.music:id/tvTitle",
        "com.heytap.music:id/title",
        "com.heytap.music:id/desc",
    ),
    val closeViewIds: List<String> = listOf(
        "com.heytap.music:id/close",
        "com.heytap.music:id/ivClose",
        "com.heytap.music:id/ivCloseCongratulation",
        "com.heytap.music:id/btnCancel",
        "com.heytap.music:id/btnClose",
        "com.heytap.music:id/ibClose",
    ),
    val userToggleSuppressMs: Long = 30_000L,
    val userActionSuppressMs: Long = 8_000L,
    val maxCloseAreaFraction: Double = 0.12,
    val modalEnvelopeMarginPx: Int = 160,
)

data class SplashRules(
    val enabled: Boolean = true,
    val topRegionMaxYFraction: Double = 0.28,
    val bottomRegionMinYFraction: Double = 0.84,
    val sideMarginFraction: Double = 0.30,
    val maxNodeWidthFraction: Double = 0.36,
    val maxNodeHeightFraction: Double = 0.12,
    val minNodeWidthPx: Int = 32,
    val minNodeHeightPx: Int = 20,
    val userClickGraceMs: Long = 1_500L,
    val excludeActivityKeywords: List<String> = listOf("Reward"),
    val activityContextKeywords: List<String> = listOf(
        "Splash", "openadsdk", "anythink", "mobad", "ksad", "AdActivity",
    ),
    val rewardMarkerKeywords: List<String> = listOf(
        "完成任务后获得奖励", "继续试玩", "立即领奖", "领取奖励后", "去下载",
    ),
)

data class RewardExitRules(
    val enabled: Boolean = true,
    val watchWindowMs: Long = 25_000L,
    val userInteractionGraceMs: Long = 6_000L,
    val classKeywords: List<String> = listOf("RewardVideo", "RewardAd", "RewardLoading", "TTAdActivity"),
    val homeActivitySuffixes: List<String> = listOf(".MainActivity"),
    val intentTriggerViewIds: Set<String> = setOf(
        "com.heytap.music:id/btnShowAd",
        "com.heytap.music:id/btnFreeListening",
    ),
    val intentTriggerViewIdKeywords: List<String> = listOf("free", "showad", "watchad", "reward"),
    val closeDescriptionKeywords: List<String> = listOf("关闭"),
    val closeViewIdSuffixes: List<String> = listOf(":id/close", ":id/iv_close", ":id/tt_iv_close", ":id/ivClose"),
    val maxNodeAreaFraction: Double = 0.03,
)

data class SafetyRules(
    val protectedWindowClassKeywords: List<String> = listOf(
        "Keyguard", "LockScreen", "Biometric", "Fingerprint", "FaceUnlock",
        "PackageInstaller", "Permission", "VpnDialog", "Settings", "Confirm",
        "Payment", "Cashier", "Checkout", "Wallet", "PayActivity", "PayDialog", "PayEntry",
        "InCall", "Dialer", "Telecom", "AlarmAlert", "AlarmClock", "Emergency",
    ),
    val protectedTextKeywords: List<String> = listOf(
        "支付密码", "确认支付", "立即支付", "收银台", "交易密码", "银行卡密码",
        "输入密码", "允许安装", "允许来自此来源", "是否允许", "始终允许", "本次使用允许",
        "指纹验证", "人脸验证",
    ),
    val protectedPackages: Set<String> = setOf(
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.oplus.permissioncontroller",
        "com.android.settings",
        "com.android.systemui",
        "com.coloros.safecenter",
        "com.oplus.safecenter",
        "android",
        "com.android.incallui",
        "com.android.server.telecom",
        "com.android.contacts",
        "com.google.android.dialer",
        "com.oplus.dialer",
        "com.coloros.dialer",
        "com.android.deskclock",
        "com.android.alarmclock",
        "com.coloros.alarmclock",
        "com.oplus.clock",
    ),
)

data class JumpGuardRules(
    val enabled: Boolean = true,
    val strictWindowAfterLaunchMs: Long = 10_000L,
    val windowAfterAdCloseMs: Long = 6_000L,
    val userClickGraceMs: Long = 2_000L,
    val maxRescuesPerSession: Int = 3,
    val maxRescuesPerMinute: Int = 4,
    val verifyDelaysMs: List<Long> = listOf(90L, 220L),
)

data class RuleSet(
    val enabledPackages: Set<String>,
    val promoModal: PromoModalRules,
    val splash: SplashRules,
    val rewardExit: RewardExitRules,
    val safety: SafetyRules,
    val jumpGuard: JumpGuardRules,
)
