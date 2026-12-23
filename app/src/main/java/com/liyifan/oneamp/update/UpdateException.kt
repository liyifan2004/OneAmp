// [INPUT]: 依赖 :core 的 UpdateErrorKind
// [OUTPUT]: 提供结构化更新异常 UpdateException（携带 kind 与可选 detail 文案）
// [POS]: app/update 的统一错误类型。检查器、下载器、校验器与安装器失败时只抛出它；UpdateManager 按 kind 写入状态。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.update

import com.liyifan.oneamp.core.UpdateErrorKind

class UpdateException(
    val kind: UpdateErrorKind,
    message: String = kind.name,
    cause: Throwable? = null,
) : Exception(message, cause)
