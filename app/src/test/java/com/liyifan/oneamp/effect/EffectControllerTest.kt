// [INPUT]: 依赖 JUnit、Robolectric（AndroidJUnit4/@Config）、EffectController/EffectException/BoostEngine/EngineFactory/EngineState 与 GainPolicy
// [OUTPUT]: 提供探测顺序测试：首个工厂抛异常或 apply 失败时回退下一个成功引擎，全失败抛 EffectException，updateGain 委托当前引擎，release 释放当前引擎
// [POS]: app 效果器探测单元测试。覆盖 05-M4-体验修复.md A2/A5/A6 的引擎选择与生命周期契约。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.effect

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.liyifan.oneamp.core.GainPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class EffectControllerTest {
    @Test
    fun probe_skips_failing_create_and_apply_then_uses_first_success() {
        val applyFails = FakeEngine("second")
        applyFails.failApply = true
        val working = FakeEngine("third")
        val controller = EffectController(
            listOf(
                EngineFactory { throw UnsupportedOperationException("create failed") },
                EngineFactory { applyFails },
                EngineFactory { working },
            ),
        )
        val state = controller.apply(200)
        assertEquals(EngineState("third", GainPolicy.mbFromPercent(200)), state)
        assertTrue(applyFails.released)
        assertEquals(200, working.appliedPercent)
        assertNull(working.updatedPercent)
    }

    @Test
    fun probe_throws_effect_exception_when_all_engines_fail() {
        val controller = EffectController(
            listOf(
                EngineFactory { throw UnsupportedOperationException("create failed") },
                EngineFactory {
                    FakeEngine("only").apply { failApply = true }
                },
            ),
        )
        assertThrows(EffectException::class.java) { controller.apply(200) }
    }

    @Test
    fun update_gain_delegates_to_active_engine_and_release_clears_it() {
        val working = FakeEngine("only")
        val controller = EffectController(listOf(EngineFactory { working }))
        controller.apply(150)
        assertEquals(GainPolicy.mbFromPercent(250), controller.updateGain(250))
        assertEquals(250, working.updatedPercent)
        controller.release()
        assertTrue(working.released)
        assertThrows(EffectException::class.java) { controller.updateGain(200) }
    }

    @Test
    fun release_before_probe_releases_previous_engine() {
        val first = FakeEngine("first")
        val second = FakeEngine("second")
        val controller = EffectController(listOf(EngineFactory { first }, EngineFactory { second }))
        assertEquals("first", controller.apply(200).engineName)
        val failing = EffectController(listOf(EngineFactory { throw IllegalStateException("gone") }))
        assertThrows(EffectException::class.java) { failing.apply(200) }
        controller.release()
        assertTrue(first.released)
    }

    private class FakeEngine(override val name: String) : BoostEngine {
        var appliedPercent: Int? = null
        var updatedPercent: Int? = null
        var released = false
        var failApply = false

        override fun apply(percent: Int): Int {
            if (failApply) {
                error("apply failed")
            }
            appliedPercent = percent
            return GainPolicy.mbFromPercent(percent)
        }

        override fun updateGain(percent: Int): Int {
            updatedPercent = percent
            return GainPolicy.mbFromPercent(percent)
        }

        override fun release() {
            released = true
        }
    }
}
