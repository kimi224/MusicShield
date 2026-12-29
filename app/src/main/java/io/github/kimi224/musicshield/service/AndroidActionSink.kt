package io.github.kimi224.musicshield.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import io.github.kimi224.musicshield.engine.ActionOutcome
import io.github.kimi224.musicshield.engine.ActionSink
import io.github.kimi224.musicshield.engine.SafetyFilters
import io.github.kimi224.musicshield.model.ClickMethod
import io.github.kimi224.musicshield.model.RuleMatch
import kotlin.math.abs

class AndroidActionSink(
    private val service: AccessibilityService,
    private val screenSize: ScreenBoundsProvider,
) : ActionSink {

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun executeClose(match: RuleMatch, onGestureResult: (Boolean) -> Unit): ActionOutcome {
        val root = findRootForWindow(match.windowId) ?: return ActionOutcome.TARGET_CHANGED
        var actionNode: AccessibilityNodeInfo? = null
        var verifyNode: AccessibilityNodeInfo? = null
        try {
            actionNode = findPreOrderNode(root, match.targetNodeIndex) ?: return ActionOutcome.TARGET_CHANGED
            verifyNode = if (match.verifyNodeIndex == match.targetNodeIndex) {
                actionNode
            } else {
                findPreOrderNode(root, match.verifyNodeIndex) ?: return ActionOutcome.TARGET_CHANGED
            }

            if (!bothStillValid(actionNode, verifyNode, match)) return ActionOutcome.TARGET_CHANGED

            if (match.preferredMethod == ClickMethod.ACTION_CLICK) {
                val clicked = try {
                    actionNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                } catch (t: Throwable) {
                    false
                }
                if (clicked) return ActionOutcome.ACTION_CLICK_OK

                // ACTION_CLICK refused: verify BOTH nodes are still live right before gesture.
                if (!match.allowGestureFallback || !bothStillValid(actionNode, verifyNode, match)) {
                    return ActionOutcome.TARGET_CHANGED
                }
            }
            return dispatchGestureAt(match.gestureX, match.gestureY, onGestureResult)
        } finally {
            if (verifyNode !== actionNode) verifyNode?.recycleQuietly()
            actionNode?.recycleQuietly()
            root.recycleQuietly()
        }
    }

    override fun globalBack(): Boolean = try {
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
    } catch (t: Throwable) {
        false
    }

    override fun bringTargetToFront(packageName: String): Boolean {
        val launch = service.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return try {
            service.startActivity(launch)
            true
        } catch (t: Throwable) {
            false
        }
    }

    private fun bothStillValid(
        actionNode: AccessibilityNodeInfo,
        verifyNode: AccessibilityNodeInfo,
        match: RuleMatch,
    ): Boolean {
        if (match.countdown != null) {
            // Only the original button may receive this click, never a parent or adjacent view.
            return actionNode === verifyNode && service.isLiveCountdown(verifyNode, match, screenSize)
        }
        return isCandidateValid(verifyNode, match) && isActionWrapperValid(actionNode, match)
    }

    /** Candidate close/skip node: checks identity, center proximity and gesture point containment. */
    private fun isCandidateValid(node: AccessibilityNodeInfo, match: RuleMatch): Boolean {
        return try {
            if (!node.refresh() || !node.isVisibleToUser || !node.isEnabled) return false
            val r = Rect()
            node.getBoundsInScreen(r)
            if (r.width() <= 0 || r.height() <= 0) return false
            val cx = (r.left + r.right) / 2
            val cy = (r.top + r.bottom) / 2
            if (abs(cx - match.centerX) > 40 || abs(cy - match.centerY) > 40) return false
            if (!containsPoint(r, match.gestureX, match.gestureY)) return false

            SafetyFilters.matchesLiveNodeIdentity(
                liveViewId = node.viewIdResourceName,
                liveText = node.text?.toString(),
                liveDesc = node.contentDescription?.toString(),
                expectedViewId = match.targetViewId,
                textHint = match.targetTextHint,
            )
        } catch (t: Throwable) {
            false
        }
    }

    /** ACTION_CLICK receiver: must be visible/enabled, non-fullscreen and cover the gesture point. */
    private fun isActionWrapperValid(node: AccessibilityNodeInfo, match: RuleMatch): Boolean {
        return try {
            if (!node.refresh() || !node.isVisibleToUser || !node.isEnabled) return false
            val r = Rect()
            node.getBoundsInScreen(r)
            val screen = screenSize.current()
            if (r.width() <= 0 || r.width() > screen.width * 0.8) return false
            if (r.height() <= 0 || r.height() > screen.height * 0.5) return false
            containsPoint(r, match.gestureX, match.gestureY)
        } catch (t: Throwable) {
            false
        }
    }

    private fun containsPoint(r: Rect, x: Int, y: Int): Boolean {
        val m = 16
        return x in (r.left - m)..(r.right + m) && y in (r.top - m)..(r.bottom + m)
    }

    private fun dispatchGestureAt(x: Int, y: Int, onGestureResult: (Boolean) -> Unit): ActionOutcome {
        val screen = screenSize.current()
        if (x < 0 || y < 0 || x >= screen.width || y >= screen.height) return ActionOutcome.GESTURE_REJECTED
        return try {
            val path = Path().apply { moveTo(x.toFloat(), y.toFloat()) }
            val stroke = GestureDescription.StrokeDescription(path, 0L, TAP_STROKE_DURATION_MS)
            val gesture = GestureDescription.Builder().addStroke(stroke).build()
            val accepted = service.dispatchGesture(
                gesture,
                object : AccessibilityService.GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        onGestureResult(true)
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        onGestureResult(false)
                    }
                },
                mainHandler,
            )
            if (accepted) ActionOutcome.GESTURE_DISPATCHED else ActionOutcome.GESTURE_REJECTED
        } catch (t: Throwable) {
            ActionOutcome.GESTURE_REJECTED
        }
    }

    private fun findRootForWindow(windowId: Int): AccessibilityNodeInfo? {
        val wins = try { service.windows ?: emptyList() } catch (t: Throwable) { emptyList() }
        val match = wins.firstOrNull { it.id == windowId }
        if (match != null) {
            val r = try { match.root } catch (t: Throwable) { null }
            if (r != null) return r
        }
        val fallback = try { service.rootInActiveWindow } catch (t: Throwable) { null }
        if (fallback != null && fallback.windowId == windowId) return fallback
        fallback.recycleQuietly()
        return null
    }

    private fun findPreOrderNode(root: AccessibilityNodeInfo, targetIndex: Int): AccessibilityNodeInfo? {
        if (targetIndex < 0) return null
        val deadline = SystemClock.uptimeMillis() + 12L
        return walk(root, targetIndex, intArrayOf(0), deadline, isRoot = true)
    }

    /** Walks pre-order; caller retains ownership of [root]; recycles non-matching descendants only. */
    private fun walk(
        node: AccessibilityNodeInfo,
        targetIndex: Int,
        counter: IntArray,
        deadline: Long,
        isRoot: Boolean,
    ): AccessibilityNodeInfo? {
        val myIdx = counter[0]++
        if (myIdx == targetIndex) return node
        if (SystemClock.uptimeMillis() > deadline) {
            if (!isRoot) node.recycleQuietly()
            return null
        }
        val count = try { node.childCount } catch (t: Throwable) { 0 }
        for (i in 0 until count) {
            val child = try { node.getChild(i) } catch (t: Throwable) { null } ?: continue
            val hit = walk(child, targetIndex, counter, deadline, isRoot = false)
            if (hit != null) {
                if (!isRoot) node.recycleQuietly()
                return hit
            }
        }
        if (!isRoot) node.recycleQuietly()
        return null
    }

    private fun AccessibilityNodeInfo?.recycleQuietly() {
        if (this == null) return
        try { recycle() } catch (t: Throwable) { /* ignore */ }
    }

    companion object {
        private const val TAP_STROKE_DURATION_MS = 45L
    }
}
