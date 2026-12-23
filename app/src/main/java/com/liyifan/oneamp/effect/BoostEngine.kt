// [INPUT]: 无外部依赖（纯接口契约与引擎名常量）
// [OUTPUT]: 提供 BoostEngine 效果引擎契约（name / apply / updateGain / release）、EngineFactory 工厂函数接口、EngineState（engineName 与 effectiveMb）与引擎名常量
// [POS]: app 效果引擎抽象边界。EffectController 只依赖本契约做顺序探测与生命周期管理；具体平台引擎与测试 fake 都实现它。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.effect

interface BoostEngine {
    val name: String
    fun apply(percent: Int): Int
    fun updateGain(percent: Int): Int
    fun release()
}

fun interface EngineFactory {
    fun create(): BoostEngine
}

data class EngineState(
    val engineName: String,
    val effectiveMb: Int,
)

object EngineNames {
    const val DYNAMICS_PROCESSING = "DynamicsProcessing"
    const val EQUALIZER = "Equalizer"
    const val LOUDNESS_ENHANCER = "LoudnessEnhancer"
    const val DEFAULT = DYNAMICS_PROCESSING
}
