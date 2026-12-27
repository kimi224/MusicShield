package io.github.kimi224.musicshield.service

import android.os.Handler
import io.github.kimi224.musicshield.engine.TaskScheduler

class HandlerTaskScheduler(private val handler: Handler) : TaskScheduler {
    override fun schedule(delayMs: Long, task: () -> Unit) {
        handler.postDelayed({ task() }, delayMs.coerceAtLeast(0L))
    }
}
