// [INPUT]: 依赖 Compose UI Test（createComposeRule、onNodeWithText、onAllNodesWithText、hasText、hasClickAction、assertIsSelected、assertIsNotSelected、assertIsNotEnabled、assertIsEnabled、performClick、SemanticsMatcher）与 SemanticsProperties、AndroidJUnit4、Robolectric @Config、MainScreen/crossedKeyLevel、BackgroundGuideState/Actions、BoostUiState/EffectStatus、EnginePreference、GainPolicy、UpdateUiState/UpdatePhase 与 UpdateErrorKind
// [OUTPUT]: 提供主界面测试：Hero 状态标签与主数字、滑杆 stateDescription、快捷档位 FilterChip 选中与回调、跨关键档触觉判定、放大状态文案（含 100% 无放大）、ERROR 出路按钮、engineName 空值显示「—」、设备卡按钮回调、更多设置弹层分组/已达成项禁用/引擎偏好切换回调，以及软件更新卡各阶段文案与按钮
// [POS]: app 界面状态文案单元测试。覆盖 02-MVP规格.md §6 与 03-自动更新规格.md §7 的文案表。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.liyifan.oneamp.core.EnginePreference
import com.liyifan.oneamp.core.GainPolicy
import com.liyifan.oneamp.core.UpdateErrorKind
import com.liyifan.oneamp.state.BoostUiState
import com.liyifan.oneamp.state.EffectStatus
import com.liyifan.oneamp.ui.theme.OneAmpTheme
import com.liyifan.oneamp.update.UpdatePhase
import com.liyifan.oneamp.update.UpdateUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "zh-rCN-w400dp-h800dp-xhdpi")
class MainScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun render(
        state: BoostUiState,
        updateState: UpdateUiState = UpdateUiState(currentVersionName = "0.1.0"),
        installPermissionGranted: Boolean = true,
        onPercentChange: (Int) -> Unit = {},
        onPercentChangeFinished: () -> Unit = {},
        onAddToQuickSettings: () -> Unit = {},
        backgroundGuide: BackgroundGuideState = BackgroundGuideState(),
        backgroundGuideActions: BackgroundGuideActions = BackgroundGuideActions(),
    ) {
        composeRule.setContent {
            OneAmpTheme {
                MainScreen(
                    state = state,
                    onPercentChange = onPercentChange,
                    onPercentChangeFinished = onPercentChangeFinished,
                    onEnabledChange = {},
                    updateState = updateState,
                    installPermissionGranted = installPermissionGranted,
                    onAddToQuickSettings = onAddToQuickSettings,
                    backgroundGuide = backgroundGuide,
                    backgroundGuideActions = backgroundGuideActions,
                )
            }
        }
    }

    @Test
    fun device_card_shows_add_to_quick_settings_button_and_invokes_callback() {
        var clicked = false
        render(idleBoost(), onAddToQuickSettings = { clicked = true })
        composeRule.onNodeWithText("添加到控制中心").performClick()
        assert(clicked)
    }

    private fun idleBoost(): BoostUiState = BoostUiState(
        enabled = false,
        percent = 100,
        effectiveMb = GainPolicy.mbFromPercent(100),
        status = EffectStatus.IDLE,
        outputDeviceName = "内置扬声器",
    )

    @Test
    fun device_card_shows_background_permissions_button_and_invokes_callback() {
        var clicked = false
        render(idleBoost(), backgroundGuideActions = BackgroundGuideActions(onOpenSheet = { clicked = true }))
        composeRule.onNodeWithText("后台与权限").performClick()
        assert(clicked)
    }

    @Test
    fun background_guide_sheet_shows_three_entries_and_invokes_actions() {
        var batteryClicked = false
        var detailsClicked = false
        var notificationClicked = false
        render(
            idleBoost(),
            backgroundGuide = BackgroundGuideState(
                visible = true,
                batteryOptimizationIgnored = false,
                notificationsGranted = false,
            ),
            backgroundGuideActions = BackgroundGuideActions(
                onRequestBatteryOptimization = { batteryClicked = true },
                onOpenAppDetails = { detailsClicked = true },
                onRequestNotificationPermission = { notificationClicked = true },
            ),
        )
        composeRule.onNodeWithText("电池优化").assertExists()
        composeRule.onNodeWithText("未允许").assertExists()
        composeRule.onNodeWithText("后台自启动").assertExists()
        composeRule.onNodeWithText("通知权限").assertExists()
        composeRule.onNodeWithText("未授权").assertExists()
        composeRule.onNodeWithText("去允许").performClick()
        composeRule.onNodeWithText("打开应用信息").performClick()
        composeRule.onNodeWithText("允许通知").performClick()
        assert(batteryClicked)
        assert(detailsClicked)
        assert(notificationClicked)
    }

    @Test
    fun empty_engine_name_shows_dash_placeholder() {
        render(idleBoost())
        composeRule.onNodeWithText("效果器").assertExists()
        composeRule.onNodeWithText("—").assertExists()
    }

    @Test
    fun enabled_at_100_percent_shows_flat_status_copy() {
        render(
            BoostUiState(
                enabled = true,
                percent = 100,
                effectiveMb = GainPolicy.mbFromPercent(100),
                status = EffectStatus.RUNNING,
                outputDeviceName = "内置扬声器",
            ),
        )
        composeRule.onNodeWithText("已开启 · 100% 无放大").assertExists()
    }

    @Test
    fun guide_sheet_disables_completed_battery_and_notification_actions() {
        render(
            idleBoost(),
            backgroundGuide = BackgroundGuideState(
                visible = true,
                batteryOptimizationIgnored = true,
                notificationsGranted = true,
            ),
        )
        composeRule.onNodeWithText("已允许").assertExists()
        composeRule.onNodeWithText("已授权").assertExists()
        composeRule.onNodeWithText("去允许").assertIsNotEnabled()
        composeRule.onNodeWithText("允许通知").assertIsNotEnabled()
        composeRule.onNodeWithText("打开应用信息").assertIsEnabled()
    }

    @Test
    fun more_settings_sheet_shows_groups_and_cycles_engine_preference() {
        var cycled = false
        render(
            idleBoost(),
            backgroundGuide = BackgroundGuideState(
                visible = true,
                enginePreference = EnginePreference.EQUALIZER,
            ),
            backgroundGuideActions = BackgroundGuideActions(onCycleEnginePreference = { cycled = true }),
        )
        composeRule.onNodeWithText("更多设置").assertExists()
        composeRule.onNodeWithText("排查").assertExists()
        composeRule.onNodeWithText("效果器引擎").assertExists()
        composeRule.onNodeWithText("Equalizer").assertExists()
        composeRule.onNodeWithText("切换").performClick()
        assert(cycled)
    }

    @Test
    fun auto_engine_preference_shows_auto_label() {
        render(
            idleBoost(),
            backgroundGuide = BackgroundGuideState(visible = true, enginePreference = EnginePreference.AUTO),
        )
        composeRule.onNodeWithText("自动").assertExists()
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
                engineName = "DynamicsProcessing",
            ),
        )
        composeRule.onAllNodesWithText("200%").assertCountEquals(2)
        composeRule.onNodeWithText("+6.0 dB").assertExists()
        composeRule.onNodeWithText("已开启").assertExists()
        composeRule.onNodeWithText("正在放大 · 后台常驻中").assertExists()
        composeRule.onNodeWithText("DynamicsProcessing").assertExists()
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
        composeRule.onAllNodesWithText("已暂停").assertCountEquals(2)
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

    @Test
    fun running_at_500_percent_shows_hero_level_and_db() {
        render(
            BoostUiState(
                enabled = true,
                percent = 500,
                effectiveMb = GainPolicy.mbFromPercent(500),
                status = EffectStatus.RUNNING,
                outputDeviceName = "内置扬声器",
                engineName = "DynamicsProcessing",
            ),
        )
        composeRule.onAllNodesWithText("500%").assertCountEquals(2)
        composeRule.onNodeWithText("+14.0 dB").assertExists()
        composeRule.onNodeWithText("已开启").assertExists()
        composeRule.onNodeWithText("正在放大 · 后台常驻中").assertExists()
    }

    @Test
    fun error_state_shows_unavailable_badge_and_switch_engine_button_opens_guide() {
        var opened = false
        render(
            BoostUiState(
                enabled = false,
                percent = 200,
                effectiveMb = GainPolicy.mbFromPercent(200),
                status = EffectStatus.ERROR,
                outputDeviceName = "内置扬声器",
            ),
            backgroundGuideActions = BackgroundGuideActions(onOpenSheet = { opened = true }),
        )
        composeRule.onNodeWithText("不可用").assertExists()
        composeRule.onNodeWithText("去更多设置切换引擎").performClick()
        assertTrue(opened)
    }

    @Test
    fun slider_exposes_current_percent_as_state_description() {
        render(idleBoost().copy(percent = 200))
        val matcher = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "200%")
        composeRule.onNode(matcher).assertExists()
    }

    @Test
    fun quick_level_chips_report_selected_state_and_click_reports_percent_then_finishes() {
        val changes = mutableListOf<Int>()
        var finished = 0
        render(
            idleBoost().copy(percent = 200),
            onPercentChange = { changes += it },
            onPercentChangeFinished = { finished++ },
        )
        for (level in listOf(100, 200, 300, 400, 500)) {
            composeRule.onNode(hasText("$level%") and hasClickAction()).assertExists()
        }
        composeRule.onNode(hasText("200%") and hasClickAction()).assertIsSelected()
        composeRule.onNode(hasText("400%") and hasClickAction()).assertIsNotSelected()
        composeRule.onNode(hasText("400%") and hasClickAction()).performClick()
        assertEquals(listOf(400), changes)
        assertEquals(1, finished)
    }

    @Test
    fun crossed_key_level_detects_only_crossings() {
        assertTrue(crossedKeyLevel(198, 202))
        assertTrue(crossedKeyLevel(202, 198))
        assertTrue(crossedKeyLevel(397, 400))
        assertTrue(crossedKeyLevel(501, 498))
        assertFalse(crossedKeyLevel(201, 203))
        assertFalse(crossedKeyLevel(100, 101))
        assertFalse(crossedKeyLevel(400, 400))
    }

    @Test
    fun update_idle_shows_current_version_and_check_button() {
        render(idleBoost(), UpdateUiState(currentVersionName = "0.1.0", phase = UpdatePhase.IDLE))
        composeRule.onNodeWithText("软件更新").assertExists()
        composeRule.onNodeWithText("当前版本 0.1.0").assertExists()
        composeRule.onNodeWithText("检查更新").assertExists()
    }

    @Test
    fun update_checking_shows_copy_and_disabled_button() {
        render(idleBoost(), UpdateUiState(currentVersionName = "0.1.0", phase = UpdatePhase.CHECKING))
        composeRule.onNodeWithText("正在检查…").assertExists()
        composeRule.onNodeWithText("检查更新").assertIsNotEnabled()
    }

    @Test
    fun update_available_shows_version_download_and_skip() {
        render(
            idleBoost(),
            UpdateUiState(
                currentVersionName = "0.1.0",
                phase = UpdatePhase.AVAILABLE,
                availableVersionName = "0.2.0",
            ),
        )
        composeRule.onNodeWithText("发现新版本 v0.2.0").assertExists()
        composeRule.onNodeWithText("下载更新").assertExists()
        composeRule.onNodeWithText("忽略此版本").assertExists()
    }

    @Test
    fun update_downloading_shows_percent_and_cancel() {
        render(
            idleBoost(),
            UpdateUiState(
                currentVersionName = "0.1.0",
                phase = UpdatePhase.DOWNLOADING,
                availableVersionName = "0.2.0",
                progress = 0.45f,
            ),
        )
        composeRule.onNodeWithText("正在下载 v0.2.0 · 45%").assertExists()
        composeRule.onNodeWithText("取消").assertExists()
    }

    @Test
    fun update_verifying_shows_verifying_copy() {
        render(
            idleBoost(),
            UpdateUiState(
                currentVersionName = "0.1.0",
                phase = UpdatePhase.VERIFYING,
                availableVersionName = "0.2.0",
            ),
        )
        composeRule.onNodeWithText("正在校验…").assertExists()
    }

    @Test
    fun update_ready_shows_install_or_allow_install_by_permission() {
        val readyState = UpdateUiState(
            currentVersionName = "0.1.0",
            phase = UpdatePhase.READY,
            availableVersionName = "0.2.0",
        )
        render(idleBoost(), readyState, installPermissionGranted = true)
        composeRule.onNodeWithText("安装更新").assertExists()
    }

    @Test
    fun update_ready_without_permission_shows_allow_install() {
        render(
            idleBoost(),
            UpdateUiState(
                currentVersionName = "0.1.0",
                phase = UpdatePhase.READY,
                availableVersionName = "0.2.0",
            ),
            installPermissionGranted = false,
        )
        composeRule.onNodeWithText("允许安装").assertExists()
        composeRule.onNodeWithText("安装更新").assertDoesNotExist()
    }

    @Test
    fun update_installing_external_shows_reopen_installer() {
        render(
            idleBoost(),
            UpdateUiState(
                currentVersionName = "0.1.0",
                phase = UpdatePhase.INSTALLING_EXTERNAL,
                availableVersionName = "0.2.0",
            ),
        )
        composeRule.onNodeWithText("已拉起系统安装器…").assertExists()
        composeRule.onNodeWithText("重新打开安装器").assertExists()
    }

    @Test
    fun update_error_shows_neutral_message_and_retry() {
        render(
            idleBoost(),
            UpdateUiState(
                currentVersionName = "0.1.0",
                phase = UpdatePhase.ERROR,
                availableVersionName = "0.2.0",
                errorKind = UpdateErrorKind.DOWNLOAD_FAILED,
            ),
        )
        composeRule.onNodeWithText("下载未能完成，请稍后再试").assertExists()
        composeRule.onNodeWithText("重试").assertExists()
    }
}
