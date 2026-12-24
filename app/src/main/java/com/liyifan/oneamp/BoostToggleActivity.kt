// [INPUT]: 依赖 ComponentActivity、Context、SettingsStore、:core 的 GainPolicy/TileToggle/ToggleTarget/ToggleToast、BoostCommands、BoostToast、BoostState/EffectStatus 与 TileRefresh
// [OUTPUT]: 提供无界面透明跳板 BoostToggleActivity：onCreate 以 BoostState.enabled 与持久化 percent 经 TileToggle.resolve 推导目标并执行（开走后端服务、关走 DISABLE 动作），失败回滚 BoostState（enabled=false、IDLE、基线 effectiveMb）并请求磁贴刷新后再弹不支持 Toast，不绘制 UI 直接 finish
// [POS]: 磁贴冷启动跳板（05-C2/C4，§I.2 第 1/6 条）。Android 12+ 磁贴后台无法启动前台服务时由 BoostTileService 以 startActivityAndCollapse 拉起；与磁贴共用 TileToggle 与 BoostCommands。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp

import android.content.Context
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import com.liyifan.oneamp.core.GainPolicy
import com.liyifan.oneamp.core.TileToggle
import com.liyifan.oneamp.core.ToggleTarget
import com.liyifan.oneamp.core.ToggleToast
import com.liyifan.oneamp.data.SettingsStore
import com.liyifan.oneamp.service.BoostCommands
import com.liyifan.oneamp.service.BoostToast
import com.liyifan.oneamp.state.BoostState
import com.liyifan.oneamp.state.EffectStatus
import com.liyifan.oneamp.tile.TileRefresh

class BoostToggleActivity : ComponentActivity() {
    @Suppress("TooGenericExceptionCaught")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val target = TileToggle.resolve(BoostState.current().enabled, SettingsStore(this).load())
        try {
            when (target) {
                is ToggleTarget.Enable -> BoostCommands.setEnabled(this, enabled = true)
                ToggleTarget.Disable -> BoostCommands.disableViaService(this)
            }
        } catch (error: RuntimeException) {
            Log.w(TAG, "透明跳板切换失败", error)
            rollbackState(this)
            BoostToast.show(this, ToggleToast.onFailure())
        }
        finish()
    }

    internal companion object {
        const val TAG = "BoostToggleActivity"

        // §I.2 第 6 条：失败后先把 BoostState 回滚到关闭基线并触发磁贴刷新，再弹失败 Toast。
        fun rollbackState(context: Context) {
            BoostState.update {
                it.copy(
                    enabled = false,
                    status = EffectStatus.IDLE,
                    effectiveMb = GainPolicy.mbFromPercent(it.percent),
                )
            }
            TileRefresh.requestListeningStateSilently(context)
        }
    }
}
