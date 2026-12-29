package io.github.kimi224.musicshield.service

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import io.github.kimi224.musicshield.detector.SplashCountdown
import io.github.kimi224.musicshield.engine.ForegroundWindow
import io.github.kimi224.musicshield.engine.WindowSource
import io.github.kimi224.musicshield.model.NodeData
import io.github.kimi224.musicshield.model.RuleMatch
import io.github.kimi224.musicshield.model.WindowSnapshot
import io.github.kimi224.musicshield.rules.DefaultRules

/**
 * Android window-tree scanner. Strict package allowlist on root nodes before any traversal,
 * foreground active/focused window filter, and bounded total time/node budgets.
 */
class WindowScanner(private val service: AccessibilityService) : WindowSource {

    override fun scanTargetWindows(enabledPackages: Set<String>, nowMs: Long): List<WindowSnapshot> {
        if (enabledPackages.isEmpty()) return emptyList()
        val collected = LinkedHashMap<Int, Pair<AccessibilityWindowInfo?, AccessibilityNodeInfo>>()
        try {
            collectFromWindows(enabledPackages, collected)
            collectFromActiveRoot(enabledPackages, collected)

            val overallDeadline = SystemClock.uptimeMillis() + TOTAL_SCAN_BUDGET_MS
            val snapshots = ArrayList<WindowSnapshot>(collected.size)
            val ordered = collected.entries.sortedByDescending { it.value.first?.isActive == true }
            for (entry in ordered) {
                val windowId = entry.key
                val (winInfo, root) = entry.value
                val pkg = root.packageName?.toString().orEmpty()
                if (pkg !in enabledPackages) continue
                if (SystemClock.uptimeMillis() > overallDeadline) break

                val nodes = ArrayList<NodeData>()
                visit(root, parentIndex = -1, depth = 0, out = nodes, deadlineMs = overallDeadline)
                if (nodes.isEmpty()) continue // never emit budget-exhausted empty trees

                val isActive = winInfo?.isActive ?: true
                snapshots.add(
                    WindowSnapshot(
                        windowId = windowId,
                        packageName = pkg,
                        windowType = winInfo?.type ?: AccessibilityWindowInfo.TYPE_APPLICATION,
                        isActive = isActive,
                        isFocused = winInfo?.isFocused ?: isActive,
                        activityClass = null,
                        nodes = nodes,
                    ),
                )
            }
            return snapshots
        } finally {
            for (pair in collected.values) recycleQuietly(pair.second)
        }
    }

    override fun currentForeground(): ForegroundWindow? {
        val wins = safeWindows()
        val activeWin = wins.firstOrNull { it.isActive && it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            ?: wins.firstOrNull { it.isActive }
        if (activeWin != null) {
            val root = try { activeWin.root } catch (t: Throwable) { null }
            if (root != null) {
                try {
                    val pkg = root.packageName?.toString()
                    if (!pkg.isNullOrEmpty()) {
                        val hint = root.className?.toString() ?: activeWin.title?.toString()
                        return ForegroundWindow(pkg, hint)
                    }
                } finally {
                    recycleQuietly(root)
                }
            }
        }
        val root = try { service.rootInActiveWindow } catch (t: Throwable) { null } ?: return null
        try {
            val pkg = root.packageName?.toString() ?: return null
            return ForegroundWindow(pkg, root.className?.toString())
        } finally {
            recycleQuietly(root)
        }
    }

    private fun collectFromWindows(
        enabledPackages: Set<String>,
        out: LinkedHashMap<Int, Pair<AccessibilityWindowInfo?, AccessibilityNodeInfo>>,
    ) {
        val activeWindowId = safeWindows().firstOrNull { it.isActive }?.id
        for (win in safeWindows()) {
            if (!win.isActive && !win.isFocused && win.id != activeWindowId) continue
            val root = try { win.root } catch (t: Throwable) { null } ?: continue
            val pkg = root.packageName?.toString()
            if (pkg == null || pkg !in enabledPackages || out.containsKey(win.id)) {
                recycleQuietly(root)
                continue
            }
            out[win.id] = win to root
        }
    }

    private fun collectFromActiveRoot(
        enabledPackages: Set<String>,
        out: LinkedHashMap<Int, Pair<AccessibilityWindowInfo?, AccessibilityNodeInfo>>,
    ) {
        val root = try { service.rootInActiveWindow } catch (t: Throwable) { null } ?: return
        val pkg = root.packageName?.toString()
        if (pkg == null || pkg !in enabledPackages || out.containsKey(root.windowId)) {
            recycleQuietly(root)
            return
        }
        out[root.windowId] = null to root
    }

    private fun visit(
        node: AccessibilityNodeInfo,
        parentIndex: Int,
        depth: Int,
        out: MutableList<NodeData>,
        deadlineMs: Long,
    ) {
        if (out.size >= MAX_NODES_PER_WINDOW || depth > MAX_DEPTH) return
        if (SystemClock.uptimeMillis() > deadlineMs) return

        val myIndex = out.size
        out.add(node.snapshot(myIndex, parentIndex))

        val childCount = try { node.childCount } catch (t: Throwable) { 0 }
        for (i in 0 until childCount) {
            if (out.size >= MAX_NODES_PER_WINDOW || SystemClock.uptimeMillis() > deadlineMs) break
            val child = try { node.getChild(i) } catch (t: Throwable) { null } ?: continue
            try {
                visit(child, myIndex, depth + 1, out, deadlineMs)
            } finally {
                recycleQuietly(child)
            }
        }
    }

    private fun safeWindows(): List<AccessibilityWindowInfo> = try {
        service.windows ?: emptyList()
    } catch (t: Throwable) {
        emptyList()
    }

    companion object {
        private const val MAX_NODES_PER_WINDOW = 500
        private const val MAX_DEPTH = 22
        private const val TOTAL_SCAN_BUDGET_MS = 25L
    }
}

/** Use the same fields during initial detection and the last live check before a click. */
private fun AccessibilityNodeInfo.snapshot(index: Int, parentIndex: Int): NodeData {
    val rect = Rect()
    getBoundsInScreen(rect)
    return NodeData(
        index = index,
        parentIndex = parentIndex,
        viewId = viewIdResourceName,
        text = text?.toString(),
        contentDescription = contentDescription?.toString(),
        className = className?.toString(),
        clickable = isClickable,
        enabled = isEnabled,
        visible = isVisibleToUser,
        left = rect.left,
        top = rect.top,
        right = rect.right,
        bottom = rect.bottom,
    )
}

private fun recycleQuietly(node: AccessibilityNodeInfo?) {
    if (node == null) return
    try { node.recycle() } catch (t: Throwable) { /* already recycled */ }
}

internal fun AccessibilityService.isLiveCountdown(
    node: AccessibilityNodeInfo,
    match: RuleMatch,
    screenSize: ScreenBoundsProvider,
): Boolean {
    val expected = match.countdown ?: return false
    var active: AccessibilityNodeInfo? = null
    var markers: List<AccessibilityNodeInfo> = emptyList()
    try {
        active = rootInActiveWindow ?: return false
        val pkg = DefaultRules.TARGET_MUSIC_PACKAGE
        if (active.windowId != match.windowId || active.packageName?.toString() != pkg) return false
        val id = expected.adjacentViewId
        if (id != null) markers = active.findAccessibilityNodeInfosByViewId(id).orEmpty()
        val adjacent = markers.mapNotNull {
            if (it.refresh() && it.windowId == match.windowId && it.packageName?.toString() == pkg) {
                it.snapshot(-1, -1)
            } else null
        }
        if (!node.refresh() || node.windowId != match.windowId || node.packageName?.toString() != pkg) return false
        val button = node.snapshot(match.verifyNodeIndex, -1)
        return SplashCountdown.matchesLive(match, button, adjacent, screenSize.current())
    } catch (_: RuntimeException) {
        return false
    } finally {
        markers.forEach(::recycleQuietly)
        recycleQuietly(active)
    }
}
