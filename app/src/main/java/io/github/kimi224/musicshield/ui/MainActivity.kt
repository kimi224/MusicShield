package io.github.kimi224.musicshield.ui

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Button
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import io.github.kimi224.musicshield.R
import io.github.kimi224.musicshield.config.UserPreferences
import io.github.kimi224.musicshield.rules.DefaultRules
import io.github.kimi224.musicshield.service.ShieldAccessibilityService
import io.github.kimi224.musicshield.stats.ActionHistory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var prefs: UserPreferences
    private lateinit var tvServiceStatus: TextView
    private lateinit var tvStatsSummary: TextView
    private lateinit var tvHistory: TextView
    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastRenderedVersion: Long = -1L
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

    private val uiTicker = object : Runnable {
        override fun run() {
            renderStats()
            mainHandler.postDelayed(this, 400L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        applySystemBarInsets()
        prefs = UserPreferences(this)

        tvServiceStatus = findViewById(R.id.tvServiceStatus)
        tvStatsSummary = findViewById(R.id.tvStatsSummary)
        tvHistory = findViewById(R.id.tvHistory)

        setupSwitches()
        setupButtons()
        renderStatus()
        renderStats()
    }

    private fun applySystemBarInsets() {
        val root = findViewById<android.widget.ScrollView>(R.id.rootScroll)
        root.setOnApplyWindowInsetsListener { v, insets ->
            val pair = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                readModernInsets(insets)
            } else {
                readLegacyInsets(insets)
            }
            v.setPadding(v.paddingLeft, pair.first, v.paddingRight, pair.second)
            insets
        }
    }

    @android.annotation.TargetApi(android.os.Build.VERSION_CODES.R)
    private fun readModernInsets(insets: android.view.WindowInsets): Pair<Int, Int> {
        val bars = insets.getInsets(android.view.WindowInsets.Type.systemBars())
        return bars.top to bars.bottom
    }

    @Suppress("DEPRECATION")
    private fun readLegacyInsets(insets: android.view.WindowInsets): Pair<Int, Int> =
        insets.systemWindowInsetTop to insets.systemWindowInsetBottom

    override fun onResume() {
        super.onResume()
        renderStatus()
        renderStats()
        mainHandler.post(uiTicker)
    }

    override fun onPause() {
        mainHandler.removeCallbacks(uiTicker)
        super.onPause()
    }

    private fun setupSwitches() {
        val swTarget = findViewById<Switch>(R.id.swTargetMusic)
        val swPromo = findViewById<Switch>(R.id.swPromoModal)
        val swSplash = findViewById<Switch>(R.id.swSplashSkip)
        val swJump = findViewById<Switch>(R.id.swJumpGuard)
        val swReward = findViewById<Switch>(R.id.swRewardExit)

        swTarget.isChecked = prefs.targetMusicEnabled
        swPromo.isChecked = prefs.promoModalEnabled
        swSplash.isChecked = prefs.splashSkipEnabled
        swJump.isChecked = prefs.jumpGuardEnabled
        swReward.isChecked = prefs.rewardExitEnabled

        swTarget.setOnCheckedChangeListener { _, isChecked -> prefs.targetMusicEnabled = isChecked }
        swPromo.setOnCheckedChangeListener { _, isChecked -> prefs.promoModalEnabled = isChecked }
        swSplash.setOnCheckedChangeListener { _, isChecked -> prefs.splashSkipEnabled = isChecked }
        swJump.setOnCheckedChangeListener { _, isChecked -> prefs.jumpGuardEnabled = isChecked }
        swReward.setOnCheckedChangeListener { _, isChecked -> prefs.rewardExitEnabled = isChecked }
    }

    private fun setupButtons() {
        findViewById<Button>(R.id.btnAccessibilitySettings).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        findViewById<Button>(R.id.btnAppSettings).setOnClickListener {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        }
        findViewById<Button>(R.id.btnOpenMusic).setOnClickListener {
            val target = packageManager.getLaunchIntentForPackage(DefaultRules.TARGET_MUSIC_PACKAGE)
            if (target != null) {
                startActivity(target)
            } else {
                Toast.makeText(this, R.string.toast_target_not_installed, Toast.LENGTH_SHORT).show()
            }
        }
        findViewById<Button>(R.id.btnClearStats).setOnClickListener {
            ActionHistory.clear()
            renderStats()
        }
    }

    private fun renderStatus() {
        val enabled = isAccessibilityEnabledInSettings()
        val connected = isServiceConnectedViaSystem()
        tvServiceStatus.text = when {
            enabled && connected -> getString(R.string.status_enabled_connected)
            enabled -> getString(R.string.status_enabled_not_bound)
            else -> getString(R.string.status_disabled)
        }
    }

    private fun renderStats() {
        val version = ActionHistory.version
        if (version == lastRenderedVersion) return
        lastRenderedVersion = version

        val lastDismissText = if (ActionHistory.lastDismissMs >= 0L) {
            getString(R.string.stats_ms_value, ActionHistory.lastDismissMs)
        } else {
            getString(R.string.stats_ms_none)
        }
        tvStatsSummary.text = getString(R.string.stats_summary_format, ActionHistory.closedCount, lastDismissText)

        val items = ActionHistory.snapshot().take(10)
        tvHistory.text = if (items.isEmpty()) {
            getString(R.string.history_empty)
        } else {
            items.joinToString("\n") { entry ->
                val time = timeFormat.format(Date(entry.timestampMs))
                getString(R.string.history_row_format, "$time · ${entry.label}", entry.detail)
            }
        }
    }

    private fun isAccessibilityEnabledInSettings(): Boolean {
        val raw = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?: return false
        val myPackage = packageName
        return raw.split(':').any { token ->
            val component = ComponentName.unflattenFromString(token)
            component?.packageName == myPackage
        }
    }

    private fun isServiceConnectedViaSystem(): Boolean =
        ShieldAccessibilityService.isServiceInstanceConnected()
}
