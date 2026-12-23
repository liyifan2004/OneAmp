// [INPUT]: 依赖 android.media.audiofx.LoudnessEnhancer 与 :core 的 GainPolicy.mbFromPercent
// [OUTPUT]: 提供 LoudnessEnhancerEngine：session 0 的 LoudnessEnhancer，setTargetGain(mbFromPercent(percent))，percent>100 时 enabled=true，回读 targetGain 为 effectiveMb
// [POS]: app 兜底增益引擎（05-M4规格 A）。前两者不可用时保持现状的响度补偿路径。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.effect

import android.media.audiofx.LoudnessEnhancer
import android.util.Log
import com.liyifan.oneamp.core.GainPolicy
import kotlin.math.roundToInt

class LoudnessEnhancerEngine : BoostEngine {
    override val name: String = EngineNames.LOUDNESS_ENHANCER
    private var effect: LoudnessEnhancer? = null

    @Suppress("TooGenericExceptionCaught")
    override fun apply(percent: Int): Int {
        val created = LoudnessEnhancer(GLOBAL_SESSION)
        try {
            created.setTargetGain(GainPolicy.mbFromPercent(percent))
            created.enabled = percent > FLAT_PERCENT
        } catch (error: RuntimeException) {
            safeRelease(created)
            throw error
        }
        effect = created
        return created.targetGain.roundToInt()
    }

    override fun updateGain(percent: Int): Int {
        val active = effect ?: error("LoudnessEnhancer 尚未创建")
        active.setTargetGain(GainPolicy.mbFromPercent(percent))
        active.enabled = percent > FLAT_PERCENT
        return active.targetGain.roundToInt()
    }

    override fun release() {
        val active = effect ?: return
        effect = null
        safeRelease(active)
    }

    @Suppress("TooGenericExceptionCaught")
    private fun safeRelease(effector: LoudnessEnhancer) {
        try {
            effector.enabled = false
            effector.release()
        } catch (error: RuntimeException) {
            // 释放是尽力而为的清理；异常不覆盖正在上报的启用失败。
            Log.w(TAG, "释放 LoudnessEnhancer 失败", error)
        }
    }

    private companion object {
        const val GLOBAL_SESSION = 0
        const val FLAT_PERCENT = 100
        const val TAG = "LoudnessEnhancerEngine"
    }
}
