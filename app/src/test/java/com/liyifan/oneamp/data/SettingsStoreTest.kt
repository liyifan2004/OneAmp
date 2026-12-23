// [INPUT]: 依赖 JUnit、Robolectric（AndroidJUnit4/ApplicationProvider）、SettingsStore 与 BoostSettings
// [OUTPUT]: 提供 SettingsStore 测试：默认值、保存后读回、跨实例持久化与存量非法文本回退默认
// [POS]: app 持久化边界单元测试。验证 SettingsStore 与 BoostSettingsCodec 的接入契约。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.liyifan.oneamp.core.BoostSettings
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SettingsStoreTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun load_returns_defaults_when_nothing_saved() {
        assertEquals(BoostSettings(enabled = false, percent = 200), SettingsStore(context).load())
    }

    @Test
    fun save_then_load_round_trips() {
        val store = SettingsStore(context)
        store.save(BoostSettings(enabled = true, percent = 250))
        assertEquals(BoostSettings(enabled = true, percent = 250), store.load())
    }

    @Test
    fun saved_settings_survive_new_store_instance() {
        SettingsStore(context).save(BoostSettings(enabled = true, percent = 150))
        assertEquals(BoostSettings(enabled = true, percent = 150), SettingsStore(context).load())
    }

    @Test
    fun corrupt_stored_text_falls_back_to_defaults() {
        val preferences = context.getSharedPreferences("oneamp_settings", Context.MODE_PRIVATE)
        preferences.edit().putString("boost_settings", "broken").apply()
        assertEquals(BoostSettings(enabled = false, percent = 200), SettingsStore(context).load())
    }
}
