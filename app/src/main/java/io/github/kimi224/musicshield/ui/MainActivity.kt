package io.github.kimi224.musicshield.ui

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Insets
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.FrameLayout
import android.widget.Toast
import io.github.kimi224.musicshield.R
import io.github.kimi224.musicshield.config.UserPreferences
import io.github.kimi224.musicshield.rules.DefaultRules
import io.github.kimi224.musicshield.service.ShieldAccessibilityService

class MainActivity : Activity() {
    private lateinit var prefs: UserPreferences
    private lateinit var palette: UiPalette
    private lateinit var rootFrame: FrameLayout
    private lateinit var screen: MainScreenBuilder
    private var settingsDialog: SettingsSheetDialog? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private val uiTicker = object : Runnable {
        override fun run() {
            renderStatus()
            mainHandler.postDelayed(this, 400L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = UserPreferences(this)
        palette = if (prefs.uiThemeDark) UiPalette.Dark else UiPalette.Light
        rootFrame = FrameLayout(this)
        setContentView(rootFrame)
        screen = MainScreenBuilder(this).apply { buildInto(rootFrame, prefs.uiThemeDark) }
        applySystemBarInsets()
        applyPalette()
        screen.turntable.setOnClickListener { launchMusic() }
        screen.themeToggle.setOnClickListener { toggleTheme() }
        screen.settingsBtn.setOnClickListener { openSettingsSheet() }
        renderStatus()
    }

    private fun applySystemBarInsets() {
        rootFrame.setOnApplyWindowInsetsListener { _, insets ->
            val r = readSystemBarInsets(insets)
            screen.contentColumn.setPadding(r.left, r.top, r.right, r.bottom)
            insets
        }
        rootFrame.requestApplyInsets()
    }

    private fun readSystemBarInsets(insets: WindowInsets): Rect {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val i: Insets = insets.getInsets(WindowInsets.Type.systemBars())
            return Rect(i.left, i.top, i.right, i.bottom)
        }
        @Suppress("DEPRECATION")
        return Rect(
            insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
            insets.systemWindowInsetRight, insets.systemWindowInsetBottom
        )
    }

    override fun onResume() {
        super.onResume()
        screen.turntable.onScreenResume()
        renderStatus()
        mainHandler.post(uiTicker)
    }

    override fun onPause() {
        mainHandler.removeCallbacks(uiTicker)
        screen.turntable.onScreenPause()
        super.onPause()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(uiTicker)
        settingsDialog?.let {
            if (it.isShowing) it.dismiss()
        }
        settingsDialog = null
        rootFrame.animate().cancel()
        rootFrame.scaleX = 1f
        rootFrame.scaleY = 1f
        rootFrame.translationY = 0f
        super.onDestroy()
    }

    private fun toggleTheme() {
        prefs.uiThemeDark = !prefs.uiThemeDark
        palette = if (prefs.uiThemeDark) UiPalette.Dark else UiPalette.Light
        screen.themeToggle.setDark(prefs.uiThemeDark, animate = true)
        applyPalette()
        renderStatus()
    }

    @Suppress("DEPRECATION")
    private fun applyPalette() {
        rootFrame.setBackgroundColor(palette.bg)
        window.statusBarColor = palette.bg
        window.navigationBarColor = palette.bg
        screen.brandView.setTextColor(palette.ink)
        screen.themeToggle.applyPalette(palette)
        screen.themeToggle.background = rippleBox(this, palette, palette.iconBg, 11, palette.iconBorder)
        screen.settingsBtn.imageTintList = ColorStateList.valueOf(palette.ink)
        screen.settingsBtn.background = rippleBox(this, palette, palette.iconBg, 11, palette.iconBorder)
        val badgeBg = circleBox(palette.warn)
        badgeBg.setStroke(this.dp(1), palette.bg)
        screen.alertBadge.background = badgeBg

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(if (palette.dark) 0 else mask, mask)
        }
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = if (palette.dark) {
            0
        } else {
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
    }

    private fun renderStatus() {
        val enabled = isAccessibilityEnabledInSettings()
        val connected = ShieldAccessibilityService.isServiceInstanceConnected()
        val level = UiStatusModel.level(enabled, connected)
        val tone = UiStatusModel.ledTone(level, prefs.targetMusicEnabled)
        screen.turntable.applyPalette(palette, tone)
        screen.alertBadge.visibility = if (UiStatusModel.showAlertBadge(level)) View.VISIBLE else View.GONE
        settingsDialog?.refreshContent(level)
    }

    private fun openSettingsSheet() {
        if (settingsDialog?.isShowing == true) return
        val dialog = SettingsSheetDialog(
            this, prefs, palette,
            onAccessibilityClick = {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            },
            onAppDetailsClick = {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
            },
            onDialogDismissed = { settingsDialog = null }
        )
        settingsDialog = dialog
        dialog.showSheet()
        renderStatus()
    }

    private fun launchMusic() {
        val target = packageManager.getLaunchIntentForPackage(DefaultRules.TARGET_MUSIC_PACKAGE)
        if (target != null) {
            startActivity(target)
        } else {
            Toast.makeText(this, R.string.toast_target_not_installed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun isAccessibilityEnabledInSettings(): Boolean {
        val raw = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?: return false
        val myPackage = packageName
        return raw.split(':').any { token ->
            ComponentName.unflattenFromString(token)?.packageName == myPackage
        }
    }
}
