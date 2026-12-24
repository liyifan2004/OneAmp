// [INPUT]: 依赖 JUnit、Robolectric（AndroidJUnit4/ApplicationProvider/Shadows/Robolectric）、BoostToggleActivity、SettingsStore、BoostState/EffectStatus、BoostService 与 GainPolicy
// [OUTPUT]: 提供透明跳板测试：关闭态点击后按持久化 percent 开启并启动 BoostService START，开启态点击后走 DISABLE 动作停用并写回 enabled=false，跳板执行后自行结束，失败回滚 BoostState 与增益回读基线
// [POS]: app 冷启动跳板单元测试。覆盖 05-M4-体验修复.md C2/C4 的切换目标与命令路径。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.liyifan.oneamp.core.BoostSettings
import com.liyifan.oneamp.core.GainPolicy
import com.liyifan.oneamp.data.SettingsStore
import com.liyifan.oneamp.service.BoostService
import com.liyifan.oneamp.state.BoostState
import com.liyifan.oneamp.state.EffectStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BoostToggleActivityTest {
    private val application: Application = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        BoostState.reset()
        shadowOf(application).clearStartedServices()
    }

    @Test
    fun toggle_when_disabled_enables_with_persisted_percent_and_starts_service() {
        SettingsStore(application).save(BoostSettings(enabled = false, percent = 250))
        val activity = Robolectric.buildActivity(BoostToggleActivity::class.java).setup().get()
        assertTrue(activity.isFinishing)
        assertTrue(SettingsStore(application).load().enabled)
        assertEquals(250, SettingsStore(application).load().percent)
        val started = shadowOf(application).nextStartedService
        assertEquals(BoostService::class.java.name, started?.component?.className)
        assertEquals(BoostService.ACTION_START, started?.action)
        assertTrue(started?.getBooleanExtra(BoostService.EXTRA_USER_INITIATED, false) == true)
    }

    @Test
    fun rollback_after_failure_clears_enabled_and_restores_idle_baseline() {
        BoostState.update {
            it.copy(enabled = true, percent = 250, status = EffectStatus.RUNNING, effectiveMb = 999)
        }
        BoostToggleActivity.rollbackState(application)
        val state = BoostState.current()
        assertFalse(state.enabled)
        assertEquals(EffectStatus.IDLE, state.status)
        assertEquals(250, state.percent)
        assertEquals(GainPolicy.mbFromPercent(250), state.effectiveMb)
    }

    @Test
    fun toggle_when_enabled_disables_via_disable_action() {
        SettingsStore(application).save(BoostSettings(enabled = true, percent = 200))
        BoostState.update { it.copy(enabled = true, status = EffectStatus.RUNNING) }
        val activity = Robolectric.buildActivity(BoostToggleActivity::class.java).setup().get()
        assertTrue(activity.isFinishing)
        assertFalse(SettingsStore(application).load().enabled)
        val started = shadowOf(application).nextStartedService
        assertEquals(BoostService.ACTION_DISABLE, started?.action)
    }
}
