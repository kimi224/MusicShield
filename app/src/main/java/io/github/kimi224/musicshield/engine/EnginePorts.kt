package io.github.kimi224.musicshield.engine

import io.github.kimi224.musicshield.model.RuleMatch
import io.github.kimi224.musicshield.model.WindowSnapshot

enum class EventKind { WINDOW_STATE, WINDOW_CONTENT, WINDOWS_CHANGED, VIEW_CLICKED }

enum class ActionOutcome {
    ACTION_CLICK_OK,
    GESTURE_DISPATCHED,
    GESTURE_REJECTED,
    TARGET_CHANGED,
}

data class ForegroundWindow(val packageName: String, val classHint: String? = null)

fun interface Clock {
    fun nowMs(): Long
}

fun interface ShieldLogger {
    fun log(line: String)
}

interface TaskScheduler {
    /** Schedules a task on the engine's single worker thread. delayMs = 0 enqueues asynchronously. */
    fun schedule(delayMs: Long, task: () -> Unit)
}

interface WindowSource {
    /** MUST return node trees ONLY for enabledPackages. Other packages' trees must never be traversed. */
    fun scanTargetWindows(enabledPackages: Set<String>, nowMs: Long): List<WindowSnapshot>

    /** Cheap check of current active foreground application window (no full tree walk). */
    fun currentForeground(): ForegroundWindow?
}

interface ActionSink {
    /**
     * Verifies the live target node on the worker thread and performs ACTION_CLICK or verified
     * gesture fallback. Returns TARGET_CHANGED without firing any gesture if the dialog/node
     * has disappeared, moved or changed identity. Gesture callback fires only for gestures.
     */
    fun executeClose(match: RuleMatch, onGestureResult: (Boolean) -> Unit): ActionOutcome

    fun globalBack(): Boolean
    fun bringTargetToFront(packageName: String): Boolean
}
