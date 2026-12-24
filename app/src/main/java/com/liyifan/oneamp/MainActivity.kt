// [INPUT]: 依赖 ComponentActivity、ActivityResultContracts.RequestPermission、Compose 的 setContent/collectAsState/LaunchedEffect/mutableStateOf、OneAmpTheme、MainScreen/UpdateActions/BackgroundGuideState/BackgroundGuideActions/rememberGuideSheetVisible、BoostState/BoostUiState/EffectStatus、BoostCommands、BoostToast、GuideStore、SettingsStore、EnginePreference、UpdateManager、StatusBarManager/Icon/PendingIntent、PowerManager、Settings 与 BoostTileService
// [OUTPUT]: 提供 MainActivity：收集 BoostState 与 UpdateManager.state 渲染 MainScreen，接线滑杆/开关、添加到控制中心、更多设置弹层（电池优化/应用信息/通知权限 + 引擎偏好循环切换并立即重应用）与更新卡回调，引导弹层可见态用可保存状态在旋转后保留（§I.2 第 10 条），首次开启前请求 POST_NOTIFICATIONS（R8，被拒仍开启），首次成功开启且未允许电池优化时自动弹一次弹层（E4），恢复时刷新输出设备名、权限状态并调用 UpdateManager.onForeground
// [POS]: app 入口 Activity，也是系统长按磁贴打开的 QS_TILE_PREFERENCES 入口（T4）。不直接持有效果器；放大状态经 BoostCommands，引擎偏好经 SettingsStore，更新状态经 UpdateManager 单例。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp

import android.Manifest
import android.app.StatusBarManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.liyifan.oneamp.core.EnginePreference
import com.liyifan.oneamp.core.ToastMessage
import com.liyifan.oneamp.core.ToggleToast
import com.liyifan.oneamp.data.GuideStore
import com.liyifan.oneamp.data.SettingsStore
import com.liyifan.oneamp.service.BoostCommands
import com.liyifan.oneamp.service.BoostToast
import com.liyifan.oneamp.state.BoostState
import com.liyifan.oneamp.state.BoostUiState
import com.liyifan.oneamp.state.EffectStatus
import com.liyifan.oneamp.tile.BoostTileService
import com.liyifan.oneamp.ui.BackgroundGuideActions
import com.liyifan.oneamp.ui.BackgroundGuideState
import com.liyifan.oneamp.ui.MainScreen
import com.liyifan.oneamp.ui.UpdateActions
import com.liyifan.oneamp.ui.rememberGuideSheetVisible
import com.liyifan.oneamp.ui.theme.OneAmpTheme
import com.liyifan.oneamp.update.UpdateManager

class MainActivity : ComponentActivity() {
    private var pendingEnable = false
    private var installPermissionGranted by mutableStateOf(true)
    private var batteryOptimizationIgnored by mutableStateOf(false)
    private var notificationsGranted by mutableStateOf(false)
    private var enginePreference by mutableStateOf(EnginePreference.AUTO)
    private val guideStore: GuideStore by lazy { GuideStore(this) }
    private val updateManager: UpdateManager by lazy { UpdateManager.start(this) }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { _ ->
        notificationsGranted = hasNotificationPermission()
        if (pendingEnable) {
            pendingEnable = false
            applyToggle(enabled = true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        BoostCommands.syncState(this)
        enginePreference = SettingsStore(this).loadEnginePreference()
        installPermissionGranted = updateManager.canInstallUpdates()
        setContent {
            OneAmpTheme {
                val state by BoostState.state.collectAsState()
                val updateState by updateManager.state.collectAsState()
                val backgroundGuideVisible = rememberGuideSheetVisible()
                LaunchedEffect(state.enabled, state.status) {
                    if (shouldShowBatteryGuideOnFirstSuccess(state)) {
                        refreshGuideStates()
                        backgroundGuideVisible.value = true
                    }
                }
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
                    onAddToQuickSettings = ::addToQuickSettings,
                    backgroundGuide = BackgroundGuideState(
                        visible = backgroundGuideVisible.value,
                        batteryOptimizationIgnored = batteryOptimizationIgnored,
                        notificationsGranted = notificationsGranted,
                        enginePreference = enginePreference,
                    ),
                    backgroundGuideActions = BackgroundGuideActions(
                        onOpenSheet = {
                            refreshGuideStates()
                            backgroundGuideVisible.value = true
                        },
                        onDismissSheet = { backgroundGuideVisible.value = false },
                        onRequestBatteryOptimization = ::requestBatteryOptimization,
                        onOpenAppDetails = ::openAppDetails,
                        onRequestNotificationPermission = ::requestNotificationPermission,
                        onCycleEnginePreference = ::cycleEnginePreference,
                    ),
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        BoostCommands.refreshOutputDevice(this)
        updateManager.onForeground()
        installPermissionGranted = updateManager.canInstallUpdates()
        refreshGuideStates()
    }

    private fun onToggleEnabled(enabled: Boolean) {
        if (enabled && needsNotificationPermission()) {
            pendingEnable = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        applyToggle(enabled)
    }

    @Suppress("TooGenericExceptionCaught")
    private fun applyToggle(enabled: Boolean) {
        try {
            BoostCommands.setEnabled(this, enabled)
            if (!enabled) {
                BoostToast.show(this, ToastMessage.DISABLED)
            }
        } catch (error: RuntimeException) {
            Log.w(TAG, "切换放大失败", error)
            BoostToast.show(this, ToggleToast.onFailure())
        }
    }

    private fun cycleEnginePreference() {
        val next = enginePreference.next()
        enginePreference = next
        SettingsStore(this).saveEnginePreference(next)
        BoostCommands.reapplyEngine(this)
    }

    private fun refreshGuideStates() {
        batteryOptimizationIgnored = isIgnoringBatteryOptimizations()
        notificationsGranted = hasNotificationPermission()
    }

    private fun shouldShowBatteryGuideOnFirstSuccess(state: BoostUiState): Boolean {
        val running = state.enabled && state.status == EffectStatus.RUNNING
        if (!running || guideStore.isBatteryGuideShown() || isIgnoringBatteryOptimizations()) {
            return false
        }
        guideStore.markBatteryGuideShown()
        return true
    }

    private fun isIgnoringBatteryOptimizations(): Boolean {
        val powerManager = getSystemService(PowerManager::class.java) ?: return false
        return powerManager.isIgnoringBatteryOptimizations(packageName)
    }

    private fun requestBatteryOptimization() {
        val packageUri = Uri.parse("package:$packageName")
        if (tryStartActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri))) {
            return
        }
        tryStartActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }

    private fun openAppDetails() {
        tryStartActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    }

    private fun requestNotificationPermission() {
        if (needsNotificationPermission()) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun needsNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return false
        }
        return !hasNotificationPermission()
    }

    private fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return true
        }
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    @Suppress("TooGenericExceptionCaught")
    private fun tryStartActivity(intent: Intent): Boolean = try {
        startActivity(intent)
        true
    } catch (error: ActivityNotFoundException) {
        Log.w(TAG, "系统设置页不可用", error)
        false
    } catch (error: RuntimeException) {
        Log.w(TAG, "打开系统设置页失败", error)
        false
    }

    // API 33+ 才支持系统「添加到控制中心」弹窗；低版本或调用抛异常时静默（按钮仍显示，无副作用）。
    @Suppress("TooGenericExceptionCaught")
    private fun addToQuickSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return
        }
        try {
            val statusBarManager = getSystemService(StatusBarManager::class.java) ?: return
            statusBarManager.requestAddTileService(
                ComponentName(this, BoostTileService::class.java),
                getString(R.string.tile_label),
                Icon.createWithResource(this, R.drawable.ic_tile_boost),
                mainExecutor,
            ) { _ -> }
        } catch (error: Exception) {
            Log.w(TAG, "请求添加控制中心磁贴失败", error)
        }
    }

    private companion object {
        const val TAG = "MainActivity"
    }
}
