// [INPUT]: 无外部依赖（仅 Kotlin 标准库）
// [OUTPUT]: 提供 ProgressThrottle：百分比变化 ≥1% 或距上次 ≥1 秒或 force 时才放行进度更新；percentOf 把字节换算为 0..100
// [POS]: app/update 下载进度节流纯规则。UpdateManager 在下载回调里用它决定是否 emit 新进度。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.update

class ProgressThrottle(
    private val minimumPercentDelta: Int = DEFAULT_MINIMUM_PERCENT_DELTA,
    private val minimumIntervalMillis: Long = DEFAULT_MINIMUM_INTERVAL_MILLIS,
) {
    private var lastPercent = UNINITIALIZED_PERCENT
    private var lastEmitMillis = 0L

    fun shouldEmit(downloadedBytes: Long, totalBytes: Long, nowMillis: Long, force: Boolean = false): Boolean {
        val percent = percentOf(downloadedBytes, totalBytes)
        val firstEmission = lastPercent == UNINITIALIZED_PERCENT
        val timeDue = nowMillis - lastEmitMillis >= minimumIntervalMillis
        val percentDue = percent - lastPercent >= minimumPercentDelta
        val due = firstEmission || timeDue || percentDue
        if (!due && !force) {
            return false
        }
        lastPercent = percent
        lastEmitMillis = nowMillis
        return true
    }

    fun reset() {
        lastPercent = UNINITIALIZED_PERCENT
        lastEmitMillis = 0L
    }

    companion object {
        private const val DEFAULT_MINIMUM_PERCENT_DELTA = 1
        private const val DEFAULT_MINIMUM_INTERVAL_MILLIS = 1_000L
        private const val UNINITIALIZED_PERCENT = -1
        private const val PERCENT_SCALE = 100L
        private const val MAX_PERCENT = 100

        fun percentOf(downloadedBytes: Long, totalBytes: Long): Int {
            if (totalBytes <= 0L) {
                return 0
            }
            val downloaded = downloadedBytes.coerceAtLeast(0L)
            return ((downloaded * PERCENT_SCALE) / totalBytes).toInt().coerceIn(0, MAX_PERCENT)
        }
    }
}
