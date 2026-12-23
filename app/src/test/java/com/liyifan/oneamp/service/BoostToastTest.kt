// [INPUT]: 依赖 JUnit、Robolectric（AndroidJUnit4/ApplicationProvider/@Config）、BoostToast 与 :core 的 ToastMessage、GainPolicy
// [OUTPUT]: 提供 Toast 文案映射测试：开启含百分比、关闭、不支持三条文案与 strings.xml 一致
// [POS]: app 切换反馈单元测试。覆盖 05-M4-体验修复.md D1/D3。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.service

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.liyifan.oneamp.core.GainPolicy
import com.liyifan.oneamp.core.ToastMessage
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "zh-rCN")
class BoostToastTest {
    private val application: Application = ApplicationProvider.getApplicationContext()

    @Test
    fun enabled_message_formats_percent() {
        val text = BoostToast.text(application, ToastMessage.ENABLED, 200)
        assertEquals("OneAmp 已开启 · 放大 ${GainPolicy.formatPercent(200)}", text)
    }

    @Test
    fun disabled_message_matches_spec() {
        assertEquals("OneAmp 已关闭", BoostToast.text(application, ToastMessage.DISABLED))
    }

    @Test
    fun unsupported_message_matches_spec() {
        assertEquals("OneAmp：本机不支持", BoostToast.text(application, ToastMessage.UNSUPPORTED))
    }
}
