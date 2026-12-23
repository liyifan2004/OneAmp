// [INPUT]: 依赖 android.util.Log、BoostEngine/EngineFactory/EngineState/EngineNames 与 DynamicsProcessingEngine/EqualizerEngine/LoudnessEnhancerEngine
// [OUTPUT]: 提供 EffectException 与 EffectController：apply 按 DynamicsProcessing → Equalizer → LoudnessEnhancer 顺序探测，第一个构造+启用成功者生效并返回 EngineState；updateGain 更新当前引擎；release 释放；构造可注入虚拟工厂便于单测探测顺序
// [POS]: app 效果器唯一封装（05-M4规格 A1–A6）。BoostService 独占调用它；同一时刻只挂一个引擎，切换与失败候选都先释放（R11）。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.effect

import android.util.Log

class EffectException(message: String, cause: Throwable? = null) : Exception(message, cause)

class EffectController(
    private val factories: List<EngineFactory> = defaultFactories(),
) {
    private var engine: BoostEngine? = null

    fun apply(percent: Int): EngineState {
        release()
        var lastError: RuntimeException? = null
        for (factory in factories) {
            when (val attempt = tryEngine(factory, percent)) {
                is EngineAttempt.Applied -> {
                    engine = attempt.engine
                    return EngineState(attempt.engine.name, attempt.effectiveMb)
                }
                is EngineAttempt.Failed -> lastError = attempt.error
            }
        }
        throw EffectException("启用全局响度增强失败", lastError)
    }

    @Suppress("TooGenericExceptionCaught")
    private fun tryEngine(factory: EngineFactory, percent: Int): EngineAttempt {
        val candidate = try {
            factory.create()
        } catch (error: RuntimeException) {
            // 平台效果器以运行时异常报告不支持或会话无效；继续探测下一个引擎。
            return EngineAttempt.Failed(error)
        }
        return try {
            EngineAttempt.Applied(candidate, candidate.apply(percent))
        } catch (error: RuntimeException) {
            safeRelease(candidate)
            EngineAttempt.Failed(error)
        }
    }

    @Suppress("TooGenericExceptionCaught")
    fun updateGain(percent: Int): Int {
        val active = engine ?: throw EffectException("效果器尚未创建")
        return try {
            active.updateGain(percent)
        } catch (error: RuntimeException) {
            throw EffectException("更新全局增益失败", error)
        }
    }

    @Suppress("TooGenericExceptionCaught")
    fun release() {
        val active = engine ?: return
        engine = null
        try {
            active.release()
        } catch (error: RuntimeException) {
            // 释放是尽力而为的清理；异常不覆盖后续探测或上报。
            Log.w(TAG, "释放全局效果器失败", error)
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private fun safeRelease(candidate: BoostEngine) {
        try {
            candidate.release()
        } catch (error: RuntimeException) {
            Log.w(TAG, "释放候选效果器失败", error)
        }
    }

    private sealed interface EngineAttempt {
        data class Applied(val engine: BoostEngine, val effectiveMb: Int) : EngineAttempt
        data class Failed(val error: RuntimeException) : EngineAttempt
    }

    companion object {
        private const val TAG = "EffectController"

        fun defaultFactories(): List<EngineFactory> = listOf(
            EngineFactory { DynamicsProcessingEngine() },
            EngineFactory { EqualizerEngine() },
            EngineFactory { LoudnessEnhancerEngine() },
        )
    }
}
