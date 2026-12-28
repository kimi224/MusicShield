package io.github.kimi224.musicshield.ui

data class HistoryRowUi(
    val timeText: String,
    val label: String,
    val value: String,
    val verified: Boolean,
    val accessibilityText: String
)

object HistoryFormatter {
    private val verifiedMsPattern = Regex("""出现至消失\s*(\d+)\s*ms""")

    fun toRow(timestampText: String, label: String, detail: String): HistoryRowUi {
        val match = verifiedMsPattern.find(detail)
        val verified = match != null
        val value = when {
            match != null -> "${match.groupValues[1]}ms"
            detail.contains("BACK=false") || detail.contains("返回指令未生效") -> "未生效"
            detail.contains("BACK=true") || detail.contains("已执行返回") -> "BACK"
            detail.contains("已拉回") -> "拉回"
            detail.contains("手势") -> "手势"
            else -> if (detail.length <= 6) detail else detail.take(6)
        }
        val a11y = "$timestampText · $label\n$detail"
        return HistoryRowUi(timestampText, label, value, verified, a11y)
    }
}
