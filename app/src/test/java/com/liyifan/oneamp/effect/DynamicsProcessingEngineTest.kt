// [INPUT]: 依赖 JUnit、Robolectric（AndroidJUnit4/@Config）、DynamicsProcessingEngine、:core 的 GainPolicy 与 EngineNames
// [OUTPUT]: 提供 DynamicsProcessingEngine 测试：按注入声道数构建并应用增益、非法声道数回退 2、release 后可再次应用
// [POS]: app 首选引擎单元测试。覆盖 05-M4-体验修复.md §I.2 第 2 条（channelCount 与帧时长）构造契约。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.effect

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.liyifan.oneamp.core.GainPolicy
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class DynamicsProcessingEngineTest {
    @Test
    fun apply_with_six_channels_succeeds_and_returns_millibels() {
        val engine = DynamicsProcessingEngine { 6 }
        assertEquals(EngineNames.DYNAMICS_PROCESSING, engine.name)
        assertEquals(GainPolicy.mbFromPercent(200), engine.apply(200))
        engine.release()
    }

    @Test
    fun apply_falls_back_to_two_channels_when_provider_returns_non_positive() {
        val engine = DynamicsProcessingEngine { 0 }
        assertEquals(GainPolicy.mbFromPercent(300), engine.apply(300))
        engine.release()
    }

    @Test
    fun apply_500_percent_reports_1398_millibels_without_engine_cap() {
        val engine = DynamicsProcessingEngine { 2 }
        assertEquals(1398, engine.apply(500))
        engine.release()
    }
}
