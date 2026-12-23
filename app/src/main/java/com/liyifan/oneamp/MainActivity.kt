// [INPUT]: 依赖 ComponentActivity、ActivityResultContracts.RequestPermission、Compose 的 setContent/collectAsState、OneAmpTheme、MainScreen、BoostState、BoostCommands、BoostUiState 与 Android 权限 API
// [OUTPUT]: 提供 MainActivity：收集 BoostState 渲染 MainScreen，接线滑杆预览/落点与开关回调，首次开启前请求 POST_NOTIFICATIONS（R8，被拒仍开启），恢复时刷新输出设备名
// [POS]: app 入口 Activity。不直接持有效果器；所有状态变更经 BoostCommands 交给持久化与 BoostService。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import com.liyifan.oneamp.service.BoostCommands
import com.liyifan.oneamp.state.BoostState
import com.liyifan.oneamp.ui.MainScreen
import com.liyifan.oneamp.ui.theme.OneAmpTheme

class MainActivity : ComponentActivity() {
    private var pendingEnable = false

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { _ ->
        if (pendingEnable) {
            pendingEnable = false
            BoostCommands.setEnabled(this, enabled = true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        BoostCommands.syncState(this)
        setContent {
            OneAmpTheme {
                val state by BoostState.state.collectAsState()
                MainScreen(
                    state = state,
                    onPercentChange = BoostCommands::previewPercent,
                    onPercentChangeFinished = {
                        BoostCommands.commitPercent(this, BoostState.current().percent)
                    },
                    onEnabledChange = ::onToggleEnabled,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        BoostCommands.refreshOutputDevice(this)
    }

    private fun onToggleEnabled(enabled: Boolean) {
        if (enabled && needsNotificationPermission()) {
            pendingEnable = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        BoostCommands.setEnabled(this, enabled)
    }

    private fun needsNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return false
        }
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) != PackageManager.PERMISSION_GRANTED
    }
}
