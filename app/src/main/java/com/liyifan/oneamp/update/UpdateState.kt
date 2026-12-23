// [INPUT]: 依赖 :core 的 UpdateErrorKind
// [OUTPUT]: 提供 UpdatePhase 枚举与 UpdateUiState 状态模型（当前版本、阶段、可用版本、进度、错误、忽略与稍后版本）
// [POS]: app/update 界面状态契约。UpdateManager 写，MainScreen 读；字段与 03-自动更新规格.md §6 一致。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.update

import com.liyifan.oneamp.core.UpdateErrorKind

enum class UpdatePhase { IDLE, CHECKING, UP_TO_DATE, AVAILABLE, DOWNLOADING, VERIFYING, READY, INSTALLING_EXTERNAL, ERROR }

data class UpdateUiState(
    val currentVersionName: String,
    val phase: UpdatePhase = UpdatePhase.IDLE,
    val availableVersionName: String? = null,
    val progress: Float? = null,
    val errorKind: UpdateErrorKind? = null,
    val errorDetail: String? = null,
    val skippedVersion: String? = null,
    val promptDismissedVersion: String? = null,
)
