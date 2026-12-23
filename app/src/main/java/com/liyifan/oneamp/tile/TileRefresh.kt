// [INPUT]: 依赖 Context、ComponentName、TileService、Log、BoostState 与 BoostTileService
// [OUTPUT]: 提供 TileRefresh：install 在 BoostState.onChanged 上挂载磁贴刷新；requestListeningStateSilently 静默请求系统回调 onStartListening
// [POS]: app 磁贴刷新唯一挂点（T3）。OneAmpApplication 安装一次；任何状态变化都经此触发，失败只记日志不抛。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.tile

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService
import android.util.Log
import com.liyifan.oneamp.state.BoostState

object TileRefresh {
    private const val TAG = "TileRefresh"

    fun install(context: Context) {
        val appContext = context.applicationContext
        BoostState.onChanged = {
            requestListeningStateSilently(appContext)
        }
    }

    @Suppress("TooGenericExceptionCaught")
    fun requestListeningStateSilently(context: Context) {
        try {
            val component = ComponentName(context, BoostTileService::class.java)
            TileService.requestListeningState(context, component)
        } catch (error: Exception) {
            Log.w(TAG, "请求磁贴刷新失败", error)
        }
    }
}
