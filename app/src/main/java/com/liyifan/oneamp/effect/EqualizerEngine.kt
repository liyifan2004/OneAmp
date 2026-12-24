// [INPUT]: 依赖 android.media.audiofx.Equalizer、android.util.Log 与 :core 的 GainPolicy.dbFromPercent/mbFromPercent
// [OUTPUT]: 提供 equalizerBandTargetMillibels 纯规则（无正增益能力时抛 IllegalStateException）与 EqualizerEngine：session 0 的 Equalizer，所有频段设到目标 mB，percent>100 时 enabled=true
// [POS]: app 次选增益引擎（05-M4规格 A、§I.2 第 7 条）。DynamicsProcessing 不可用时把整体电平抬到 dB 目标；无正增益能力时抛异常让 EffectController 回退下一引擎。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.effect

import android.media.audiofx.Equalizer
import android.util.Log
import com.liyifan.oneamp.core.GainPolicy
import kotlin.math.roundToInt

internal fun equalizerBandTargetMillibels(gainDb: Float, minLevelMb: Int, maxLevelMb: Int, bandCount: Int): Int {
    if (gainDb > 0f && (maxLevelMb <= 0 || bandCount <= 0)) {
        error("Equalizer 无正增益能力")
    }
    val target = (gainDb * MILLIBELS_PER_DECIBEL).roundToInt().coerceIn(minLevelMb, maxLevelMb)
    if (gainDb > 0f && target <= 0) {
        error("Equalizer 无正增益能力")
    }
    return target
}

private const val MILLIBELS_PER_DECIBEL = 100.0

class EqualizerEngine : BoostEngine {
    override val name: String = EngineNames.EQUALIZER
    private var effect: Equalizer? = null

    @Suppress("TooGenericExceptionCaught")
    override fun apply(percent: Int): Int {
        val created = Equalizer(PRIORITY, GLOBAL_SESSION)
        try {
            applyLevels(created, GainPolicy.dbFromPercent(percent))
            created.enabled = percent > FLAT_PERCENT
        } catch (error: RuntimeException) {
            safeRelease(created)
            throw error
        }
        effect = created
        return GainPolicy.mbFromPercent(percent)
    }

    override fun updateGain(percent: Int): Int {
        val active = effect ?: error("Equalizer 尚未创建")
        applyLevels(active, GainPolicy.dbFromPercent(percent))
        active.enabled = percent > FLAT_PERCENT
        return GainPolicy.mbFromPercent(percent)
    }

    override fun release() {
        val active = effect ?: return
        effect = null
        safeRelease(active)
    }

    private fun applyLevels(equalizer: Equalizer, gainDb: Float) {
        val range = equalizer.bandLevelRange
        val bands = equalizer.numberOfBands.toInt()
        val target = equalizerBandTargetMillibels(gainDb, range[0].toInt(), range[1].toInt(), bands)
        for (band in 0 until bands) {
            equalizer.setBandLevel(band.toShort(), target.toShort())
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private fun safeRelease(equalizer: Equalizer) {
        try {
            equalizer.enabled = false
            equalizer.release()
        } catch (error: RuntimeException) {
            // 释放是尽力而为的清理；异常不覆盖正在上报的启用失败。
            Log.w(TAG, "释放 Equalizer 失败", error)
        }
    }

    private companion object {
        const val PRIORITY = 0
        const val GLOBAL_SESSION = 0
        const val FLAT_PERCENT = 100
        const val TAG = "EqualizerEngine"
    }
}
