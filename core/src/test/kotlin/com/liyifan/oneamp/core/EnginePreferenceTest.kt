// [INPUT]: 依赖 JUnit 与同包的 EnginePreference
// [OUTPUT]: 提供 EnginePreference 的循环顺序（AUTO → DynamicsProcessing → Equalizer → LoudnessEnhancer → AUTO）与解析回退测试
// [POS]: core 引擎偏好单元测试。覆盖 05-M4-体验修复.md §J 的循环切换与默认 AUTO 契约。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.core

import org.junit.Assert.assertEquals
import org.junit.Test

class EnginePreferenceTest {
    @Test
    fun next_cycles_through_all_engines_and_returns_to_auto() {
        assertEquals(EnginePreference.DYNAMICS_PROCESSING, EnginePreference.AUTO.next())
        assertEquals(EnginePreference.EQUALIZER, EnginePreference.DYNAMICS_PROCESSING.next())
        assertEquals(EnginePreference.LOUDNESS_ENHANCER, EnginePreference.EQUALIZER.next())
        assertEquals(EnginePreference.AUTO, EnginePreference.LOUDNESS_ENHANCER.next())
    }

    @Test
    fun parse_reads_stored_enum_name_and_falls_back_to_auto() {
        assertEquals(EnginePreference.EQUALIZER, EnginePreference.parse("EQUALIZER"))
        assertEquals(EnginePreference.AUTO, EnginePreference.parse("broken"))
        assertEquals(EnginePreference.AUTO, EnginePreference.parse(null))
    }
}
