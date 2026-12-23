// [INPUT]: 依赖 ComponentActivity、SettingsStore、:core 的 TileToggle/ToggleTarget/ToggleToast、BoostCommands 与 BoostToast
// [OUTPUT]: 提供无界面透明跳板 BoostToggleActivity：onCreate 读取持久化设置推导切换目标并执行（开走后端服务、关走 DISABLE 动作），不绘制 UI 直接 finish
// [POS]: 磁贴冷启动跳板（05-C2/C4）。Android 12+ 磁贴后台无法启动前台服务时由 BoostTileService 以 startActivityAndCollapse 拉起；与磁贴共用 TileToggle 与 BoostCommands。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import com.liyifan.oneamp.core.TileToggle
import com.liyifan.oneamp.core.ToggleTarget
import com.liyifan.oneamp.core.ToggleToast
import com.liyifan.oneamp.data.SettingsStore
import com.liyifan.oneamp.service.BoostCommands
import com.liyifan.oneamp.service.BoostToast

class BoostToggleActivity : ComponentActivity() {
    @Suppress("TooGenericExceptionCaught")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val target = TileToggle.resolve(SettingsStore(this).load())
        try {
            when (target) {
                is ToggleTarget.Enable -> BoostCommands.setEnabled(this, enabled = true)
                ToggleTarget.Disable -> BoostCommands.disableViaService(this)
            }
        } catch (error: RuntimeException) {
            Log.w(TAG, "透明跳板切换失败", error)
            BoostToast.show(this, ToggleToast.onFailure())
        }
        finish()
    }

    private companion object {
        const val TAG = "BoostToggleActivity"
    }
}
