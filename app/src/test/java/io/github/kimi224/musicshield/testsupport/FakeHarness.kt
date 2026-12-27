package io.github.kimi224.musicshield.testsupport

import io.github.kimi224.musicshield.engine.ActionOutcome
import io.github.kimi224.musicshield.engine.ActionSink
import io.github.kimi224.musicshield.engine.Clock
import io.github.kimi224.musicshield.engine.ForegroundWindow
import io.github.kimi224.musicshield.engine.TaskScheduler
import io.github.kimi224.musicshield.engine.WindowSource
import io.github.kimi224.musicshield.model.NodeData
import io.github.kimi224.musicshield.model.RuleMatch
import io.github.kimi224.musicshield.model.ScreenSize
import io.github.kimi224.musicshield.model.WindowSnapshot
import io.github.kimi224.musicshield.rules.DefaultRules
import io.github.kimi224.musicshield.rules.RuleSet

class FakeClock(var now: Long = 1_000L) : Clock {
    override fun nowMs(): Long = now
}

class FakeScheduler(private val clock: FakeClock) : TaskScheduler {
    private data class Task(val dueMs: Long, val seq: Long, val action: () -> Unit)

    private val queue = ArrayList<Task>()
    private var nextSeq = 0L

    override fun schedule(delayMs: Long, task: () -> Unit) {
        queue.add(Task(clock.nowMs() + delayMs.coerceAtLeast(0L), nextSeq++, task))
    }

    fun advanceBy(deltaMs: Long) {
        val target = clock.nowMs() + deltaMs
        while (true) {
            val next = queue.filter { it.dueMs <= target }.minWithOrNull(compareBy({ it.dueMs }, { it.seq }))
            if (next == null) break
            queue.remove(next)
            clock.now = maxOf(clock.now, next.dueMs)
            next.action()
        }
        clock.now = target
    }
}

class FakeWindowSource : WindowSource {
    var snapshots: List<WindowSnapshot> = emptyList()
    var foregroundPkg: String? = null
    var foregroundClass: String? = null

    override fun scanTargetWindows(enabledPackages: Set<String>, nowMs: Long): List<WindowSnapshot> =
        snapshots.filter { it.packageName in enabledPackages }

    override fun currentForeground(): ForegroundWindow? {
        val pkg = foregroundPkg ?: snapshots.firstOrNull { it.isActive }?.packageName
        return pkg?.let { ForegroundWindow(it, foregroundClass) }
    }
}

class FakeActionSink : ActionSink {
    val calls = ArrayList<RuleMatch>()
    val outcomes = ArrayList<ActionOutcome>()
    private val gestureCallbacks = ArrayList<(Boolean) -> Unit>()

    var outcome: ActionOutcome = ActionOutcome.ACTION_CLICK_OK
    var onCloseEffect: (() -> Unit)? = null
    var backCount: Int = 0
    var backResult: Boolean = true
    val broughtFront = ArrayList<String>()
    var bringFrontResult: Boolean = true

    override fun executeClose(match: RuleMatch, onGestureResult: (Boolean) -> Unit): ActionOutcome {
        val result = outcome
        calls.add(match)
        outcomes.add(result)
        if (result == ActionOutcome.GESTURE_DISPATCHED) gestureCallbacks.add(onGestureResult)
        onCloseEffect?.invoke()
        return result
    }

    fun completeStoredGesture(index: Int, completed: Boolean) {
        gestureCallbacks[index].invoke(completed)
    }

    override fun globalBack(): Boolean {
        backCount++
        return backResult
    }

    override fun bringTargetToFront(packageName: String): Boolean {
        broughtFront.add(packageName)
        return bringFrontResult
    }
}

object Fixtures {
    val screen = ScreenSize(1080, 2373)
    val rules: RuleSet = DefaultRules.create()

    fun node(
        index: Int,
        parent: Int,
        viewId: String? = null,
        text: String? = null,
        desc: String? = null,
        clickable: Boolean = false,
        left: Int = 0,
        top: Int = 0,
        right: Int = 100,
        bottom: Int = 50,
        className: String = "android.view.View",
    ) = NodeData(
        index = index,
        parentIndex = parent,
        viewId = viewId,
        text = text,
        contentDescription = desc,
        className = className,
        clickable = clickable,
        enabled = true,
        visible = true,
        left = left,
        top = top,
        right = right,
        bottom = bottom,
    )

    fun window(
        windowId: Int = 1,
        nodes: List<NodeData>,
        pkg: String = DefaultRules.TARGET_MUSIC_PACKAGE,
        isActive: Boolean = true,
    ) = WindowSnapshot(
        windowId = windowId,
        packageName = pkg,
        windowType = 1,
        isActive = isActive,
        isFocused = isActive,
        activityClass = null,
        nodes = nodes,
    )

    private const val P = "com.heytap.music:id/"

    fun promoModalWindow(
        windowId: Int = 1,
        closeId: String = "com.heytap.music:id/close",
        closeClickable: Boolean = true,
    ): WindowSnapshot = window(
        windowId = windowId,
        nodes = listOf(
            node(0, -1, left = 0, top = 0, right = 1080, bottom = 2373),
            node(
                1, 0, viewId = "${P}bg", left = 72, top = 900, right = 1008, bottom = 2140,
                className = "com.coui.appcompat.cardview.COUICardView",
            ),
            node(
                2, 0, viewId = "${P}btnChangeAuto", text = "关闭自动倒计时",
                clickable = true, left = 378, top = 2180, right = 702, bottom = 2253,
            ),
            node(
                3, 0, viewId = closeId, clickable = closeClickable,
                left = 900, top = 1326, right = 1032, bottom = 1458,
            ),
        ),
    )
}
