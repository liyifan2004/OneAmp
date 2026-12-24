// [INPUT]: 依赖 JUnit 与同包的 equalizerBandTargetMillibels
// [OUTPUT]: 提供 Equalizer 频段目标毫贝纯规则测试：正常换算、无正增益能力时抛异常、零增益不抛异常
// [POS]: app 引擎回退规则单元测试。覆盖 05-M4-体验修复.md §I.2 第 7 条（EqualizerEngine 无正增益能力时抛异常回退）。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.effect

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class EqualizerEngineTest {
    @Test
    fun positive_gain_maps_to_rounded_millibels_within_range() {
        assertEquals(602, equalizerBandTargetMillibels(6.02f, -1500, 1500, 5))
    }

    @Test
    fun positive_gain_throws_when_max_band_level_is_not_positive() {
        assertThrows(IllegalStateException::class.java) {
            equalizerBandTargetMillibels(6.02f, -1500, 0, 5)
        }
    }

    @Test
    fun positive_gain_throws_when_equalizer_has_no_bands() {
        assertThrows(IllegalStateException::class.java) {
            equalizerBandTargetMillibels(6.02f, -1500, 1500, 0)
        }
    }

    @Test
    fun positive_gain_throws_when_clamped_target_is_not_positive() {
        assertThrows(IllegalStateException::class.java) {
            equalizerBandTargetMillibels(0.001f, -1500, 1500, 5)
        }
    }

    @Test
    fun zero_gain_returns_clamped_target_without_throwing() {
        assertEquals(0, equalizerBandTargetMillibels(0f, -1500, 1500, 0))
    }
}
