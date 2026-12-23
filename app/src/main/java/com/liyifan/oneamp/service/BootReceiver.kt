// [INPUT]: 依赖 BroadcastReceiver、Intent 的 BOOT_COMPLETED 与 MY_PACKAGE_REPLACED 动作、SettingsStore 与 BoostService
// [OUTPUT]: 提供 BootReceiver：收到开机完成或应用更新广播且持久化 enabled=true 时启动 BoostService 恢复放大（R6）
// [POS]: app 系统广播入口。只处理两类恢复广播；是否恢复由持久化设置决定，不直接触碰效果器。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.liyifan.oneamp.data.SettingsStore

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in RESTORE_ACTIONS) {
            return
        }
        if (!SettingsStore(context).load().enabled) {
            return
        }
        BoostService.start(context)
    }

    companion object {
        val RESTORE_ACTIONS: Set<String> = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
        )
    }
}
