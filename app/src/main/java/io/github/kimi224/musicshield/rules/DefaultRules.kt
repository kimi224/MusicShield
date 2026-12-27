package io.github.kimi224.musicshield.rules

object DefaultRules {
    const val TARGET_MUSIC_PACKAGE = "com.heytap.music"
    val SUPPORTED_TARGET_PACKAGES: Set<String> = setOf(TARGET_MUSIC_PACKAGE)

    fun create(enabledPackages: Set<String> = SUPPORTED_TARGET_PACKAGES): RuleSet {
        val targets = enabledPackages.intersect(SUPPORTED_TARGET_PACKAGES)
        return RuleSet(
            enabledPackages = targets,
            promoModal = PromoModalRules(),
            splash = SplashRules(),
            rewardExit = RewardExitRules(),
            safety = SafetyRules(),
            jumpGuard = JumpGuardRules(),
        )
    }
}
