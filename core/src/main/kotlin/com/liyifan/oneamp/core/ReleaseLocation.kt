// [INPUT]: 无外部依赖（仅 Kotlin 标准库；不使用 java.net，保持 :core 零网络边界）
// [OUTPUT]: 提供 ReleaseLocation.tagFromLocation：从 Location 的 /releases/tag/<tag> 段解析 tag，去 query/fragment，支持绝对 URL 与相对路径并做百分号解码
// [POS]: core 发布位置解析唯一事实源。HttpUpdateChecker 读取 302 Location 后只经由它取 tag；解析失败返回 null。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.core

import java.io.ByteArrayOutputStream

object ReleaseLocation {
    private const val TAG_MARKER = "/releases/tag/"
    private const val HEX_BASE = 16
    private const val HEX_RADIX = 10
    private const val OFFSET_HIGH = 1
    private const val OFFSET_LOW = 2
    private const val ESCAPE_LENGTH = 3

    fun tagFromLocation(location: String?): String? {
        if (location.isNullOrBlank()) {
            return null
        }
        val withoutQuery = location.substringBefore('#').substringBefore('?')
        val markerIndex = withoutQuery.indexOf(TAG_MARKER)
        if (markerIndex < 0) {
            return null
        }
        val rawTag = withoutQuery.substring(markerIndex + TAG_MARKER.length).substringBefore('/')
        if (rawTag.isEmpty()) {
            return null
        }
        val decoded = percentDecode(rawTag)
        return decoded.ifEmpty { null }
    }

    private fun percentDecode(input: String): String {
        if ('%' !in input) {
            return input
        }
        val output = ByteArrayOutputStream()
        var index = 0
        while (index < input.length) {
            val character = input[index]
            if (character == '%' && index + OFFSET_LOW < input.length) {
                val high = hexValue(input[index + OFFSET_HIGH])
                val low = hexValue(input[index + OFFSET_LOW])
                if (high >= 0 && low >= 0) {
                    output.write(high * HEX_BASE + low)
                    index += ESCAPE_LENGTH
                    continue
                }
            }
            output.write(character.toString().toByteArray(Charsets.UTF_8))
            index += 1
        }
        return output.toString(Charsets.UTF_8.name())
    }

    private fun hexValue(character: Char): Int = when (character) {
        in '0'..'9' -> character - '0'
        in 'a'..'f' -> character - 'a' + HEX_RADIX
        in 'A'..'F' -> character - 'A' + HEX_RADIX
        else -> -1
    }
}
