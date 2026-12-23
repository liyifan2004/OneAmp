// [INPUT]: 依赖 TileService/Tile、:core 的 TileEffectState/TilePresentation、BoostState/EffectStatus 与 BoostCommands
// [OUTPUT]: 提供 BoostTileService：onStartListening 与 onClick 后均从 BoostState.current() 现算并通过 TilePresentation 同步磁贴；开启走 setEnabled(true)，停用走 disableViaService（DISABLE 动作）
// [POS]: app 控制中心磁贴入口（04-快捷设置磁贴规格 T1/T2）。不持有第二份状态，展示文案统一由 :core 的 TilePresentation 决定。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.tile

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.liyifan.oneamp.core.TileEffectState
import com.liyifan.oneamp.core.TilePresentation
import com.liyifan.oneamp.service.BoostCommands
import com.liyifan.oneamp.state.BoostState
import com.liyifan.oneamp.state.EffectStatus

class BoostTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        if (BoostState.current().enabled) {
            BoostCommands.disableViaService(this)
        } else {
            BoostCommands.setEnabled(this, enabled = true)
        }
        syncTile()
    }

    private fun syncTile() {
        val state = BoostState.current()
        val presentation = TilePresentation.of(state.status.toTileEffectState(), state.percent)
        val tile = qsTile ?: return
        tile.label = presentation.label
        tile.subtitle = presentation.subtitle
        tile.state = if (presentation.active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }

    private fun EffectStatus.toTileEffectState(): TileEffectState = when (this) {
        EffectStatus.RUNNING -> TileEffectState.RUNNING
        EffectStatus.ERROR -> TileEffectState.ERROR
        EffectStatus.IDLE -> TileEffectState.OFF
    }
}
