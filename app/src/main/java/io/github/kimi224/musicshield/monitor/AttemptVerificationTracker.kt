package io.github.kimi224.musicshield.monitor

/**
 * Tracks ONLY automation-dispatched close attempts until verified disappearance or TTL expiry.
 * Single source of truth (no parallel leaked sets in callers). Pure JVM, worker-thread only.
 */
class AttemptVerificationTracker(
    private val absentGraceMs: Long = 60L,
    private val verifyTtlMs: Long = 2_500L,
) {
    data class Dismissed(val signature: String, val firstSeenToGoneMs: Long)

    private class Attempt(
        val dispatchedAtMs: Long,
        var lastSeenMs: Long,
        var absentSinceMs: Long = 0L,
        var firstSeenMs: Long = dispatchedAtMs,
    )

    private val records = LinkedHashMap<String, Attempt>()
    private val firstSeenMap = HashMap<String, Long>()

    val hasPending: Boolean get() = records.isNotEmpty()

    fun onAttemptDispatched(signature: String, nowMs: Long) {
        records[signature] = Attempt(dispatchedAtMs = nowMs, lastSeenMs = nowMs)
        firstSeenMap.putIfAbsent(signature, nowMs)
    }

    fun onScan(visibleMatchedSigs: Set<String>, nowMs: Long): List<Dismissed> {
        pruneExpired(nowMs)
        val dismissed = ArrayList<Dismissed>()
        val iterator = records.entries.iterator()
        while (iterator.hasNext()) {
            val (sig, rec) = iterator.next()
            if (sig in visibleMatchedSigs) {
                rec.lastSeenMs = nowMs
                rec.absentSinceMs = 0L
                continue
            }
            if (rec.absentSinceMs == 0L) {
                rec.absentSinceMs = nowMs
            } else if (nowMs - rec.absentSinceMs >= absentGraceMs) {
                val firstSeen = firstSeenMap[sig] ?: rec.firstSeenMs
                val estimatedGone = (rec.lastSeenMs + rec.absentSinceMs) / 2
                dismissed.add(Dismissed(sig, (estimatedGone - firstSeen).coerceAtLeast(0L)))
                iterator.remove()
                firstSeenMap.remove(sig)
            }
        }
        return dismissed
    }

    fun pruneExpired(nowMs: Long) {
        val expired = records.entries.filter { (_, rec) -> nowMs - rec.dispatchedAtMs >= verifyTtlMs }.map { it.key }
        for (sig in expired) {
            records.remove(sig)
            firstSeenMap.remove(sig)
        }
    }

    fun reset() {
        records.clear()
        firstSeenMap.clear()
    }
}
