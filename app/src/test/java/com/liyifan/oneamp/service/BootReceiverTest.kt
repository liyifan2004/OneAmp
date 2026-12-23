// [INPUT]: 依赖 JUnit、Robolectric（AndroidJUnit4/ApplicationProvider/Shadows）、BootReceiver、SettingsStore 与 BoostService
// [OUTPUT]: 提供 BootReceiver 测试：开机与应用更新广播在 enabled=true 时启动 BoostService，enabled=false 或无关广播不启动
// [POS]: app 系统广播入口单元测试。覆盖 02-MVP规格.md R6。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.service

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.liyifan.oneamp.core.BoostSettings
import com.liyifan.oneamp.data.SettingsStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BootReceiverTest {
    private val application: Application = ApplicationProvider.getApplicationContext()
    private val receiver = BootReceiver()

    @Before
    fun setUp() {
        shadowOf(application).clearStartedServices()
    }

    @Test
    fun boot_completed_starts_service_when_enabled() {
        SettingsStore(application).save(BoostSettings(enabled = true, percent = 200))
        receiver.onReceive(application, Intent(Intent.ACTION_BOOT_COMPLETED))
        val started = shadowOf(application).nextStartedService
        assertEquals(BoostService::class.java.name, started?.component?.className)
        assertEquals(BoostService.ACTION_START, started?.action)
    }

    @Test
    fun package_replaced_starts_service_when_enabled() {
        SettingsStore(application).save(BoostSettings(enabled = true, percent = 150))
        receiver.onReceive(application, Intent(Intent.ACTION_MY_PACKAGE_REPLACED))
        val started = shadowOf(application).nextStartedService
        assertEquals(BoostService::class.java.name, started?.component?.className)
    }

    @Test
    fun boot_completed_does_nothing_when_disabled() {
        SettingsStore(application).save(BoostSettings(enabled = false, percent = 200))
        receiver.onReceive(application, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertNull(shadowOf(application).nextStartedService)
    }

    @Test
    fun unrelated_action_is_ignored_even_when_enabled() {
        SettingsStore(application).save(BoostSettings(enabled = true, percent = 200))
        receiver.onReceive(application, Intent("com.example.UNRELATED"))
        assertNull(shadowOf(application).nextStartedService)
    }

    @Test
    fun receiver_context_is_usable() {
        val context: Context = application
        assertEquals(application.packageName, context.packageName)
    }
}
