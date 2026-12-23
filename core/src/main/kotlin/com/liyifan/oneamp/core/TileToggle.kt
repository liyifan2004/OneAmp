// [INPUT]: 依赖 BoostSettings（enabled 与 percent）
// [OUTPUT]: 提供 ToggleTarget（Enable(percent) / Disable）与 TileToggle.resolve 纯函数，按持久化设置决定本次切换目标
// [POS]: core 切换目标规则唯一事实源。磁贴、透明跳板与开关路径统一经它推导目标态，不各自判断当前开关。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.core

sealed interface ToggleTarget {
    data class Enable(val percent: Int) : ToggleTarget

    data object Disable : ToggleTarget
}

object TileToggle {
    fun resolve(persisted: BoostSettings): ToggleTarget = if (persisted.enabled) {
        ToggleTarget.Disable
    } else {
        ToggleTarget.Enable(persisted.percent)
    }
}
