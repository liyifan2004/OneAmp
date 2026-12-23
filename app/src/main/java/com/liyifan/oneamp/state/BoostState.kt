// [INPUT]: 依赖 kotlinx.coroutines.flow 的 MutableStateFlow/StateFlow、:core 的 GainPolicy、OutputDeviceName 的 FALLBACK
// [OUTPUT]: 提供 EffectStatus 枚举、BoostUiState 界面状态数据类与 BoostState 进程内单例状态源
// [POS]: app 进程内状态唯一事实源（R9）。BoostService 写，MainActivity 与 MainScreen 读；不负责持久化。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.state

import com.liyifan.oneamp.core.BoostSettings
import com.liyifan.oneamp.core.GainPolicy
import com.liyifan.oneamp.effect.OutputDeviceName
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class EffectStatus { IDLE, RUNNING, ERROR }

data class BoostUiState(
    val enabled: Boolean = false,
    val percent: Int = BoostSettings().percent,
    val effectiveMb: Int = GainPolicy.mbFromPercent(BoostSettings().percent),
    val status: EffectStatus = EffectStatus.IDLE,
    val outputDeviceName: String = OutputDeviceName.FALLBACK,
)

object BoostState {
    private val mutableState = MutableStateFlow(BoostUiState())

    val state: StateFlow<BoostUiState> = mutableState.asStateFlow()

    fun current(): BoostUiState = mutableState.value

    fun update(transform: (BoostUiState) -> BoostUiState) {
        mutableState.update(transform)
    }

    fun reset(next: BoostUiState = BoostUiState()) {
        mutableState.value = next
    }
}
