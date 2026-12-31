// [INPUT]: 依赖 JUnit 4 与 GainPolicy
// [OUTPUT]: 提供 GainPolicy 纯规则测试：范围夹取、5% 步进、百分比与 mB 互转、关键档磁吸与文案格式化
// [POS]: core 领域规则单元测试。覆盖 02-MVP规格.md §3 的全部函数与边界值。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GainPolicyTest {
    @Test
    fun clampPercent_keeps_values_inside_range_on_step() {
        assertEquals(100, GainPolicy.clampPercent(100))
        assertEquals(150, GainPolicy.clampPercent(150))
        assertEquals(200, GainPolicy.clampPercent(200))
        assertEquals(300, GainPolicy.clampPercent(300))
        assertEquals(400, GainPolicy.clampPercent(400))
        assertEquals(500, GainPolicy.clampPercent(500))
    }

    @Test
    fun clampPercent_clamps_below_min_and_above_max() {
        assertEquals(100, GainPolicy.clampPercent(0))
        assertEquals(100, GainPolicy.clampPercent(-50))
        assertEquals(100, GainPolicy.clampPercent(99))
        assertEquals(300, GainPolicy.clampPercent(301))
        assertEquals(350, GainPolicy.clampPercent(350))
        assertEquals(500, GainPolicy.clampPercent(550))
        assertEquals(500, GainPolicy.clampPercent(501))
        assertEquals(500, GainPolicy.clampPercent(999))
    }

    @Test
    fun clampPercent_rounds_to_nearest_step() {
        assertEquals(100, GainPolicy.clampPercent(102))
        assertEquals(105, GainPolicy.clampPercent(103))
        assertEquals(150, GainPolicy.clampPercent(148))
        assertEquals(145, GainPolicy.clampPercent(147))
        assertEquals(300, GainPolicy.clampPercent(298))
        assertEquals(295, GainPolicy.clampPercent(297))
        assertEquals(205, GainPolicy.clampPercent(203))
        assertEquals(500, GainPolicy.clampPercent(498))
        assertEquals(495, GainPolicy.clampPercent(497))
    }

    @Test
    fun mbFromPercent_matches_spec_table() {
        assertEquals(0, GainPolicy.mbFromPercent(100))
        assertEquals(352, GainPolicy.mbFromPercent(150))
        assertEquals(602, GainPolicy.mbFromPercent(200))
        assertEquals(796, GainPolicy.mbFromPercent(250))
        assertEquals(954, GainPolicy.mbFromPercent(300))
        assertEquals(1204, GainPolicy.mbFromPercent(400))
        assertEquals(1398, GainPolicy.mbFromPercent(500))
    }

    @Test
    fun dbFromPercent_matches_logarithm() {
        assertEquals(0f, GainPolicy.dbFromPercent(100), 0.001f)
        assertEquals(3.52f, GainPolicy.dbFromPercent(150), 0.01f)
        assertEquals(6.02f, GainPolicy.dbFromPercent(200), 0.01f)
        assertEquals(7.96f, GainPolicy.dbFromPercent(250), 0.01f)
        assertEquals(9.54f, GainPolicy.dbFromPercent(300), 0.01f)
        assertEquals(12.04f, GainPolicy.dbFromPercent(400), 0.01f)
        assertEquals(13.98f, GainPolicy.dbFromPercent(500), 0.01f)
    }

    @Test
    fun percentFromMb_matches_spec_table() {
        assertEquals(100, GainPolicy.percentFromMb(0))
        assertEquals(150, GainPolicy.percentFromMb(352))
        assertEquals(200, GainPolicy.percentFromMb(602))
        assertEquals(250, GainPolicy.percentFromMb(796))
        assertEquals(300, GainPolicy.percentFromMb(954))
        assertEquals(400, GainPolicy.percentFromMb(1204))
        assertEquals(500, GainPolicy.percentFromMb(1398))
    }

    @Test
    fun percentFromMb_clamps_out_of_range() {
        assertEquals(100, GainPolicy.percentFromMb(-2000))
        assertEquals(500, GainPolicy.percentFromMb(2000))
    }

    @Test
    fun mb_and_percent_are_approximate_inverses_across_all_steps() {
        for (percent in GainPolicy.MIN_PERCENT..GainPolicy.MAX_PERCENT step GainPolicy.STEP_PERCENT) {
            val roundTrip = GainPolicy.percentFromMb(GainPolicy.mbFromPercent(percent))
            assertTrue(
                "percent=$percent roundTrip=$roundTrip",
                kotlin.math.abs(roundTrip - percent) <= 1,
            )
        }
    }

    @Test
    fun snapToKeyLevel_snaps_within_threshold_only() {
        assertEquals(100, GainPolicy.snapToKeyLevel(100))
        assertEquals(100, GainPolicy.snapToKeyLevel(103))
        assertEquals(104, GainPolicy.snapToKeyLevel(104))
        assertEquals(200, GainPolicy.snapToKeyLevel(197))
        assertEquals(200, GainPolicy.snapToKeyLevel(200))
        assertEquals(200, GainPolicy.snapToKeyLevel(203))
        assertEquals(203, GainPolicy.snapToKeyLevel(203, threshold = 0))
        assertEquals(250, GainPolicy.snapToKeyLevel(250))
        assertEquals(300, GainPolicy.snapToKeyLevel(297))
        assertEquals(400, GainPolicy.snapToKeyLevel(397))
        assertEquals(400, GainPolicy.snapToKeyLevel(403))
        assertEquals(500, GainPolicy.snapToKeyLevel(498))
        assertEquals(495, GainPolicy.snapToKeyLevel(495))
        assertEquals(394, GainPolicy.snapToKeyLevel(394))
        assertEquals(175, GainPolicy.snapToKeyLevel(175))
    }

    @Test
    fun key_levels_cover_100_to_500() {
        assertEquals(listOf(100, 150, 200, 250, 300, 400, 500), GainPolicy.KEY_LEVELS)
        assertEquals(500, GainPolicy.MAX_PERCENT)
    }

    @Test
    fun snapToKeyLevel_respects_custom_threshold() {
        assertEquals(150, GainPolicy.snapToKeyLevel(146, threshold = 4))
        assertEquals(146, GainPolicy.snapToKeyLevel(146, threshold = 3))
    }

    @Test
    fun formatPercent_adds_percent_sign() {
        assertEquals("100%", GainPolicy.formatPercent(100))
        assertEquals("200%", GainPolicy.formatPercent(200))
        assertEquals("300%", GainPolicy.formatPercent(300))
        assertEquals("500%", GainPolicy.formatPercent(500))
    }

    @Test
    fun formatDb_uses_one_decimal_with_plus_sign() {
        assertEquals("+0.0 dB", GainPolicy.formatDb(0))
        assertEquals("+3.5 dB", GainPolicy.formatDb(352))
        assertEquals("+6.0 dB", GainPolicy.formatDb(602))
        assertEquals("+9.5 dB", GainPolicy.formatDb(954))
        assertEquals("+14.0 dB", GainPolicy.formatDb(1398))
    }
}
