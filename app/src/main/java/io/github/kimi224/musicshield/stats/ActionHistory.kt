package io.github.kimi224.musicshield.stats

/**
 * Pure-JVM in-memory ring buffer of session action records (no screen text, never persisted).
 * UI observes [version] while resumed; metrics are also emitted via ShieldLogger for ADB checks.
 */
object ActionHistory {
    data class Entry(val timestampMs: Long, val label: String, val detail: String)

    private const val MAX_ENTRIES = 40
    private val lock = Any()
    private val entries = ArrayList<Entry>()

    @Volatile var version: Long = 0L
        private set
    @Volatile var closedCount: Int = 0
        private set
    @Volatile var lastDismissMs: Long = -1L
        private set

    fun recordAction(label: String, detail: String) {
        add(Entry(System.currentTimeMillis(), label, detail))
    }

    fun recordVerifiedDismiss(label: String, dismissMs: Long) {
        synchronized(lock) {
            closedCount++
            lastDismissMs = dismissMs
        }
        add(Entry(System.currentTimeMillis(), label, "已关闭，出现至消失 ${dismissMs}ms"))
    }

    fun snapshot(): List<Entry> = synchronized(lock) { entries.toList() }

    fun clear() = synchronized(lock) {
        entries.clear()
        closedCount = 0
        lastDismissMs = -1L
        version++
    }

    private fun add(entry: Entry) {
        synchronized(lock) {
            entries.add(0, entry)
            while (entries.size > MAX_ENTRIES) entries.removeAt(entries.lastIndex)
            version++
        }
    }
}
