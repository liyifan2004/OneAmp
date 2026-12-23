// [INPUT]: 依赖 JUnit、Robolectric（AndroidJUnit4/ApplicationProvider/Robolectric）、BoostService、SettingsStore 与 BoostState/EffectStatus
// [OUTPUT]: 提供服务生命周期测试：开启进入 RUNNING 并回读增益，粘性重启按持久化恢复或停止，增益更新回读 mB，关闭回写 enabled=false 并回到 IDLE
// [POS]: app 平台层单元测试。覆盖 02-MVP规格.md R1/R2/R5/R11 的服务可观测状态。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.service

import android.app.Application
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.liyifan.oneamp.core.BoostSettings
import com.liyifan.oneamp.data.SettingsStore
import com.liyifan.oneamp.state.BoostState
import com.liyifan.oneamp.state.EffectStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BoostServiceTest {
    private val application: Application = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        SettingsStore(application).save(BoostSettings(enabled = false, percent = 200))
        BoostState.reset()
    }

    @Test
    fun start_with_enabled_settings_runs_effect() {
        SettingsStore(application).save(BoostSettings(enabled = true, percent = 200))
        val service = Robolectric.buildService(BoostService::class.java).create().get()
        val result = service.onStartCommand(Intent(BoostService.ACTION_START), 0, 1)
        val state = BoostState.current()
        assertEquals(android.app.Service.START_STICKY, result)
        assertEquals(EffectStatus.RUNNING, state.status)
        assertTrue(state.enabled)
        assertEquals(602, state.effectiveMb)
    }

    @Test
    fun sticky_restart_restores_from_persisted_settings() {
        SettingsStore(application).save(BoostSettings(enabled = true, percent = 250))
        val service = Robolectric.buildService(BoostService::class.java).create().get()
        service.onStartCommand(null, 0, 1)
        val state = BoostState.current()
        assertEquals(EffectStatus.RUNNING, state.status)
        assertEquals(250, state.percent)
        assertEquals(796, state.effectiveMb)
    }

    @Test
    fun sticky_restart_with_disabled_settings_stops_without_running() {
        val service = Robolectric.buildService(BoostService::class.java).create().get()
        service.onStartCommand(null, 0, 1)
        assertEquals(EffectStatus.IDLE, BoostState.current().status)
        assertFalse(BoostState.current().enabled)
    }

    @Test
    fun gain_update_reads_back_new_target_gain() {
        SettingsStore(application).save(BoostSettings(enabled = true, percent = 200))
        val service = Robolectric.buildService(BoostService::class.java).create().get()
        service.onStartCommand(Intent(BoostService.ACTION_START), 0, 1)
        BoostState.update { it.copy(percent = 300) }
        service.onStartCommand(Intent(BoostService.ACTION_SET_GAIN), 0, 2)
        assertEquals(EffectStatus.RUNNING, BoostState.current().status)
        assertEquals(954, BoostState.current().effectiveMb)
    }

    @Test
    fun disable_action_persists_disabled_and_releases() {
        SettingsStore(application).save(BoostSettings(enabled = true, percent = 200))
        val service = Robolectric.buildService(BoostService::class.java).create().get()
        service.onStartCommand(Intent(BoostService.ACTION_START), 0, 1)
        val result = service.onStartCommand(Intent(BoostService.ACTION_DISABLE), 0, 2)
        assertEquals(android.app.Service.START_NOT_STICKY, result)
        assertEquals(EffectStatus.IDLE, BoostState.current().status)
        assertFalse(BoostState.current().enabled)
        assertFalse(SettingsStore(application).load().enabled)
    }
}
