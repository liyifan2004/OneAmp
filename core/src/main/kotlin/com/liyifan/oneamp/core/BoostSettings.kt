// [INPUT]: 无外部依赖
// [OUTPUT]: 提供 BoostSettings 数据类（enabled 开关与 percent 百分比，默认关闭 200%）
// [POS]: core 领域模型。持久化由 BoostSettingsCodec 负责，UI 由 BoostUiState 映射它。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.core

data class BoostSettings(
    val enabled: Boolean = false,
    val percent: Int = 200,
)
