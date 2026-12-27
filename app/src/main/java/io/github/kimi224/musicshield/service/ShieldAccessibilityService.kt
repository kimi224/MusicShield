package io.github.kimi224.musicshield.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import io.github.kimi224.musicshield.config.UserPreferences
import io.github.kimi224.musicshield.engine.Clock
import io.github.kimi224.musicshield.engine.EngineCoordinator
import io.github.kimi224.musicshield.engine.EventKind
import io.github.kimi224.musicshield.engine.ShieldLogger

class ShieldAccessibilityService : AccessibilityService() {

    private var workerThread: HandlerThread? = null
    private var workerHandler: Handler? = null
    private var coordinator: EngineCoordinator? = null
    private var userPreferences: UserPreferences? = null
    private var prefListener: SharedPreferences.OnSharedPreferenceChangeListener? = null
    private var cleanedUp: Boolean = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        cleanedUp = false

        configureRuntimeInfo()

        val thread = HandlerThread("MusicShieldWorker", Process.THREAD_PRIORITY_MORE_FAVORABLE).apply { start() }
        val handler = Handler(thread.looper)
        workerThread = thread
        workerHandler = handler

        val prefs = UserPreferences(this)
        userPreferences = prefs
        val screenBounds = ScreenBoundsProvider(this)

        coordinator = EngineCoordinator(
            ownPackage = packageName,
            launcherPackages = resolveLauncherPackages(),
            clock = Clock { SystemClock.uptimeMillis() },
            scheduler = HandlerTaskScheduler(handler),
            windowSource = WindowScanner(this),
            actionSink = AndroidActionSink(this, screenBounds),
            screenSize = { screenBounds.current() },
            logger = ShieldLogger { line -> Log.i(TAG, line) },
            initialRules = prefs.loadRules(),
        )

        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            handler.post { coordinator?.updateRules(prefs.loadRules()) }
        }
        prefListener = listener
        prefs.registerListener(listener)

        running = true
        Log.i(TAG, "METRIC service_connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !running) return
        try {
            val kind = when (event.eventType) {
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> EventKind.WINDOW_STATE
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> EventKind.WINDOW_CONTENT
                AccessibilityEvent.TYPE_WINDOWS_CHANGED -> EventKind.WINDOWS_CHANGED
                AccessibilityEvent.TYPE_VIEW_CLICKED -> EventKind.VIEW_CLICKED
                else -> return
            }
            val pkg = event.packageName?.toString()
            val cls = if (kind == EventKind.WINDOW_STATE) event.className?.toString() else null
            val windowId = event.windowId

            var viewId: String? = null
            var centerX = -1
            var centerY = -1
            if (kind == EventKind.VIEW_CLICKED) {
                val bounds = extractSourcePrimitives(event) ?: return
                viewId = bounds.first
                centerX = bounds.second
                centerY = bounds.third
            }

            // Only primitives cross threads; AccessibilityEvent/Node are never posted.
            workerHandler?.post {
                coordinator?.onServiceEvent(kind, pkg, cls, windowId, viewId, centerX, centerY)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "event dropped: ${t.javaClass.simpleName}")
        }
    }

    @Suppress("DEPRECATION")
    private fun extractSourcePrimitives(event: AccessibilityEvent): Triple<String?, Int, Int>? {
        val source = try { event.source } catch (t: Throwable) { null } ?: return null
        try {
            val id = source.viewIdResourceName
            val r = Rect()
            source.getBoundsInScreen(r)
            val cx = if (r.width() > 0) (r.left + r.right) / 2 else -1
            val cy = if (r.height() > 0) (r.top + r.bottom) / 2 else -1
            return Triple(id, cx, cy)
        } catch (t: Throwable) {
            return null
        } finally {
            try { source.recycle() } catch (t: Throwable) { }
        }
    }

    override fun onInterrupt() {
        workerHandler?.post { coordinator?.onInterrupt() }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        cleanup()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }

    private fun cleanup() {
        if (cleanedUp) return
        cleanedUp = true
        running = false
        prefListener?.let { listener -> userPreferences?.unregisterListener(listener) }
        prefListener = null
        userPreferences = null
        coordinator = null
        workerHandler?.removeCallbacksAndMessages(null)
        workerThread?.quitSafely()
        workerHandler = null
        workerThread = null
    }

    private fun configureRuntimeInfo() {
        try {
            val info = serviceInfo ?: return
            info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
                AccessibilityEvent.TYPE_WINDOWS_CHANGED or
                AccessibilityEvent.TYPE_VIEW_CLICKED
            info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            info.flags = info.flags or AccessibilityServiceInfo.DEFAULT or
                AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            info.notificationTimeout = 0L
            setServiceInfo(info)
        } catch (t: Throwable) {
            Log.w(TAG, "setServiceInfo fallback: ${t.javaClass.simpleName}")
        }
    }

    private fun resolveLauncherPackages(): Set<String> {
        val result = mutableSetOf("com.android.launcher", "com.coloros.launcher")
        try {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val infos = packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            for (info in infos) {
                info.activityInfo?.packageName?.let { result.add(it) }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "launcher query fallback used")
        }
        return result
    }

    companion object {
        private const val TAG = "MusicShieldMetric"

        @Volatile
        private var running: Boolean = false

        @JvmStatic
        fun isServiceInstanceConnected(): Boolean = running
    }
}
