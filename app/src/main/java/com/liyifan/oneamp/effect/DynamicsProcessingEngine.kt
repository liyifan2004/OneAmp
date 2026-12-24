// [INPUT]: 依赖 android.media.audiofx.DynamicsProcessing 的 Config/Builder/Limiter、:core 的 GainPolicy.dbFromPercent/mbFromPercent 与 OutputChannelCount.FALLBACK
// [OUTPUT]: 提供 DynamicsProcessingEngine：session 0 的 DynamicsProcessing，Config.Builder 传真实声道数（回退 2）并 setPreferredFrameDuration(10f)，inputGain = dbFromPercent(percent)，开启 limiter（-1 dB / 1 ms / 60 ms / ratio 10），关 preEq/mbc/postEq；apply 失败释放已创建 effect
// [POS]: app 首选增益引擎（05-M4规格 A、§I.2 第 2/3 条）。增益变化用 setInputGainAllChannelsTo 在线更新；percent=100 时 enabled=false。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.effect

import android.media.audiofx.DynamicsProcessing
import android.util.Log
import com.liyifan.oneamp.core.GainPolicy

class DynamicsProcessingEngine(
    private val channelCount: () -> Int = { OutputChannelCount.FALLBACK },
) : BoostEngine {
    override val name: String = EngineNames.DYNAMICS_PROCESSING
    private var effect: DynamicsProcessing? = null

    @Suppress("TooGenericExceptionCaught")
    override fun apply(percent: Int): Int {
        val config = buildConfig(GainPolicy.dbFromPercent(percent), percent > FLAT_PERCENT)
        val created = DynamicsProcessing(PRIORITY, GLOBAL_SESSION, config)
        try {
            created.enabled = percent > FLAT_PERCENT
        } catch (error: RuntimeException) {
            safeRelease(created)
            throw error
        }
        effect = created
        return GainPolicy.mbFromPercent(percent)
    }

    override fun updateGain(percent: Int): Int {
        val active = effect ?: error("DynamicsProcessing 尚未创建")
        active.setInputGainAllChannelsTo(GainPolicy.dbFromPercent(percent))
        active.enabled = percent > FLAT_PERCENT
        return GainPolicy.mbFromPercent(percent)
    }

    override fun release() {
        val active = effect ?: return
        effect = null
        safeRelease(active)
    }

    private fun buildConfig(gainDb: Float, enabled: Boolean): DynamicsProcessing.Config {
        val limiter = DynamicsProcessing.Limiter(
            true,
            enabled,
            LINK_GROUP,
            LIMITER_ATTACK_MS,
            LIMITER_RELEASE_MS,
            LIMITER_RATIO,
            LIMITER_THRESHOLD_DB,
            LIMITER_POST_GAIN_DB,
        )
        return DynamicsProcessing.Config.Builder(
            VARIANT,
            resolvedChannelCount(),
            false,
            0,
            false,
            0,
            false,
            0,
            true,
        )
            .setPreferredFrameDuration(FRAME_DURATION_MS)
            .setLimiterAllChannelsTo(limiter)
            .setInputGainAllChannelsTo(gainDb)
            .build()
    }

    private fun resolvedChannelCount(): Int = channelCount().takeIf { it > 0 } ?: OutputChannelCount.FALLBACK

    @Suppress("TooGenericExceptionCaught")
    private fun safeRelease(active: DynamicsProcessing) {
        try {
            active.enabled = false
            active.release()
        } catch (error: RuntimeException) {
            // 释放是尽力而为的清理；异常不覆盖正在上报的启用失败。
            Log.w(TAG, "释放 DynamicsProcessing 失败", error)
        }
    }

    private companion object {
        const val PRIORITY = 0
        const val GLOBAL_SESSION = 0
        const val VARIANT = DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION
        const val FRAME_DURATION_MS = 10f
        const val LINK_GROUP = 0
        const val LIMITER_ATTACK_MS = 1f
        const val LIMITER_RELEASE_MS = 60f
        const val LIMITER_RATIO = 10f
        const val LIMITER_THRESHOLD_DB = -1f
        const val LIMITER_POST_GAIN_DB = 0f
        const val FLAT_PERCENT = 100
        const val TAG = "DynamicsProcessingEngine"
    }
}
