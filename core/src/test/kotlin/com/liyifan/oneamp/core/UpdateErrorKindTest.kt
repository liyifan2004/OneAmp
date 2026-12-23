// [INPUT]: 依赖 JUnit 4 与 UpdateErrorKind
// [OUTPUT]: 提供 UpdateErrorKind.retryable 测试：仅 NETWORK 与 DOWNLOAD_FAILED 可重试
// [POS]: core 更新错误分类单元测试。覆盖 03-自动更新规格.md §6 的可重试语义。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateErrorKindTest {
    @Test
    fun only_network_and_download_failed_are_retryable() {
        assertTrue(UpdateErrorKind.NETWORK.retryable)
        assertTrue(UpdateErrorKind.DOWNLOAD_FAILED.retryable)
        assertFalse(UpdateErrorKind.CHECK_FAILED.retryable)
        assertFalse(UpdateErrorKind.HTTP_PERMANENT.retryable)
        assertFalse(UpdateErrorKind.VERIFY_FAILED.retryable)
        assertFalse(UpdateErrorKind.INSTALL_FAILED.retryable)
    }
}
