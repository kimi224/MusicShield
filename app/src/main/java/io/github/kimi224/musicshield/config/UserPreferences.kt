package io.github.kimi224.musicshield.config

import android.content.Context
import android.content.SharedPreferences
import io.github.kimi224.musicshield.rules.DefaultRules
import io.github.kimi224.musicshield.rules.RuleSet

class UserPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var targetMusicEnabled: Boolean
        get() = prefs.getBoolean(KEY_TARGET_MUSIC, true)
        set(value) = prefs.edit().putBoolean(KEY_TARGET_MUSIC, value).apply()

    var promoModalEnabled: Boolean
        get() = prefs.getBoolean(KEY_PROMO_MODAL, true)
        set(value) = prefs.edit().putBoolean(KEY_PROMO_MODAL, value).apply()

    var splashSkipEnabled: Boolean
        get() = prefs.getBoolean(KEY_SPLASH_SKIP, true)
        set(value) = prefs.edit().putBoolean(KEY_SPLASH_SKIP, value).apply()

    var jumpGuardEnabled: Boolean
        get() = prefs.getBoolean(KEY_JUMP_GUARD, true)
        set(value) = prefs.edit().putBoolean(KEY_JUMP_GUARD, value).apply()

    var rewardExitEnabled: Boolean
        get() = prefs.getBoolean(KEY_REWARD_EXIT, true)
        set(value) = prefs.edit().putBoolean(KEY_REWARD_EXIT, value).apply()

    var uiThemeDark: Boolean
        get() = prefs.getBoolean(KEY_UI_THEME_DARK, false)
        set(value) = prefs.edit().putBoolean(KEY_UI_THEME_DARK, value).apply()

    fun loadRules(): RuleSet {
        val packages = if (targetMusicEnabled) {
            DefaultRules.SUPPORTED_TARGET_PACKAGES
        } else {
            emptySet()
        }
        val base = DefaultRules.create(packages)
        return base.copy(
            promoModal = base.promoModal.copy(enabled = promoModalEnabled),
            splash = base.splash.copy(enabled = splashSkipEnabled),
            jumpGuard = base.jumpGuard.copy(enabled = jumpGuardEnabled),
            rewardExit = base.rewardExit.copy(enabled = rewardExitEnabled),
        )
    }

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    companion object {
        private const val PREFS_NAME = "music_shield_settings"
        private const val KEY_TARGET_MUSIC = "target_music_enabled"
        private const val KEY_PROMO_MODAL = "promo_modal_enabled"
        private const val KEY_SPLASH_SKIP = "splash_skip_enabled"
        private const val KEY_JUMP_GUARD = "jump_guard_enabled"
        private const val KEY_REWARD_EXIT = "reward_exit_enabled"
        private const val KEY_UI_THEME_DARK = "ui_theme_dark"
    }
}
