// [INPUT]: 依赖 GainPolicy.formatPercent 格式化开启态副标题与 ToggleTarget
// [OUTPUT]: 提供 TileEffectState 枚举与 TilePresentation（label / active / subtitle 三分支映射，forTarget 给出点击后的乐观展示）
// [POS]: core 快捷设置磁贴展示规则唯一事实源。app 的 BoostTileService 只把 TilePresentation 映射到系统 Tile，不自行拼文案。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.core

enum class TileEffectState { RUNNING, ERROR, OFF }

data class TilePresentation(
    val label: String,
    val active: Boolean,
    val subtitle: String,
) {
    companion object {
        const val LABEL = "OneAmp"
        const val SUBTITLE_UNAVAILABLE = "不可用"
        const val SUBTITLE_OFF = "已关闭"

        fun of(state: TileEffectState, percent: Int): TilePresentation = when (state) {
            TileEffectState.RUNNING -> TilePresentation(LABEL, true, GainPolicy.formatPercent(percent))
            TileEffectState.ERROR -> TilePresentation(LABEL, false, SUBTITLE_UNAVAILABLE)
            TileEffectState.OFF -> TilePresentation(LABEL, false, SUBTITLE_OFF)
        }

        fun forTarget(target: ToggleTarget): TilePresentation = when (target) {
            is ToggleTarget.Enable -> of(TileEffectState.RUNNING, target.percent)
            ToggleTarget.Disable -> of(TileEffectState.OFF, 0)
        }
    }
}
