// [INPUT]: 依赖 android.util.Log、:core 的 EnginePreference、BoostEngine/EngineFactory/EngineState/EngineNames 与 DynamicsProcessingEngine/EqualizerEngine/LoudnessEnhancerEngine/OutputChannelCount
// [OUTPUT]: 提供 EffectException、EngineCandidate 与 EffectController：apply 按引擎偏好排序候选（非 AUTO 先试选定引擎，失败回退 AUTO 顺序），第一个构造+启用成功者生效并返回 EngineState；updateGain 更新当前引擎；release 释放；候选列表可注入便于单测
// [POS]: app 效果器唯一封装（05-M4规格 A1–A6、§J）。BoostService 独占调用它；同一时刻只挂一个引擎，切换与失败候选都先释放（R11）。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.effect

import android.util.Log
import com.liyifan.oneamp.core.EnginePreference

class EffectException(message: String, cause: Throwable? = null) : Exception(message, cause)

data class EngineCandidate(
    val preference: EnginePreference,
    val factory: EngineFactory,
)

class EffectController(
    private val candidates: List<EngineCandidate> = defaultCandidates(),
) {
    private var engine: BoostEngine? = null

    fun apply(percent: Int, preference: EnginePreference = EnginePreference.AUTO): EngineState {
        release()
        var lastError: RuntimeException? = null
        for (candidate in orderCandidates(preference)) {
            when (val attempt = tryEngine(candidate.factory, percent)) {
                is EngineAttempt.Applied -> {
                    engine = attempt.engine
                    return EngineState(attempt.engine.name, attempt.effectiveMb)
                }
                is EngineAttempt.Failed -> lastError = attempt.error
            }
        }
        throw EffectException("启用全局响度增强失败", lastError)
    }

    private fun orderCandidates(preference: EnginePreference): List<EngineCandidate> {
        if (preference == EnginePreference.AUTO) {
            return candidates
        }
        val preferred = candidates.firstOrNull { it.preference == preference } ?: return candidates
        return listOf(preferred) + candidates.filter { it.preference != preference }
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

        fun defaultCandidates(
            channelCount: () -> Int = { OutputChannelCount.FALLBACK },
        ): List<EngineCandidate> = listOf(
            EngineCandidate(EnginePreference.DYNAMICS_PROCESSING) { DynamicsProcessingEngine(channelCount) },
            EngineCandidate(EnginePreference.EQUALIZER) { EqualizerEngine() },
            EngineCandidate(EnginePreference.LOUDNESS_ENHANCER) { LoudnessEnhancerEngine() },
        )
    }
}
