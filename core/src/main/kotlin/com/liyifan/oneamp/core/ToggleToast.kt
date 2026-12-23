// [INPUT]: 依赖 ToggleTarget
// [OUTPUT]: 提供 ToastMessage 枚举（ENABLED / DISABLED / UNSUPPORTED）与 ToggleToast 文案种类映射
// [POS]: core 切换反馈纯规则。app 的 BoostToast 只把 ToastMessage 映射到 strings.xml 文案，不自行判定该弹哪条。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.core

enum class ToastMessage { ENABLED, DISABLED, UNSUPPORTED }

object ToggleToast {
    fun forTarget(target: ToggleTarget): ToastMessage = when (target) {
        is ToggleTarget.Enable -> ToastMessage.ENABLED
        ToggleTarget.Disable -> ToastMessage.DISABLED
    }

    fun onFailure(): ToastMessage = ToastMessage.UNSUPPORTED
}
