// [INPUT]: 依赖 JUnit 4、ResumeDecision 与 ResumeAction
// [OUTPUT]: 提供 ResumeDecision 测试：206 追加、200/412 重写、416 校验、其余与非法输入失败
// [POS]: core 断点续传响应分类纯规则单元测试。覆盖 03-自动更新规格.md §3 的响应分类契约。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ResumeDecisionTest {
    @Test
    fun partial_content_appends() {
        assertEquals(ResumeAction.APPEND, ResumeDecision.classify(206, 100, 1000))
        assertEquals(ResumeAction.APPEND, ResumeDecision.classify(206, 0, 1000))
        assertEquals(ResumeAction.APPEND, ResumeDecision.classify(206, 100, -1))
    }

    @Test
    fun ok_rewrites_from_start() {
        assertEquals(ResumeAction.RESTART, ResumeDecision.classify(200, 0, 1000))
        assertEquals(ResumeAction.RESTART, ResumeDecision.classify(200, 100, 1000))
        assertEquals(ResumeAction.RESTART, ResumeDecision.classify(200, 100, -1))
    }

    @Test
    fun precondition_failed_restarts_once() {
        assertEquals(ResumeAction.RESTART, ResumeDecision.classify(412, 100, 1000))
        assertEquals(ResumeAction.RESTART, ResumeDecision.classify(412, 0, 1000))
    }

    @Test
    fun range_not_satisfiable_verifies_only_when_bytes_exist() {
        assertEquals(ResumeAction.VERIFY, ResumeDecision.classify(416, 1000, 1000))
        assertEquals(ResumeAction.VERIFY, ResumeDecision.classify(416, 1000, -1))
        assertEquals(ResumeAction.VERIFY, ResumeDecision.classify(416, 1200, 1000))
        assertEquals(ResumeAction.FAIL, ResumeDecision.classify(416, 0, 1000))
    }

    @Test
    fun invalid_existing_bytes_and_oversized_partial_fail() {
        assertEquals(ResumeAction.FAIL, ResumeDecision.classify(206, -1, 1000))
        assertEquals(ResumeAction.FAIL, ResumeDecision.classify(206, 1200, 1000))
        assertEquals(ResumeAction.FAIL, ResumeDecision.classify(200, -1, 1000))
    }

    @Test
    fun other_status_codes_fail() {
        assertEquals(ResumeAction.FAIL, ResumeDecision.classify(403, 100, 1000))
        assertEquals(ResumeAction.FAIL, ResumeDecision.classify(404, 100, 1000))
        assertEquals(ResumeAction.FAIL, ResumeDecision.classify(500, 100, 1000))
        assertEquals(ResumeAction.FAIL, ResumeDecision.classify(302, 100, 1000))
    }
}
