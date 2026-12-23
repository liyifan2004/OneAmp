// [INPUT]: 无外部依赖
// [OUTPUT]: 提供 BackgroundGuideState（visible、batteryOptimizationIgnored、notificationsGranted）与 BackgroundGuideActions 回调集合
// [POS]: ui 后台与权限弹层的状态与回调契约。MainActivity 构造并传入 MainScreen，截图测试直接构造用于打开态渲染。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.ui

data class BackgroundGuideState(
    val visible: Boolean = false,
    val batteryOptimizationIgnored: Boolean = false,
    val notificationsGranted: Boolean = false,
)

data class BackgroundGuideActions(
    val onOpenSheet: () -> Unit = {},
    val onDismissSheet: () -> Unit = {},
    val onRequestBatteryOptimization: () -> Unit = {},
    val onOpenAppDetails: () -> Unit = {},
    val onRequestNotificationPermission: () -> Unit = {},
)
