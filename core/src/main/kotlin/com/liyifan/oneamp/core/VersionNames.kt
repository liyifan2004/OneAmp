// [INPUT]: 无外部依赖（仅 Kotlin 标准库）
// [OUTPUT]: 提供 VersionNames：normalize 去 v/V 前缀与 -/+ 后缀；compare 按 3 段数字逐位比较，任一解析失败返回 0
// [POS]: core 版本比较唯一事实源。UpdateManager 判定是否有新版本时只调用它；无状态、无 Android 依赖。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.core

object VersionNames {
    private const val SEGMENT_COUNT = 3

    fun normalize(tag: String): String {
        val trimmed = tag.trim()
        val withoutPrefix = if (trimmed.startsWith("v") || trimmed.startsWith("V")) {
            trimmed.substring(1)
        } else {
            trimmed
        }
        val suffixIndex = withoutPrefix.indexOfFirst { character -> character == '-' || character == '+' }
        return if (suffixIndex >= 0) withoutPrefix.substring(0, suffixIndex) else withoutPrefix
    }

    fun compare(a: String?, b: String?): Int {
        val left = parse(a) ?: return 0
        val right = parse(b) ?: return 0
        for (index in 0 until SEGMENT_COUNT) {
            val difference = left[index].compareTo(right[index])
            if (difference != 0) {
                return difference
            }
        }
        return 0
    }

    private fun parse(value: String?): List<Int>? {
        if (value.isNullOrBlank()) {
            return null
        }
        val parts = normalize(value).split('.')
        if (parts.size != SEGMENT_COUNT) {
            return null
        }
        return parts.map { part ->
            if (part.isEmpty() || !part.all { character -> character.isDigit() }) {
                return null
            }
            part.toIntOrNull() ?: return null
        }
    }
}
