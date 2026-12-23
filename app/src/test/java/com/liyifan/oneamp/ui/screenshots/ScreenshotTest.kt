// [INPUT]: 依赖 Compose UI Test（createComposeRule、onRoot、onNodeWithText/performClick）、AndroidJUnit4、Robolectric（@Config、@GraphicsMode）、Roborazzi（captureRoboImage）、OneAmpTheme、MainScreen、BackgroundGuideState、BoostUiState/EffectStatus、GainPolicy、UpdateUiState/UpdatePhase
// [OUTPUT]: 导出 ScreenshotTest：记录浅色/深色 × 开启 200%/关闭 100% 共 4 张主界面截图，软件更新卡 IDLE / AVAILABLE / DOWNLOADING 浅色 3 张，以及浅色后台与权限 bottom sheet 打开态 1 张
// [POS]: ui/screenshots 的 Roborazzi 截图测试。仅在 recordRoborazzi/verifyRoborazzi 任务下执行；图片输出到 app/src/test/screenshots。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.ui.screenshots

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.liyifan.oneamp.core.GainPolicy
import com.liyifan.oneamp.state.BoostUiState
import com.liyifan.oneamp.state.EffectStatus
import com.liyifan.oneamp.ui.BackgroundGuideState
import com.liyifan.oneamp.ui.MainScreen
import com.liyifan.oneamp.ui.theme.OneAmpTheme
import com.liyifan.oneamp.update.UpdatePhase
import com.liyifan.oneamp.update.UpdateUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "zh-rCN-w400dp-h800dp-xhdpi")
class ScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun enabledAt200() = BoostUiState(
        enabled = true,
        percent = 200,
        effectiveMb = GainPolicy.mbFromPercent(200),
        status = EffectStatus.RUNNING,
        outputDeviceName = "内置扬声器",
        engineName = "DynamicsProcessing",
    )

    private fun disabledAt100() = BoostUiState(
        enabled = false,
        percent = 100,
        effectiveMb = GainPolicy.mbFromPercent(100),
        status = EffectStatus.IDLE,
        outputDeviceName = "内置扬声器",
        engineName = "DynamicsProcessing",
    )

    private fun idleUpdate() = UpdateUiState(
        currentVersionName = "0.1.0",
        phase = UpdatePhase.IDLE,
    )

    private fun render(
        state: BoostUiState,
        updateState: UpdateUiState = idleUpdate(),
        backgroundGuide: BackgroundGuideState = BackgroundGuideState(),
    ) {
        composeRule.setContent {
            OneAmpTheme {
                MainScreen(
                    state = state,
                    onPercentChange = {},
                    onPercentChangeFinished = {},
                    onEnabledChange = {},
                    updateState = updateState,
                    backgroundGuide = backgroundGuide,
                )
            }
        }
    }

    @Test
    fun boost_on_200_light() {
        render(enabledAt200())
        composeRule.onRoot().captureRoboImage("boost_on_200_light.png")
    }

    @Test
    @Config(sdk = [34], qualifiers = "zh-rCN-w400dp-h800dp-night-xhdpi")
    fun boost_on_200_dark() {
        render(enabledAt200())
        composeRule.onRoot().captureRoboImage("boost_on_200_dark.png")
    }

    @Test
    fun boost_off_100_light() {
        render(disabledAt100())
        composeRule.onRoot().captureRoboImage("boost_off_100_light.png")
    }

    @Test
    @Config(sdk = [34], qualifiers = "zh-rCN-w400dp-h800dp-night-xhdpi")
    fun boost_off_100_dark() {
        render(disabledAt100())
        composeRule.onRoot().captureRoboImage("boost_off_100_dark.png")
    }

    @Test
    fun update_idle_light() {
        render(enabledAt200(), idleUpdate())
        composeRule.onRoot().captureRoboImage("update_idle_light.png")
    }

    @Test
    fun update_available_light() {
        render(
            enabledAt200(),
            UpdateUiState(
                currentVersionName = "0.1.0",
                phase = UpdatePhase.AVAILABLE,
                availableVersionName = "0.2.0",
            ),
        )
        composeRule.onRoot().captureRoboImage("update_available_light.png")
    }

    @Test
    fun update_downloading_light() {
        render(
            enabledAt200(),
            UpdateUiState(
                currentVersionName = "0.1.0",
                phase = UpdatePhase.DOWNLOADING,
                availableVersionName = "0.2.0",
                progress = 0.45f,
            ),
        )
        composeRule.onRoot().captureRoboImage("update_downloading_light.png")
    }

    @Test
    fun background_guide_light() {
        render(
            enabledAt200(),
            backgroundGuide = BackgroundGuideState(
                visible = true,
                batteryOptimizationIgnored = false,
                notificationsGranted = false,
            ),
        )
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("background_guide_light.png")
    }
}
