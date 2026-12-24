// [INPUT]: 依赖 Compose UI Test（runComposeUiTest、StateRestorationTester、ExperimentalTestApi）、AndroidJUnit4、Robolectric @Config、rememberGuideSheetVisible 与 androidx.compose.runtime.MutableState
// [OUTPUT]: 提供引导弹层可见态在状态保存与恢复（旋转）后保留的测试
// [POS]: app 引导弹层可见态单元测试。覆盖 05-M4-体验修复.md §I.2 第 10 条（低-3）。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.ui

import androidx.compose.runtime.MutableState
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.StateRestorationTester
import androidx.compose.ui.test.runComposeUiTest
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class GuideSheetVisibilityTest {
    @OptIn(ExperimentalTestApi::class)
    @Test
    fun guide_sheet_visibility_survives_state_restoration() = runComposeUiTest {
        val tester = StateRestorationTester(this)
        lateinit var visible: MutableState<Boolean>
        tester.setContent {
            visible = rememberGuideSheetVisible()
        }
        runOnIdle { visible.value = true }
        tester.emulateSaveAndRestore()
        runOnIdle { assertTrue(visible.value) }
    }
}
