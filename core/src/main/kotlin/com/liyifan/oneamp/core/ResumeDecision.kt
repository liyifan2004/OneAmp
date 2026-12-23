// [INPUT]: 无外部依赖（仅 Kotlin 标准库）
// [OUTPUT]: 提供 ResumeAction 枚举与 ResumeDecision.classify：把断点续传 HTTP 响应分类为 APPEND / RESTART / VERIFY / FAIL
// [POS]: core 断点续传决策唯一事实源。HttpUpdateDownloader 每次收到响应先问它；无状态、无 Android 依赖。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.core

enum class ResumeAction { APPEND, RESTART, VERIFY, FAIL }

object ResumeDecision {
    private const val STATUS_OK = 200
    private const val STATUS_PARTIAL_CONTENT = 206
    private const val STATUS_PRECONDITION_FAILED = 412
    private const val STATUS_RANGE_NOT_SATISFIABLE = 416

    /**
     * totalBytes 为 -1 表示服务端未告知总长度。
     * 416 仅在已有字节时进入校验；412 与 200 都要求从头写；其余状态归为 FAIL 交给上层按 HTTP 错误处理。
     */
    fun classify(statusCode: Int, existingBytes: Long, totalBytes: Long): ResumeAction {
        if (existingBytes < 0) {
            return ResumeAction.FAIL
        }
        return when (statusCode) {
            STATUS_PARTIAL_CONTENT -> classifyPartial(existingBytes, totalBytes)
            STATUS_OK, STATUS_PRECONDITION_FAILED -> ResumeAction.RESTART
            STATUS_RANGE_NOT_SATISFIABLE -> if (existingBytes > 0) ResumeAction.VERIFY else ResumeAction.FAIL
            else -> ResumeAction.FAIL
        }
    }

    private fun classifyPartial(existingBytes: Long, totalBytes: Long): ResumeAction = if (totalBytes >= 0 && existingBytes > totalBytes) ResumeAction.FAIL else ResumeAction.APPEND
}
