// [INPUT]: 无外部依赖（仅 Kotlin 标准库）
// [OUTPUT]: 提供 UpdateErrorKind 枚举与 retryable 扩展属性（仅 NETWORK 与 DOWNLOAD_FAILED 可重试）
// [POS]: core 自动更新错误分类唯一事实源。UpdateManager 写入状态、下载器与检查器抛出结构化错误时共用。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.core

enum class UpdateErrorKind { NETWORK, CHECK_FAILED, HTTP_PERMANENT, DOWNLOAD_FAILED, VERIFY_FAILED, INSTALL_FAILED }

val UpdateErrorKind.retryable: Boolean
    get() = this == UpdateErrorKind.NETWORK || this == UpdateErrorKind.DOWNLOAD_FAILED
