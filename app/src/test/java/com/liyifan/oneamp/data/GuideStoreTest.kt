// [INPUT]: 依赖 JUnit、Robolectric（AndroidJUnit4/ApplicationProvider/@Config）与 GuideStore
// [OUTPUT]: 提供 GuideStore 测试：默认未弹过，标记后持久化为已弹过
// [POS]: app 引导持久化单元测试。覆盖 05-M4-体验修复.md E4。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class GuideStoreTest {
    private val application: Application = ApplicationProvider.getApplicationContext()

    @Test
    fun battery_guide_flag_defaults_to_false_and_persists_after_mark() {
        val store = GuideStore(application)
        store.markBatteryGuideShown()
        val reloaded = GuideStore(application)
        assertTrue(reloaded.isBatteryGuideShown())
    }

    @Test
    fun fresh_store_reports_not_shown() {
        // 独立 prefs 名称保证与 SettingsStore 互不影响；首次读取为 false。
        val store = GuideStore(application)
        assertFalse(store.isBatteryGuideShown())
    }
}
