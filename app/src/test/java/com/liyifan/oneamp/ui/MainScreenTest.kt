// [INPUT]: 依赖 Compose UI Test（createComposeRule、onNodeWithText）、AndroidJUnit4、Robolectric @Config、MainScreen、BoostUiState/EffectStatus 与 GainPolicy
// [OUTPUT]: 提供主界面文案测试：开启时显示百分比/dB/后台状态，关闭时显示已暂停，错误时显示不支持文案
// [POS]: app 界面状态文案单元测试。覆盖 02-MVP规格.md §6 状态文案与 R10 数值显示。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.liyifan.oneamp.core.GainPolicy
import com.liyifan.oneamp.state.BoostUiState
import com.liyifan.oneamp.state.EffectStatus
import com.liyifan.oneamp.ui.theme.OneAmpTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "zh-rCN-w400dp-h800dp-xhdpi")
class MainScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun render(state: BoostUiState) {
        composeRule.setContent {
            OneAmpTheme {
                MainScreen(
                    state = state,
                    onPercentChange = {},
                    onPercentChangeFinished = {},
                    onEnabledChange = {},
                )
            }
        }
    }

    @Test
    fun running_state_shows_percent_db_and_running_status() {
        render(
            BoostUiState(
                enabled = true,
                percent = 200,
                effectiveMb = GainPolicy.mbFromPercent(200),
                status = EffectStatus.RUNNING,
                outputDeviceName = "内置扬声器",
            ),
        )
        composeRule.onNodeWithText("200%").assertExists()
        composeRule.onNodeWithText("+6.0 dB").assertExists()
        composeRule.onNodeWithText("正在放大 · 后台常驻中").assertExists()
        composeRule.onNodeWithText("LoudnessEnhancer").assertExists()
        composeRule.onNodeWithText("内置扬声器").assertExists()
    }

    @Test
    fun idle_state_shows_paused_and_preselected_level() {
        render(
            BoostUiState(
                enabled = false,
                percent = 100,
                effectiveMb = GainPolicy.mbFromPercent(100),
                status = EffectStatus.IDLE,
                outputDeviceName = "内置扬声器",
            ),
        )
        composeRule.onAllNodesWithText("100%").assertCountEquals(2)
        composeRule.onNodeWithText("+0.0 dB").assertExists()
        composeRule.onNodeWithText("已暂停").assertExists()
    }

    @Test
    fun error_state_shows_unsupported_message() {
        render(
            BoostUiState(
                enabled = false,
                percent = 200,
                effectiveMb = GainPolicy.mbFromPercent(200),
                status = EffectStatus.ERROR,
                outputDeviceName = "内置扬声器",
            ),
        )
        composeRule.onNodeWithText("本机不支持全局响度增强").assertExists()
    }
}
