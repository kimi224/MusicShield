package io.github.kimi224.musicshield.engine

import io.github.kimi224.musicshield.detector.SplashCountdown

/** Coalesce verification scans separately from the finite search for a late splash button. */
internal class ScanScheduler(
    private val clock: Clock,
    private val scheduler: TaskScheduler,
    private val inForeground: () -> Boolean,
    private val scan: (splashWindowId: Int?) -> Unit,
) {
    private var rescanToken = 0L
    private var rescanDueMs = Long.MAX_VALUE
    private class Probe(val windowId: Int, val startedMs: Long)
    private var splash: Probe? = null

    fun reset() {
        cancelSplash()
        rescanToken++
        rescanDueMs = Long.MAX_VALUE
    }

    fun rescan(delayMs: Long) {
        val due = clock.nowMs() + delayMs
        if (rescanDueMs <= due) return
        rescanDueMs = due
        val token = ++rescanToken
        scheduler.schedule(delayMs) {
            if (token != rescanToken) return@schedule
            rescanDueMs = Long.MAX_VALUE
            scan(null)
        }
    }

    fun cancelSplash() {
        splash = null
    }

    fun onTargetWindow(windowId: Int, cls: String?, enabled: Boolean) {
        if (!enabled || !SplashCountdown.isSplashActivity(cls)) {
            cancelSplash()
        } else if (splash?.windowId != windowId) {
            val probe = Probe(windowId, clock.nowMs())
            splash = probe
            scheduleNext(probe, 0)
        }
    }

    // Custom-drawn countdowns can appear after the initial tree without another content event.
    // Use absolute offsets so a busy worker never plays back a backlog of stale scans.
    private fun scheduleNext(probe: Probe, step: Int) {
        val age = clock.nowMs() - probe.startedMs
        var next = step
        while (next < OFFSETS_MS.size && OFFSETS_MS[next] <= age) next++
        val offset = OFFSETS_MS.getOrNull(next) ?: return
        scheduler.schedule(offset - age) {
            if (splash !== probe) return@schedule
            if (clock.nowMs() - probe.startedMs > 4_000L || !inForeground()) {
                cancelSplash()
                return@schedule
            }
            scan(probe.windowId)
            if (splash === probe) scheduleNext(probe, next + 1)
        }
    }

    private companion object {
        val OFFSETS_MS = longArrayOf(160, 360, 680, 1_100, 1_700, 2_500, 3_600)
    }
}
