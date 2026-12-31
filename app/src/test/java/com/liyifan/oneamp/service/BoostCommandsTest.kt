// [INPUT]: 依赖 JUnit、Robolectric（AndroidJUnit4/ApplicationProvider/Shadows）、BoostCommands、SettingsStore、BoostState 与 BoostService
// [OUTPUT]: 提供命令入口测试：预览夹取步进、落点持久化并磁吸关键档、开启启动服务并更新状态、关闭写回 enabled=false
// [POS]: app 命令入口单元测试。覆盖 02-MVP规格.md R1/R2 的界面到持久化与服务的接线。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.service

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.liyifan.oneamp.core.BoostSettings
import com.liyifan.oneamp.data.SettingsStore
import com.liyifan.oneamp.state.BoostState
import com.liyifan.oneamp.state.EffectStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BoostCommandsTest {
    private val application: Application = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        SettingsStore(application).save(BoostSettings(enabled = false, percent = 200))
        BoostState.reset()
        shadowOf(application).clearStartedServices()
    }

    @Test
    fun preview_percent_clamps_and_steps_without_persisting() {
        BoostCommands.previewPercent(303)
        assertEquals(305, BoostState.current().percent)
        assertEquals(200, SettingsStore(application).load().percent)
        BoostCommands.previewPercent(503)
        assertEquals(500, BoostState.current().percent)
        assertEquals(200, SettingsStore(application).load().percent)
    }

    @Test
    fun commit_percent_snaps_to_key_level_and_persists() {
        BoostCommands.commitPercent(application, 198)
        assertEquals(200, BoostState.current().percent)
        assertEquals(200, SettingsStore(application).load().percent)
        assertNull(shadowOf(application).nextStartedService)
    }

    @Test
    fun commit_percent_requests_gain_update_when_enabled() {
        SettingsStore(application).save(BoostSettings(enabled = true, percent = 200))
        BoostCommands.commitPercent(application, 300)
        val started = shadowOf(application).nextStartedService
        assertEquals(BoostService.ACTION_SET_GAIN, started?.action)
        assertEquals(300, SettingsStore(application).load().percent)
    }

    @Test
    fun enable_persists_starts_service_and_marks_enabled() {
        BoostCommands.setEnabled(application, true)
        assertTrue(SettingsStore(application).load().enabled)
        assertTrue(BoostState.current().enabled)
        assertEquals(EffectStatus.IDLE, BoostState.current().status)
        val started = shadowOf(application).nextStartedService
        assertEquals(BoostService::class.java.name, started?.component?.className)
        assertEquals(BoostService.ACTION_START, started?.action)
    }

    @Test
    fun disable_persists_clears_state_and_stops_service() {
        BoostCommands.setEnabled(application, true)
        shadowOf(application).clearStartedServices()
        BoostCommands.setEnabled(application, false)
        assertFalse(SettingsStore(application).load().enabled)
        assertFalse(BoostState.current().enabled)
        assertEquals(EffectStatus.IDLE, BoostState.current().status)
        assertNull(shadowOf(application).nextStartedService)
    }

    @Test
    fun disable_via_service_persists_clears_state_and_sends_disable_action() {
        SettingsStore(application).save(BoostSettings(enabled = true, percent = 200))
        BoostState.update { it.copy(enabled = true, status = EffectStatus.RUNNING) }
        BoostCommands.disableViaService(application)
        assertFalse(SettingsStore(application).load().enabled)
        assertFalse(BoostState.current().enabled)
        assertEquals(EffectStatus.IDLE, BoostState.current().status)
        val started = shadowOf(application).nextStartedService
        assertEquals(BoostService::class.java.name, started?.component?.className)
        assertEquals(BoostService.ACTION_DISABLE, started?.action)
    }

    @Test
    fun sync_state_reads_persisted_settings_when_idle() {
        SettingsStore(application).save(BoostSettings(enabled = true, percent = 150))
        BoostCommands.syncState(application)
        assertEquals(150, BoostState.current().percent)
        assertTrue(BoostState.current().enabled)
        assertEquals(352, BoostState.current().effectiveMb)
    }

    @Test
    fun reapply_engine_starts_service_when_enabled() {
        SettingsStore(application).save(BoostSettings(enabled = true, percent = 200))
        BoostCommands.reapplyEngine(application)
        val started = shadowOf(application).nextStartedService
        assertEquals(BoostService::class.java.name, started?.component?.className)
        assertEquals(BoostService.ACTION_START, started?.action)
    }

    @Test
    fun reapply_engine_does_not_start_service_when_disabled() {
        BoostCommands.reapplyEngine(application)
        assertNull(shadowOf(application).nextStartedService)
    }
}
