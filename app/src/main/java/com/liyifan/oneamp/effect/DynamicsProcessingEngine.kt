// [INPUT]: 依赖 android.media.audiofx.DynamicsProcessing 的 Config/Builder/Limiter 与 :core 的 GainPolicy.dbFromPercent/mbFromPercent
// [OUTPUT]: 提供 DynamicsProcessingEngine：session 0 的 DynamicsProcessing，inputGain = dbFromPercent(percent)，开启 limiter（-1 dB / 1 ms / 60 ms / ratio 10），关 preEq/mbc/postEq
// [POS]: app 首选增益引擎（05-M4规格 A）。增益变化用 setInputGainAllChannelsTo 在线更新；percent=100 时 enabled=false。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.effect

import android.media.audiofx.DynamicsProcessing
import com.liyifan.oneamp.core.GainPolicy

class DynamicsProcessingEngine : BoostEngine {
    override val name: String = EngineNames.DYNAMICS_PROCESSING
    private var effect: DynamicsProcessing? = null

    override fun apply(percent: Int): Int {
        val config = buildConfig(GainPolicy.dbFromPercent(percent), percent > FLAT_PERCENT)
        val created = DynamicsProcessing(PRIORITY, GLOBAL_SESSION, config)
        created.enabled = percent > FLAT_PERCENT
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
        active.enabled = false
        active.release()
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
            FRAME_DURATION_US,
            false,
            0,
            false,
            0,
            false,
            0,
            true,
        )
            .setLimiterAllChannelsTo(limiter)
            .setInputGainAllChannelsTo(gainDb)
            .build()
    }

    private companion object {
        const val PRIORITY = 0
        const val GLOBAL_SESSION = 0
        const val VARIANT = DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION
        const val FRAME_DURATION_US = 10_000
        const val LINK_GROUP = 0
        const val LIMITER_ATTACK_MS = 1f
        const val LIMITER_RELEASE_MS = 60f
        const val LIMITER_RATIO = 10f
        const val LIMITER_THRESHOLD_DB = -1f
        const val LIMITER_POST_GAIN_DB = 0f
        const val FLAT_PERCENT = 100
    }
}
