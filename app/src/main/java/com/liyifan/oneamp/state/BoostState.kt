// [INPUT]: 依赖 kotlinx.coroutines.flow 的 MutableStateFlow/StateFlow、:core 的 BoostSettings 与 GainPolicy、OutputDeviceName 的 FALLBACK 与 EngineNames.DEFAULT
// [OUTPUT]: 提供 EffectStatus 枚举、BoostUiState 界面状态数据类与 BoostState 进程内单例状态源（含 onChanged 变更钩子）
// [POS]: app 进程内状态唯一事实源（R9）。BoostService 写，MainActivity 与 MainScreen 读；不负责持久化。onChanged 由 OneAmpApplication 安装为磁贴刷新。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.state

import com.liyifan.oneamp.core.BoostSettings
import com.liyifan.oneamp.core.GainPolicy
import com.liyifan.oneamp.effect.EngineNames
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
    val engineName: String = EngineNames.DEFAULT,
)

object BoostState {
    private val mutableState = MutableStateFlow(BoostUiState())

    val state: StateFlow<BoostUiState> = mutableState.asStateFlow()

    // 每次 update / reset 后触发；OneAmpApplication.onCreate 挂载磁贴刷新。
    var onChanged: (() -> Unit)? = null

    fun current(): BoostUiState = mutableState.value

    fun update(transform: (BoostUiState) -> BoostUiState) {
        mutableState.update(transform)
        onChanged?.invoke()
    }

    fun reset(next: BoostUiState = BoostUiState()) {
        mutableState.value = next
        onChanged?.invoke()
    }
}
