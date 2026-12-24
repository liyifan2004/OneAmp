// [INPUT]: 依赖 JUnit、BoostSettings、TileToggle/ToggleTarget、TilePresentation 与 ToggleToast/ToastMessage
// [OUTPUT]: 提供 TileToggle.resolve（以进程内 enabled 为唯一依据、按持久化 percent 开启）、乐观磁贴展示与 Toast 文案种类映射测试
// [POS]: core 切换目标与反馈规则单元测试。覆盖 05-M4-体验修复.md B1/B3/C4/H 与 §I.2 第 1 条。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TileToggleTest {
    @Test
    fun resolve_when_disabled_targets_enable_with_persisted_percent() {
        val target = TileToggle.resolve(enabled = false, persisted = BoostSettings(enabled = false, percent = 250))
        assertEquals(ToggleTarget.Enable(250), target)
    }

    @Test
    fun resolve_cold_process_uses_persisted_percent_even_if_persisted_enabled() {
        val target = TileToggle.resolve(enabled = false, persisted = BoostSettings(enabled = true, percent = 250))
        assertEquals(ToggleTarget.Enable(250), target)
    }

    @Test
    fun resolve_when_enabled_targets_disable_regardless_of_persisted() {
        val target = TileToggle.resolve(enabled = true, persisted = BoostSettings(enabled = false, percent = 200))
        assertEquals(ToggleTarget.Disable, target)
    }

    @Test
    fun optimistic_presentation_matches_target_state() {
        val enable = TilePresentation.forTarget(ToggleTarget.Enable(200))
        assertTrue(enable.active)
        assertEquals("200%", enable.subtitle)

        val disable = TilePresentation.forTarget(ToggleTarget.Disable)
        assertFalse(disable.active)
        assertEquals("已关闭", disable.subtitle)
    }

    @Test
    fun toast_message_maps_target_and_failure() {
        assertEquals(ToastMessage.ENABLED, ToggleToast.forTarget(ToggleTarget.Enable(200)))
        assertEquals(ToastMessage.DISABLED, ToggleToast.forTarget(ToggleTarget.Disable))
        assertEquals(ToastMessage.UNSUPPORTED, ToggleToast.onFailure())
    }
}
