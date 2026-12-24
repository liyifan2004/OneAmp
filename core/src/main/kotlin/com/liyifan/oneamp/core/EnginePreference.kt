// [INPUT]: 无外部依赖
// [OUTPUT]: 提供 EnginePreference 枚举（AUTO / DYNAMICS_PROCESSING / EQUALIZER / LOUDNESS_ENHANCER）、next 循环切换与 parse 解析回退
// [POS]: core 引擎偏好规则唯一事实源。app 的 SettingsStore 持久化 name，EffectController 据此调整探测顺序。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.core

enum class EnginePreference {
    AUTO,
    DYNAMICS_PROCESSING,
    EQUALIZER,
    LOUDNESS_ENHANCER,
    ;

    fun next(): EnginePreference = entries[(ordinal + 1) % entries.size]

    companion object {
        fun parse(raw: String?): EnginePreference = entries.firstOrNull { it.name == raw } ?: AUTO
    }
}
