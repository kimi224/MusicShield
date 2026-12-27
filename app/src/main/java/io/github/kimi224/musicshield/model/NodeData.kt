package io.github.kimi224.musicshield.model

/**
 * Pure-JVM snapshot of one accessibility node (flat pre-order list, linked via parentIndex).
 * Text fields live only in memory during a scan and are never persisted or logged.
 */
data class NodeData(
    val index: Int,
    val parentIndex: Int,
    val viewId: String?,
    val text: String?,
    val contentDescription: String?,
    val className: String?,
    val clickable: Boolean,
    val enabled: Boolean,
    val visible: Boolean,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val width: Int get() = (right - left).coerceAtLeast(0)
    val height: Int get() = (bottom - top).coerceAtLeast(0)
    val area: Long get() = width.toLong() * height.toLong()
    val centerX: Int get() = (left + right) / 2
    val centerY: Int get() = (top + bottom) / 2

    fun shortViewId(): String? = viewId?.substringAfterLast('/')

    fun hasAnyText(keywords: List<String>): Boolean {
        if (keywords.isEmpty()) return false
        val t = text.orEmpty()
        val d = contentDescription.orEmpty()
        return keywords.any { it.isNotEmpty() && (t.contains(it) || d.contains(it)) }
    }
}
