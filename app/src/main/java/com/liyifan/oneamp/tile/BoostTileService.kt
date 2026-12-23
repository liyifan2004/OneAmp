// [INPUT]: 依赖 TileService/Tile/PendingIntent、Build、Log、SettingsStore、:core 的 TileEffectState/TilePresentation/TileToggle/ToggleTarget/ToggleToast、BoostState/EffectStatus、BoostCommands、BoostToast 与 BoostToggleActivity
// [OUTPUT]: 提供 BoostTileService：onStartListening 从 BoostState 现算同步；onClick 读 SettingsStore 真值经 TileToggle.resolve 推导目标态，立即乐观更新磁贴，再直接下发命令，后台启动被拒时以 startActivityAndCollapse 拉起 BoostToggleActivity，失败回滚并弹不支持 Toast
// [POS]: app 控制中心磁贴入口（04 T1/T2，05 B/C）。不持有第二份状态，展示文案统一由 :core 的 TilePresentation 决定。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.tile

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log
import com.liyifan.oneamp.BoostToggleActivity
import com.liyifan.oneamp.core.TileEffectState
import com.liyifan.oneamp.core.TilePresentation
import com.liyifan.oneamp.core.TileToggle
import com.liyifan.oneamp.core.ToggleTarget
import com.liyifan.oneamp.core.ToggleToast
import com.liyifan.oneamp.data.SettingsStore
import com.liyifan.oneamp.service.BoostCommands
import com.liyifan.oneamp.service.BoostToast
import com.liyifan.oneamp.state.BoostState
import com.liyifan.oneamp.state.EffectStatus

class BoostTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    @Suppress("TooGenericExceptionCaught")
    override fun onClick() {
        super.onClick()
        // B3：读持久化真值（进程刚建也能读到），不依赖内存 BoostState。
        val persisted = SettingsStore(this).load()
        val target = TileToggle.resolve(persisted)
        // B1：先乐观更新为目标态，不等服务回调。
        renderTile(TilePresentation.forTarget(target))
        try {
            execute(target)
        } catch (error: IllegalStateException) {
            // C1/C3：Android 12+ 后台启动服务被拒（含 ForegroundServiceStartNotAllowedException）时改走透明跳板。
            Log.w(TAG, "后台直接切换被拒，改走透明跳板", error)
            if (!launchToggleActivity()) {
                rollbackToPersisted()
                BoostToast.show(this, ToggleToast.onFailure())
            }
        } catch (error: RuntimeException) {
            // B4：其他异常回滚磁贴到实际状态并提示不支持。
            Log.w(TAG, "磁贴切换失败", error)
            rollbackToPersisted()
            BoostToast.show(this, ToggleToast.onFailure())
        }
    }

    private fun execute(target: ToggleTarget) {
        when (target) {
            is ToggleTarget.Enable -> BoostCommands.setEnabled(this, enabled = true)
            ToggleTarget.Disable -> BoostCommands.disableViaService(this)
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private fun launchToggleActivity(): Boolean = try {
        val intent = Intent(this, BoostToggleActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                REQUEST_TOGGLE_ACTIVITY,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
        true
    } catch (error: RuntimeException) {
        Log.w(TAG, "拉起透明跳板失败", error)
        false
    }

    private fun rollbackToPersisted() {
        val persisted = SettingsStore(this).load()
        val state = if (persisted.enabled) TileEffectState.RUNNING else TileEffectState.OFF
        renderTile(TilePresentation.of(state, persisted.percent))
    }

    private fun syncTile() {
        val state = BoostState.current()
        val presentation = TilePresentation.of(state.status.toTileEffectState(), state.percent)
        renderTile(presentation)
    }

    private fun renderTile(presentation: TilePresentation) {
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

    private companion object {
        const val REQUEST_TOGGLE_ACTIVITY = 0
        const val TAG = "BoostTileService"
    }
}
