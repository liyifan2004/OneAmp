// [INPUT]: 无外部依赖（仅 Kotlin 标准库）
// [OUTPUT]: 提供 UpdateActions 回调集合（检查 / 下载 / 取消 / 忽略 / 安装 / 重新打开安装器 / 重试）
// [POS]: app 更新卡回调契约。MainActivity 用 UpdateManager 方法构造它，MainScreen 只读它分发点击。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.ui

data class UpdateActions(
    val onCheck: () -> Unit = {},
    val onDownload: () -> Unit = {},
    val onCancel: () -> Unit = {},
    val onSkip: () -> Unit = {},
    val onInstall: () -> Unit = {},
    val onReopenInstaller: () -> Unit = {},
    val onRetry: () -> Unit = {},
)
