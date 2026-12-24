// [INPUT]: 依赖 BoostSettings（仅读取 percent）
// [OUTPUT]: 提供 ToggleTarget（Enable(percent) / Disable）与 TileToggle.resolve 纯函数：进程内 enabled 决定开关方向，持久化 percent 决定开启目标
// [POS]: core 切换目标规则唯一事实源。磁贴与透明跳板经它推导目标态；进程内 enabled 为唯一依据，持久化 enabled 不参与判断。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.core

sealed interface ToggleTarget {
    data class Enable(val percent: Int) : ToggleTarget

    data object Disable : ToggleTarget
}

object TileToggle {
    fun resolve(enabled: Boolean, persisted: BoostSettings): ToggleTarget = if (enabled) {
        ToggleTarget.Disable
    } else {
        ToggleTarget.Enable(persisted.percent)
    }
}
