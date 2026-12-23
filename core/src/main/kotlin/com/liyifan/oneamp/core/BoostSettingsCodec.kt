// [INPUT]: 依赖 BoostSettings 与 GainPolicy 的 clampPercent
// [OUTPUT]: 提供 BoostSettingsCodec：encode 输出固定文本 enabled=<bool>;percent=<int>，decode 解析文本并将缺失、非法输入回退默认值、越界 percent 夹取
// [POS]: core 持久化编码器。SettingsStore 只存它产出的字符串，不解释内部结构。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.core

object BoostSettingsCodec {
    private const val KEY_ENABLED = "enabled"
    private const val KEY_PERCENT = "percent"
    private val EXPECTED_KEYS = setOf(KEY_ENABLED, KEY_PERCENT)

    fun encode(settings: BoostSettings): String = "$KEY_ENABLED=${settings.enabled};$KEY_PERCENT=${settings.percent}"

    fun decode(text: String?): BoostSettings {
        val pairs = parsePairs(text) ?: return BoostSettings()
        val enabled = when (pairs[KEY_ENABLED]) {
            "true" -> true
            "false" -> false
            else -> return BoostSettings()
        }
        val percent = pairs[KEY_PERCENT]?.toIntOrNull() ?: return BoostSettings()
        val normalized = if (percent in GainPolicy.MIN_PERCENT..GainPolicy.MAX_PERCENT) {
            percent
        } else {
            GainPolicy.clampPercent(percent)
        }
        return BoostSettings(enabled = enabled, percent = normalized)
    }

    private fun parsePairs(text: String?): Map<String, String>? {
        if (text.isNullOrBlank()) return null
        val pairs = mutableMapOf<String, String>()
        for (entry in text.split(';')) {
            val separator = entry.indexOf('=')
            if (separator <= 0) return null
            val key = entry.substring(0, separator)
            if (pairs.containsKey(key)) return null
            pairs[key] = entry.substring(separator + 1)
        }
        return if (pairs.keys == EXPECTED_KEYS) pairs else null
    }
}
