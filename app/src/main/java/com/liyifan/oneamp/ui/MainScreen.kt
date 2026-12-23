// [INPUT]: 依赖 Compose Material3 官方组件与令牌、:core 的 GainPolicy、BoostUiState/EffectStatus 与 R.string
// [OUTPUT]: 提供无状态单页界面 MainScreen：主数字与 dB、放大倍数卡（Slider + 开关 + 状态文案）、设备信息卡
// [POS]: app 唯一页面。MainActivity 负责状态收集与回调接线，截图测试直接渲染它；只使用 M3 组件与令牌，无自定义颜色/字号/形状。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.liyifan.oneamp.R
import com.liyifan.oneamp.core.GainPolicy
import com.liyifan.oneamp.state.BoostUiState
import com.liyifan.oneamp.state.EffectStatus
import kotlin.math.roundToInt

@Composable
fun MainScreen(
    state: BoostUiState,
    onPercentChange: (Int) -> Unit,
    onPercentChangeFinished: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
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
            )
            Spacer(Modifier.height(16.dp))
            DeviceCard(state)
        }
    }
}

@Composable
private fun HeaderBlock(state: BoostUiState) {
    val colorScheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val isActive = state.enabled && state.status != EffectStatus.ERROR
    Text(
        text = stringResource(R.string.app_name),
        style = typography.titleSmall,
        color = colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(12.dp))
    Text(
        text = GainPolicy.formatPercent(state.percent),
        style = typography.displayLarge,
        color = if (isActive) colorScheme.primary else colorScheme.onSurface,
    )
    Text(
        text = GainPolicy.formatDb(GainPolicy.mbFromPercent(state.percent)),
        style = typography.titleMedium,
        color = colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun GainCard(
    state: BoostUiState,
    onPercentChange: (Int) -> Unit,
    onPercentChangeFinished: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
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
            Slider(
                value = state.percent.toFloat(),
                onValueChange = { value -> onPercentChange(value.roundToInt()) },
                valueRange = GainPolicy.MIN_PERCENT.toFloat()..GainPolicy.MAX_PERCENT.toFloat(),
                onValueChangeFinished = onPercentChangeFinished,
            )
            SliderBoundsRow()
            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(12.dp))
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
    }
}

@Composable
private fun SliderBoundsRow() {
    val colorScheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = GainPolicy.formatPercent(GainPolicy.MIN_PERCENT),
            style = typography.labelSmall,
            color = colorScheme.onSurfaceVariant,
        )
        Text(
            text = GainPolicy.formatPercent(GainPolicy.MAX_PERCENT),
            style = typography.labelSmall,
            color = colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DeviceCard(state: BoostUiState) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfoRow(
                label = stringResource(R.string.info_effect),
                value = stringResource(R.string.info_effect_value),
            )
            InfoRow(
                label = stringResource(R.string.info_output_device),
                value = state.outputDeviceName,
            )
        }
    }
}

@Composable
private fun statusText(state: BoostUiState): String = when {
    state.status == EffectStatus.ERROR -> stringResource(R.string.status_unsupported)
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
