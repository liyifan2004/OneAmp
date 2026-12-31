// [INPUT]: 依赖 Compose Material3 官方组件与令牌（含 ModalBottomSheet、FilterChip）、FlowRow、LocalView 触觉反馈、:core 的 GainPolicy/UpdateErrorKind/EnginePreference、BoostUiState/EffectStatus、EngineNames、UpdateUiState/UpdatePhase、BackgroundGuideState/Actions 与 R.string
// [OUTPUT]: 提供无状态单页界面 MainScreen：Hero（标题 + 状态标签 + 同基线的主数字与 dB）、放大倍数卡（100–500 滑杆含 stateDescription 与跨关键档触觉、100/200/300/400/500 FilterChip 快捷档位、开关与状态文案、ERROR 时「去更多设置切换引擎」）、设备信息卡（效果器显示 state.engineName，空值显示「—」）、按 visible 渲染的 M3 ModalBottomSheet「更多设置」（后台与权限 + 排查两组，已达成项按钮禁用，效果器引擎切换）、软件更新卡（按 UpdatePhase 渲染）
// [POS]: app 唯一页面。MainActivity 负责状态收集与回调接线，截图测试直接渲染它；只使用 M3 组件与令牌，无自定义颜色/字号/形状。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.liyifan.oneamp.R
import com.liyifan.oneamp.core.EnginePreference
import com.liyifan.oneamp.core.GainPolicy
import com.liyifan.oneamp.core.UpdateErrorKind
import com.liyifan.oneamp.effect.EngineNames
import com.liyifan.oneamp.state.BoostUiState
import com.liyifan.oneamp.state.EffectStatus
import com.liyifan.oneamp.update.UpdatePhase
import com.liyifan.oneamp.update.UpdateUiState
import kotlin.math.roundToInt

private const val PERCENT_SCALE = 100f
private const val MAX_PERCENT = 100
private const val FLAT_PERCENT = 100
private const val PRESET_CHIPS_PER_ROW = 3
private val QUICK_LEVELS = listOf(100, 200, 300, 400, 500)

@Composable
fun MainScreen(
    state: BoostUiState,
    onPercentChange: (Int) -> Unit,
    onPercentChangeFinished: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
    updateState: UpdateUiState,
    updateActions: UpdateActions = UpdateActions(),
    installPermissionGranted: Boolean = true,
    onAddToQuickSettings: () -> Unit = {},
    backgroundGuide: BackgroundGuideState = BackgroundGuideState(),
    backgroundGuideActions: BackgroundGuideActions = BackgroundGuideActions(),
) {
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
        ) {
            Spacer(Modifier.height(32.dp))
            HeaderBlock(state)
            Spacer(Modifier.height(24.dp))
            GainCard(
                state = state,
                onPercentChange = onPercentChange,
                onPercentChangeFinished = onPercentChangeFinished,
                onEnabledChange = onEnabledChange,
                onOpenBackgroundGuide = backgroundGuideActions.onOpenSheet,
            )
            Spacer(Modifier.height(16.dp))
            DeviceCard(
                state = state,
                onAddToQuickSettings = onAddToQuickSettings,
                onOpenBackgroundGuide = backgroundGuideActions.onOpenSheet,
            )
            Spacer(Modifier.height(16.dp))
            UpdateCard(
                state = updateState,
                actions = updateActions,
                installPermissionGranted = installPermissionGranted,
            )
            Spacer(Modifier.height(24.dp))
        }
    }
    if (backgroundGuide.visible) {
        BackgroundGuideSheet(
            state = backgroundGuide,
            actions = backgroundGuideActions,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BackgroundGuideSheet(
    state: BackgroundGuideState,
    actions: BackgroundGuideActions,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = actions.onDismissSheet, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.more_settings_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            SectionHeading(text = stringResource(R.string.background_permissions))
            GuideItem(
                title = stringResource(R.string.guide_battery_title),
                status = stringResource(
                    if (state.batteryOptimizationIgnored) {
                        R.string.guide_battery_allowed
                    } else {
                        R.string.guide_battery_denied
                    },
                ),
                actionLabel = stringResource(R.string.guide_battery_action),
                onAction = actions.onRequestBatteryOptimization,
                enabled = !state.batteryOptimizationIgnored,
            )
            GuideItem(
                title = stringResource(R.string.guide_autostart_title),
                status = stringResource(R.string.guide_autostart_hint),
                actionLabel = stringResource(R.string.guide_autostart_action),
                onAction = actions.onOpenAppDetails,
            )
            GuideItem(
                title = stringResource(R.string.guide_notification_title),
                status = stringResource(
                    if (state.notificationsGranted) {
                        R.string.guide_notification_granted
                    } else {
                        R.string.guide_notification_denied
                    },
                ),
                actionLabel = stringResource(R.string.guide_notification_action),
                onAction = actions.onRequestNotificationPermission,
                enabled = !state.notificationsGranted,
            )
            SectionHeading(text = stringResource(R.string.guide_group_debug))
            GuideItem(
                title = stringResource(R.string.engine_preference_title),
                status = enginePreferenceLabel(state.enginePreference),
                actionLabel = stringResource(R.string.engine_preference_cycle),
                onAction = actions.onCycleEnginePreference,
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun GuideItem(
    title: String,
    status: String,
    actionLabel: String,
    onAction: () -> Unit,
    enabled: Boolean = true,
) {
    val colorScheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = typography.titleMedium, color = colorScheme.onSurface)
            Text(text = status, style = typography.bodyMedium, color = colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = onAction, enabled = enabled) {
            Text(text = actionLabel)
        }
    }
}

@Composable
private fun enginePreferenceLabel(preference: EnginePreference): String = when (preference) {
    EnginePreference.AUTO -> stringResource(R.string.engine_preference_auto)
    EnginePreference.DYNAMICS_PROCESSING -> EngineNames.DYNAMICS_PROCESSING
    EnginePreference.EQUALIZER -> EngineNames.EQUALIZER
    EnginePreference.LOUDNESS_ENHANCER -> EngineNames.LOUDNESS_ENHANCER
}

@Composable
private fun HeaderBlock(state: BoostUiState) {
    val colorScheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val isActive = state.enabled && state.status != EffectStatus.ERROR
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = typography.titleLarge,
            color = colorScheme.onSurface,
        )
        Text(
            text = stateBadgeText(state),
            style = typography.labelLarge,
            color = when {
                state.status == EffectStatus.ERROR -> colorScheme.error
                isActive -> colorScheme.primary
                else -> colorScheme.onSurfaceVariant
            },
        )
    }
    Spacer(Modifier.height(16.dp))
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            text = GainPolicy.formatPercent(state.percent),
            style = typography.displayLarge,
            color = if (isActive) colorScheme.primary else colorScheme.onSurface,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = GainPolicy.formatDb(GainPolicy.mbFromPercent(state.percent)),
            style = typography.titleMedium,
            color = colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp),
        )
    }
}

@Composable
private fun stateBadgeText(state: BoostUiState): String = when {
    state.status == EffectStatus.ERROR -> stringResource(R.string.state_badge_unavailable)
    state.enabled -> stringResource(R.string.state_badge_enabled)
    else -> stringResource(R.string.status_paused)
}

@Composable
private fun GainCard(
    state: BoostUiState,
    onPercentChange: (Int) -> Unit,
    onPercentChangeFinished: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
    onOpenBackgroundGuide: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val isError = state.status == EffectStatus.ERROR
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = stringResource(R.string.section_gain),
                style = typography.titleMedium,
                color = colorScheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            PercentSlider(
                percent = state.percent,
                onPercentChange = onPercentChange,
                onPercentChangeFinished = onPercentChangeFinished,
            )
            Spacer(Modifier.height(4.dp))
            QuickLevelChips(
                percent = state.percent,
                onLevelSelect = { level ->
                    onPercentChange(level)
                    onPercentChangeFinished()
                },
            )
            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(12.dp))
            EnableRow(
                state = state,
                isError = isError,
                onEnabledChange = onEnabledChange,
            )
            if (isError) {
                TextButton(onClick = onOpenBackgroundGuide) {
                    Text(text = stringResource(R.string.switch_engine_action))
                }
            }
        }
    }
}

@Composable
private fun EnableRow(
    state: BoostUiState,
    isError: Boolean,
    onEnabledChange: (Boolean) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.switch_enable),
                style = typography.titleMedium,
                color = colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = statusText(state),
                style = typography.bodySmall,
                color = if (isError) colorScheme.error else colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = state.enabled && !isError,
            onCheckedChange = onEnabledChange,
            modifier = Modifier.semantics { role = Role.Switch },
        )
    }
}

@Suppress("TooGenericExceptionCaught", "SwallowedException")
@Composable
private fun PercentSlider(
    percent: Int,
    onPercentChange: (Int) -> Unit,
    onPercentChangeFinished: () -> Unit,
) {
    val view = LocalView.current
    var lastReportedPercent by remember(percent) { mutableStateOf(percent) }
    Slider(
        value = percent.toFloat(),
        onValueChange = { value ->
            val next = value.roundToInt()
            if (crossedKeyLevel(lastReportedPercent, next)) {
                try {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                } catch (error: RuntimeException) {
                    // 触觉反馈仅为锦上添花；设备不支持时静默，不能影响拖动。
                }
            }
            lastReportedPercent = next
            onPercentChange(next)
        },
        valueRange = GainPolicy.MIN_PERCENT.toFloat()..GainPolicy.MAX_PERCENT.toFloat(),
        onValueChangeFinished = onPercentChangeFinished,
        modifier = Modifier.semantics { stateDescription = GainPolicy.formatPercent(percent) },
    )
}

internal fun crossedKeyLevel(fromPercent: Int, toPercent: Int): Boolean {
    if (fromPercent == toPercent) return false
    val low = minOf(fromPercent, toPercent) + 1
    val high = maxOf(fromPercent, toPercent)
    return GainPolicy.KEY_LEVELS.any { level -> level in low..high }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickLevelChips(percent: Int, onLevelSelect: (Int) -> Unit) {
    FlowRow(
        maxItemsInEachRow = PRESET_CHIPS_PER_ROW,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (level in QUICK_LEVELS) {
            FilterChip(
                selected = percent == level,
                onClick = { onLevelSelect(level) },
                label = { Text(text = GainPolicy.formatPercent(level)) },
            )
        }
    }
}

@Composable
private fun DeviceCard(
    state: BoostUiState,
    onAddToQuickSettings: () -> Unit,
    onOpenBackgroundGuide: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfoRow(
                label = stringResource(R.string.info_effect),
                value = state.engineName.ifEmpty { stringResource(R.string.info_effect_none) },
            )
            InfoRow(
                label = stringResource(R.string.info_output_device),
                value = state.outputDeviceName,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onAddToQuickSettings) {
                    Text(text = stringResource(R.string.add_to_quick_settings))
                }
                TextButton(onClick = onOpenBackgroundGuide) {
                    Text(text = stringResource(R.string.background_permissions))
                }
            }
        }
    }
}

@Composable
private fun UpdateCard(
    state: UpdateUiState,
    actions: UpdateActions,
    installPermissionGranted: Boolean,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            UpdateSectionTitle()
            when (state.phase) {
                UpdatePhase.IDLE, UpdatePhase.UP_TO_DATE -> IdleUpdateRow(state, actions)
                UpdatePhase.CHECKING -> CheckingUpdateRow()
                UpdatePhase.AVAILABLE -> AvailableUpdateBlock(state, actions)
                UpdatePhase.DOWNLOADING -> DownloadingUpdateBlock(state, actions)
                UpdatePhase.VERIFYING -> VerifyingUpdateRow()
                UpdatePhase.READY -> ReadyUpdateRow(actions, installPermissionGranted)
                UpdatePhase.INSTALLING_EXTERNAL -> InstallingExternalBlock(actions)
                UpdatePhase.ERROR -> ErrorUpdateBlock(state, actions)
            }
        }
    }
}

@Composable
private fun UpdateSectionTitle() {
    Text(
        text = stringResource(R.string.update_section),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun IdleUpdateRow(state: UpdateUiState, actions: UpdateActions) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.update_current_version, state.currentVersionName),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = actions.onCheck) {
            Text(text = stringResource(R.string.update_check))
        }
    }
}

@Composable
private fun CheckingUpdateRow() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.update_checking),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = {}, enabled = false) {
            Text(text = stringResource(R.string.update_check))
        }
    }
}

@Composable
private fun AvailableUpdateBlock(state: UpdateUiState, actions: UpdateActions) {
    Text(
        text = stringResource(R.string.update_available, state.availableVersionName.orEmpty()),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = actions.onSkip) {
            Text(text = stringResource(R.string.update_skip))
        }
        Spacer(Modifier.width(8.dp))
        FilledTonalButton(onClick = actions.onDownload) {
            Text(text = stringResource(R.string.update_download))
        }
    }
}

@Composable
private fun DownloadingUpdateBlock(state: UpdateUiState, actions: UpdateActions) {
    val versionName = state.availableVersionName.orEmpty()
    val progress = state.progress
    val percent = progress?.let { value -> (value * PERCENT_SCALE).roundToInt().coerceIn(0, MAX_PERCENT) }
    Text(
        text = if (percent != null) {
            stringResource(R.string.update_downloading, versionName, percent)
        } else {
            stringResource(R.string.update_downloading_unknown, versionName)
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (progress != null) {
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth(),
        )
    } else {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        TextButton(onClick = actions.onCancel) {
            Text(text = stringResource(R.string.update_cancel))
        }
    }
}

@Composable
private fun VerifyingUpdateRow() {
    Text(
        text = stringResource(R.string.update_verifying),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ReadyUpdateRow(actions: UpdateActions, installPermissionGranted: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        FilledTonalButton(onClick = actions.onInstall) {
            Text(
                text = stringResource(
                    if (installPermissionGranted) R.string.update_install else R.string.update_allow_install,
                ),
            )
        }
    }
}

@Composable
private fun InstallingExternalBlock(actions: UpdateActions) {
    Text(
        text = stringResource(R.string.update_installing_external),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        TextButton(onClick = actions.onReopenInstaller) {
            Text(text = stringResource(R.string.update_reopen_installer))
        }
    }
}

@Composable
private fun ErrorUpdateBlock(state: UpdateUiState, actions: UpdateActions) {
    Text(
        text = updateErrorMessage(state.errorKind),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        TextButton(onClick = actions.onRetry) {
            Text(text = stringResource(R.string.update_retry))
        }
    }
}

@Composable
private fun updateErrorMessage(kind: UpdateErrorKind?): String = when (kind) {
    UpdateErrorKind.NETWORK -> stringResource(R.string.update_error_network)
    UpdateErrorKind.CHECK_FAILED, UpdateErrorKind.HTTP_PERMANENT -> stringResource(R.string.update_error_check)
    UpdateErrorKind.DOWNLOAD_FAILED -> stringResource(R.string.update_error_download)
    UpdateErrorKind.VERIFY_FAILED -> stringResource(R.string.update_error_verify)
    UpdateErrorKind.INSTALL_FAILED -> stringResource(R.string.update_error_install)
    null -> stringResource(R.string.update_error_generic)
}

@Composable
private fun statusText(state: BoostUiState): String = when {
    state.status == EffectStatus.ERROR -> stringResource(R.string.status_unsupported)
    state.enabled && state.percent == FLAT_PERCENT -> stringResource(R.string.status_flat)
    state.enabled && state.status == EffectStatus.RUNNING -> stringResource(R.string.status_running)
    else -> stringResource(R.string.status_paused)
}

@Composable
private fun InfoRow(label: String, value: String) {
    val colorScheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = typography.bodyMedium, color = colorScheme.onSurfaceVariant)
        Text(text = value, style = typography.bodyMedium, color = colorScheme.onSurface)
    }
}
