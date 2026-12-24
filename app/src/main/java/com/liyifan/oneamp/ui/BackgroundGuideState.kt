// [INPUT]: 依赖 Compose 的 rememberSaveable / mutableStateOf / MutableState 与 :core 的 EnginePreference
// [OUTPUT]: 提供 BackgroundGuideState（visible、batteryOptimizationIgnored、notificationsGranted、enginePreference）、BackgroundGuideActions 回调集合（含 onCycleEnginePreference）与 rememberGuideSheetVisible 可保存可见态
// [POS]: ui 更多设置（原后台与权限）弹层的状态与回调契约。MainActivity 构造并传入 MainScreen，截图测试直接构造用于打开态渲染。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import com.liyifan.oneamp.core.EnginePreference

data class BackgroundGuideState(
    val visible: Boolean = false,
    val batteryOptimizationIgnored: Boolean = false,
    val notificationsGranted: Boolean = false,
    val enginePreference: EnginePreference = EnginePreference.AUTO,
)

data class BackgroundGuideActions(
    val onOpenSheet: () -> Unit = {},
    val onDismissSheet: () -> Unit = {},
    val onRequestBatteryOptimization: () -> Unit = {},
    val onOpenAppDetails: () -> Unit = {},
    val onRequestNotificationPermission: () -> Unit = {},
    val onCycleEnginePreference: () -> Unit = {},
)

// §I.2 第 10 条：引导弹层可见态放进可保存状态，旋转重建后保留。
@Composable
internal fun rememberGuideSheetVisible(): MutableState<Boolean> = rememberSaveable { mutableStateOf(false) }
