// [INPUT]: 依赖 JUnit 与同包的 TilePresentation、TileEffectState
// [OUTPUT]: 提供 TilePresentation 的 label/active/subtitle 三分支测试，以及 from(enabled, error, percent) 的开启含 IDLE、错误、关闭规则测试
// [POS]: core 磁贴展示规则单元测试。覆盖 04-快捷设置磁贴规格.md §1 与 05-M4-体验修复.md §I.2 第 4 条。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TilePresentationTest {
    @Test
    fun running_shows_active_tile_with_percent_subtitle() {
        val presentation = TilePresentation.of(TileEffectState.RUNNING, 200)
        assertEquals("OneAmp", presentation.label)
        assertTrue(presentation.active)
        assertEquals("200%", presentation.subtitle)
    }

    @Test
    fun running_uses_gain_policy_percent_format() {
        val presentation = TilePresentation.of(TileEffectState.RUNNING, 150)
        assertEquals("150%", presentation.subtitle)
    }

    @Test
    fun running_at_500_shows_500_percent_subtitle() {
        val presentation = TilePresentation.of(TileEffectState.RUNNING, 500)
        assertTrue(presentation.active)
        assertEquals("500%", presentation.subtitle)
    }

    @Test
    fun error_shows_inactive_tile_with_unavailable_subtitle() {
        val presentation = TilePresentation.of(TileEffectState.ERROR, 200)
        assertEquals("OneAmp", presentation.label)
        assertFalse(presentation.active)
        assertEquals("不可用", presentation.subtitle)
    }

    @Test
    fun off_shows_inactive_tile_with_off_subtitle() {
        val presentation = TilePresentation.of(TileEffectState.OFF, 200)
        assertEquals("OneAmp", presentation.label)
        assertFalse(presentation.active)
        assertEquals("已关闭", presentation.subtitle)
    }

    @Test
    fun from_enabled_shows_active_tile_with_percent_subtitle() {
        val presentation = TilePresentation.from(enabled = true, error = false, percent = 200)
        assertEquals("OneAmp", presentation.label)
        assertTrue(presentation.active)
        assertEquals("200%", presentation.subtitle)
    }

    @Test
    fun from_enabled_with_idle_pending_still_shows_active_tile() {
        val presentation = TilePresentation.from(enabled = true, error = false, percent = 250)
        assertTrue(presentation.active)
        assertEquals("250%", presentation.subtitle)
    }

    @Test
    fun from_error_shows_inactive_tile_with_unavailable_subtitle() {
        val presentation = TilePresentation.from(enabled = true, error = true, percent = 200)
        assertFalse(presentation.active)
        assertEquals("不可用", presentation.subtitle)
    }

    @Test
    fun from_disabled_shows_inactive_tile_with_off_subtitle() {
        val presentation = TilePresentation.from(enabled = false, error = false, percent = 200)
        assertFalse(presentation.active)
        assertEquals("已关闭", presentation.subtitle)
    }
}
