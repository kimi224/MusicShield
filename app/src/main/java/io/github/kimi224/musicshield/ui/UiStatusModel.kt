package io.github.kimi224.musicshield.ui

enum class ServiceLevel { CONNECTED, PENDING, OFF }

enum class LedTone { OK, WARN, MUTED }

object UiStatusModel {
    fun level(enabledInSettings: Boolean, serviceConnected: Boolean): ServiceLevel = when {
        enabledInSettings && serviceConnected -> ServiceLevel.CONNECTED
        enabledInSettings -> ServiceLevel.PENDING
        else -> ServiceLevel.OFF
    }

    fun ledTone(level: ServiceLevel, targetMusicEnabled: Boolean): LedTone = when {
        !targetMusicEnabled -> LedTone.MUTED
        level == ServiceLevel.CONNECTED -> LedTone.OK
        else -> LedTone.WARN
    }

    fun showAlertBadge(level: ServiceLevel): Boolean = level != ServiceLevel.CONNECTED
}
