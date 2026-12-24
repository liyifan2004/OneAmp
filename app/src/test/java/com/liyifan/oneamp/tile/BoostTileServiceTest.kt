// [INPUT]: 依赖 JUnit、Robolectric（AndroidJUnit4/ApplicationProvider/Robolectric/Shadows）、BoostTileService、SettingsStore、BoostState/EffectStatus 与 BoostService
// [OUTPUT]: 提供 BoostTileService 测试：点击目标以进程内 enabled 为唯一依据（冷进程按持久化 percent 开启）、乐观更新目标态、onStartListening 按 enabled 与 error 展示
// [POS]: app 磁贴单元测试。覆盖 04-快捷设置磁贴规格.md T1/T2 与 05-M4-体验修复.md §I.2 第 1/4/11 条。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.tile

import android.app.Application
import android.service.quicksettings.Tile
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.liyifan.oneamp.core.BoostSettings
import com.liyifan.oneamp.data.SettingsStore
import com.liyifan.oneamp.service.BoostService
import com.liyifan.oneamp.state.BoostState
import com.liyifan.oneamp.state.EffectStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BoostTileServiceTest {
    private val application: Application = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        SettingsStore(application).save(BoostSettings(enabled = false, percent = 200))
        BoostState.reset()
        shadowOf(application).clearStartedServices()
    }

    @Test
    fun click_when_disabled_enables_with_persisted_percent_and_starts_service() {
        SettingsStore(application).save(BoostSettings(enabled = false, percent = 250))
        val service = Robolectric.buildService(BoostTileService::class.java).create().get()
        service.onClick()
        assertTrue(SettingsStore(application).load().enabled)
        assertEquals(250, SettingsStore(application).load().percent)
        assertTrue(BoostState.current().enabled)
        assertEquals(250, BoostState.current().percent)
        val started = shadowOf(application).nextStartedService
        assertEquals(BoostService::class.java.name, started?.component?.className)
        assertEquals(BoostService.ACTION_START, started?.action)
        val tile = service.qsTile
        assertEquals(Tile.STATE_ACTIVE, tile?.state)
        assertEquals("250%", tile?.subtitle)
    }

    @Test
    fun click_in_cold_process_targets_enable_with_persisted_percent() {
        SettingsStore(application).save(BoostSettings(enabled = true, percent = 250))
        val service = Robolectric.buildService(BoostTileService::class.java).create().get()
        service.onClick()
        val started = shadowOf(application).nextStartedService
        assertEquals(BoostService.ACTION_START, started?.action)
        val tile = service.qsTile
        assertEquals(Tile.STATE_ACTIVE, tile?.state)
        assertEquals("250%", tile?.subtitle)
    }

    @Test
    fun click_when_state_enabled_disables_even_if_persisted_disabled() {
        SettingsStore(application).save(BoostSettings(enabled = false, percent = 200))
        BoostState.update { it.copy(enabled = true, status = EffectStatus.RUNNING) }
        val service = Robolectric.buildService(BoostTileService::class.java).create().get()
        service.onClick()
        assertFalse(SettingsStore(application).load().enabled)
        assertFalse(BoostState.current().enabled)
        assertEquals(EffectStatus.IDLE, BoostState.current().status)
        val started = shadowOf(application).nextStartedService
        assertEquals(BoostService::class.java.name, started?.component?.className)
        assertEquals(BoostService.ACTION_DISABLE, started?.action)
        val tile = service.qsTile
        assertEquals(Tile.STATE_INACTIVE, tile?.state)
        assertEquals("已关闭", tile?.subtitle)
    }

    @Test
    fun start_listening_shows_active_tile_with_percent_when_running() {
        BoostState.update { it.copy(enabled = true, percent = 200, status = EffectStatus.RUNNING) }
        val service = Robolectric.buildService(BoostTileService::class.java).create().get()
        service.onStartListening()
        val tile = service.qsTile
        assertNotNull(tile)
        assertEquals("OneAmp", tile?.label)
        assertEquals("200%", tile?.subtitle)
        assertEquals(Tile.STATE_ACTIVE, tile?.state)
    }

    @Test
    fun start_listening_shows_active_tile_when_enabled_and_idle() {
        BoostState.update { it.copy(enabled = true, percent = 200, status = EffectStatus.IDLE) }
        val service = Robolectric.buildService(BoostTileService::class.java).create().get()
        service.onStartListening()
        val tile = service.qsTile
        assertEquals("200%", tile?.subtitle)
        assertEquals(Tile.STATE_ACTIVE, tile?.state)
    }

    @Test
    fun start_listening_shows_inactive_tile_when_idle() {
        val service = Robolectric.buildService(BoostTileService::class.java).create().get()
        service.onStartListening()
        val tile = service.qsTile
        assertEquals("OneAmp", tile?.label)
        assertEquals("已关闭", tile?.subtitle)
        assertEquals(Tile.STATE_INACTIVE, tile?.state)
    }

    @Test
    fun start_listening_shows_unavailable_subtitle_when_error_even_if_enabled() {
        BoostState.update { it.copy(enabled = true, percent = 200, status = EffectStatus.ERROR) }
        val service = Robolectric.buildService(BoostTileService::class.java).create().get()
        service.onStartListening()
        val tile = service.qsTile
        assertEquals("不可用", tile?.subtitle)
        assertEquals(Tile.STATE_INACTIVE, tile?.state)
    }
}
