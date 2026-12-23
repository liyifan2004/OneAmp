// [INPUT]: 依赖 ComponentActivity、ActivityResultContracts.RequestPermission、Compose 的 setContent/collectAsState/mutableStateOf、OneAmpTheme、MainScreen/UpdateActions、BoostState、BoostCommands、BoostUiState、UpdateManager 与 Android 权限 API
// [OUTPUT]: 提供 MainActivity：收集 BoostState 与 UpdateManager.state 渲染 MainScreen，接线滑杆/开关与更新卡回调，首次开启前请求 POST_NOTIFICATIONS（R8，被拒仍开启），恢复时刷新输出设备名并调用 UpdateManager.onForeground
// [POS]: app 入口 Activity。不直接持有效果器；放大状态经 BoostCommands，更新状态经 UpdateManager 单例。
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.liyifan.oneamp.service.BoostCommands
import com.liyifan.oneamp.state.BoostState
import com.liyifan.oneamp.ui.MainScreen
import com.liyifan.oneamp.ui.UpdateActions
import com.liyifan.oneamp.ui.theme.OneAmpTheme
import com.liyifan.oneamp.update.UpdateManager

class MainActivity : ComponentActivity() {
    private var pendingEnable = false
    private var installPermissionGranted by mutableStateOf(true)
    private val updateManager: UpdateManager by lazy { UpdateManager.start(this) }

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
        installPermissionGranted = updateManager.canInstallUpdates()
        setContent {
            OneAmpTheme {
                val state by BoostState.state.collectAsState()
                val updateState by updateManager.state.collectAsState()
                MainScreen(
                    state = state,
                    onPercentChange = BoostCommands::previewPercent,
                    onPercentChangeFinished = {
                        BoostCommands.commitPercent(this, BoostState.current().percent)
                    },
                    onEnabledChange = ::onToggleEnabled,
                    updateState = updateState,
                    updateActions = UpdateActions(
                        onCheck = updateManager::checkManually,
                        onDownload = updateManager::downloadUpdate,
                        onCancel = updateManager::cancelDownload,
                        onSkip = updateManager::skipVersion,
                        onInstall = updateManager::installUpdate,
                        onReopenInstaller = updateManager::reopenInstaller,
                        onRetry = updateManager::retry,
                    ),
                    installPermissionGranted = installPermissionGranted,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        BoostCommands.refreshOutputDevice(this)
        updateManager.onForeground()
        installPermissionGranted = updateManager.canInstallUpdates()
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
