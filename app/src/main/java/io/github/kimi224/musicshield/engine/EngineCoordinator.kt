package io.github.kimi224.musicshield.engine
import io.github.kimi224.musicshield.detector.AdDetector
import io.github.kimi224.musicshield.detector.SplashCountdown
import io.github.kimi224.musicshield.model.ScreenSize
import io.github.kimi224.musicshield.rules.DefaultRules
import io.github.kimi224.musicshield.rules.RuleSet
/**
 * Single-threaded engine brain (all public methods called on worker thread).
 * Routes events, tracks per-window Activity classes, user-intent sessions and rescans.
 */
class EngineCoordinator(
    private val ownPackage: String,
    private val launcherPackages: Set<String>,
    private val clock: Clock,
    scheduler: TaskScheduler,
    private val windowSource: WindowSource,
    private val actionSink: ActionSink,
    private val screenSize: () -> ScreenSize,
    private val logger: ShieldLogger,
    initialRules: RuleSet = DefaultRules.create(),
) {
    private val adDetector = AdDetector()
    private val scans = ScanScheduler(clock, scheduler, ::isTargetForegroundNow, ::performScan)
    private val guardCoordinator = GuardCoordinator(
        ownPackage, launcherPackages, initialRules, clock, scheduler, windowSource, actionSink, logger,
    )
    private val dispatcher = ActionDispatcher(
        clock = clock,
        scheduler = scheduler,
        actionSink = actionSink,
        logger = logger,
        rescanCallback = scans::rescan,
        onAutomationAction = {
            lastAutomationActionMs = clock.nowMs()
            scans.cancelSplash()
        },
        onAdCloseAttempt = { guardCoordinator.onAdCloseAttempt(rules, clock.nowMs()) },
    )
    private var rules: RuleSet = initialRules
    private var pausedUntilTargetWindow: Boolean = false
    private var lastContentScanMs: Long = 0L
    private var lastAutomationActionMs: Long = Long.MIN_VALUE
    private var lastTargetStateMs: Long = 0L
    private var lastUserInteractionMs: Long = 0L
    private var lastRewardIntentClickMs: Long = 0L
    private var promoSuppressUntilMs: Long = 0L
    private var rewardUserInitiatedSession: Boolean = false
    private var rewardWindowFirstSeenMs: Long = 0L
    private var lastRewardWindowEventMs: Long = 0L
    private val activityClassByWindowId = HashMap<Int, String>()
    fun updateRules(newRules: RuleSet) {
        rules = newRules
        scans.reset()
        pausedUntilTargetWindow = false
        rewardUserInitiatedSession = false
        dispatcher.reset()
        guardCoordinator.onRulesChanged(newRules)
        performScan()
    }
    fun onServiceEvent(
        kind: EventKind,
        packageName: String?,
        className: String?,
        windowId: Int,
        sourceViewId: String?,
        sourceCenterX: Int = -1,
        sourceCenterY: Int = -1,
    ) {
        val now = clock.nowMs()
        val pkg = packageName ?: return
        if (pausedUntilTargetWindow) {
            if (kind != EventKind.WINDOW_STATE || pkg !in rules.enabledPackages) return
            pausedUntilTargetWindow = false
        }
        if (kind == EventKind.VIEW_CLICKED) {
            scans.cancelSplash()
            if (pkg !in rules.enabledPackages) {
                if (pkg != ownPackage) guardCoordinator.onUserNavigatedOutside(rules)
                return
            }
            onViewClicked(pkg, sourceViewId, sourceCenterX, sourceCenterY, now)
            return
        }
        if (pkg in rules.enabledPackages) {
            if (kind == EventKind.WINDOW_STATE) {
                if (!isTargetForegroundNow()) return
                lastTargetStateMs = now
                onTargetWindowState(className, windowId, now)
                scans.onTargetWindow(windowId, className, rules.splash.enabled && !rewardUserInitiatedSession)
                performScan()
            } else {
                val throttle = if (lastTargetStateMs > 0L && now - lastTargetStateMs < 20_000L) 60L else 200L
                if (now - lastContentScanMs >= throttle) {
                    lastContentScanMs = now
                    performScan()
                }
            }
        } else {
            if (kind == EventKind.WINDOW_STATE) scans.cancelSplash()
            if (pkg == "com.android.systemui" && className != null && isRecentsClass(className)) {
                guardCoordinator.onUserNavigatedOutside(rules)
                return
            }
            if ((kind == EventKind.WINDOW_STATE || kind == EventKind.WINDOWS_CHANGED) && !rewardUserInitiatedSession) {
                guardCoordinator.onExternalWindowEvent(rules, pkg, className, now)
            }
        }
    }
    fun onInterrupt() {
        scans.reset()
        pausedUntilTargetWindow = true
        dispatcher.reset()
        guardCoordinator.onInterrupt()
    }
    private fun onTargetWindowState(className: String?, windowId: Int, now: Long) {
        guardCoordinator.onTargetWindow(rules, now)
        if (!className.isNullOrBlank()) {
            if (isActivityLikeClass(className)) activityClassByWindowId[windowId] = className
            when {
                isRewardClass(className) -> {
                    lastRewardWindowEventMs = now
                    if (rewardWindowFirstSeenMs == 0L) rewardWindowFirstSeenMs = now
                    if (!rewardUserInitiatedSession &&
                        lastRewardIntentClickMs > 0L &&
                        now - lastRewardIntentClickMs in 0..6_000L
                    ) {
                        rewardUserInitiatedSession = true
                    }
                }
                isActivityLikeClass(className) -> {
                    rewardWindowFirstSeenMs = 0L
                    if (rules.rewardExit.homeActivitySuffixes.any { className.endsWith(it, ignoreCase = true) }) {
                        rewardUserInitiatedSession = false
                    }
                }
            }
        }
        if (rewardUserInitiatedSession) guardCoordinator.pauseForUserIntent()
    }
    private fun onViewClicked(pkg: String, viewId: String?, cx: Int, cy: Int, now: Long) {
        if (pkg !in rules.enabledPackages) return
        if (now - lastAutomationActionMs in 0..350L) return
        lastUserInteractionMs = now
        guardCoordinator.onUserClickInTarget(rules, now)
        val screen = screenSize()
        val idLower = viewId?.lowercase().orEmpty()
        val isRewardTrigger = viewId in rules.rewardExit.intentTriggerViewIds ||
            rules.rewardExit.intentTriggerViewIdKeywords.any { idLower.contains(it) } ||
            (cx > screen.width * 0.78 && cy in 0..(screen.height * 0.16).toInt())
        if (isRewardTrigger) lastRewardIntentClickMs = now
        when (viewId) {
            "com.heytap.music:id/btnChangeAuto" ->
                promoSuppressUntilMs = now + rules.promoModal.userToggleSuppressMs
            "com.heytap.music:id/btnShowAd",
            "com.heytap.music:id/btnActivateVip",
            "com.heytap.music:id/btnFreeListening",
            -> promoSuppressUntilMs = now + rules.promoModal.userActionSuppressMs
        }
    }
    private fun performScan(splashWindowId: Int? = null) {
        val now = clock.nowMs()
        val windows = try {
            windowSource.scanTargetWindows(rules.enabledPackages, now)
        } catch (t: Throwable) {
            logger.log("SCAN_ERROR ${t.javaClass.simpleName}")
            emptyList()
        }

        if (activityClassByWindowId.size > 32) {
            val liveIds = windows.map { it.windowId }.toSet()
            activityClassByWindowId.keys.retainAll(liveIds)
        }
        val annotated = windows.map { w ->
            w.copy(activityClass = w.activityClass ?: activityClassByWindowId[w.windowId])
        }
        val candidates = if (splashWindowId == null) annotated else annotated.filter {
            it.windowId == splashWindowId && it.isActive && SplashCountdown.isSplashActivity(it.activityClass)
        }
        if (splashWindowId != null && candidates.isEmpty()) {
            if (annotated.isNotEmpty()) scans.cancelSplash()
            return
        }
        val hasRewardWindow = annotated.any { isRewardClass(it.activityClass.orEmpty()) }
        if (!hasRewardWindow && rewardWindowFirstSeenMs > 0L && now - lastRewardWindowEventMs > 2_000L) {
            rewardWindowFirstSeenMs = 0L
        }

        val matches = adDetector.detectAll(
            windows = candidates,
            rules = rules,
            screen = screenSize(),
            nowMs = now,
            rewardWindowFirstSeenMs = rewardWindowFirstSeenMs,
            lastUserInteractionMs = lastUserInteractionMs,
            promoSuppressUntilMs = promoSuppressUntilMs,
            rewardUserInitiatedSession = rewardUserInitiatedSession,
        )
        dispatcher.onScanResult(adDetector.bestOf(matches), matches.map { it.signature }.toSet(), now)
    }

    private fun isTargetForegroundNow(): Boolean = try {
        val fg = windowSource.currentForeground()?.packageName
        fg == null || fg in rules.enabledPackages
    } catch (t: Throwable) {
        true
    }

    private fun isRewardClass(cls: String): Boolean =
        rules.rewardExit.classKeywords.any { cls.contains(it, ignoreCase = true) }

    private fun isActivityLikeClass(cls: String): Boolean =
        cls.isNotBlank() &&
            !cls.startsWith("android.widget.") &&
            !cls.startsWith("android.view.") &&
            !cls.contains("Dialog", ignoreCase = true) &&
            !cls.endsWith("FrameLayout") &&
            !cls.endsWith("LinearLayout") &&
            !cls.endsWith("ViewGroup")

    private fun isRecentsClass(cls: String): Boolean =
        cls.contains("Recents", ignoreCase = true) || cls.contains("Overview", ignoreCase = true)
}
