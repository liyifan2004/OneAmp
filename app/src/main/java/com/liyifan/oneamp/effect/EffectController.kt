// [INPUT]: 依赖 android.media.audiofx.LoudnessEnhancer 与 android.util.Log
// [OUTPUT]: 提供 EffectException 与 EffectController：apply 创建并启用全局 LoudnessEnhancer(0) 并回读实际增益，updateGain 更新增益并回读，release 释放
// [POS]: app 效果器唯一封装。BoostService 独占调用它；构造、setTargetGain、setEnabled 任一步抛异常时释放并以 EffectException 上报（R3/R11）。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.effect

import android.media.audiofx.LoudnessEnhancer
import android.util.Log
import kotlin.math.roundToInt

class EffectException(message: String, cause: Throwable? = null) : Exception(message, cause)

class EffectController {
    private var enhancer: LoudnessEnhancer? = null

    @Suppress("TooGenericExceptionCaught")
    fun apply(mb: Int): Int {
        release()
        val created = createEnhancer()
        try {
            created.setTargetGain(mb)
            created.enabled = true
        } catch (error: RuntimeException) {
            // 平台 AudioEffect 以运行时异常报告不支持或未初始化。
            safeRelease(created)
            throw EffectException("启用全局响度增强失败", error)
        }
        enhancer = created
        return created.targetGain.roundToInt()
    }

    @Suppress("TooGenericExceptionCaught")
    fun updateGain(mb: Int): Int {
        val active = enhancer ?: throw EffectException("效果器尚未创建")
        try {
            active.setTargetGain(mb)
        } catch (error: RuntimeException) {
            // 平台 AudioEffect 以运行时异常报告不支持或未初始化。
            throw EffectException("更新全局增益失败", error)
        }
        return active.targetGain.roundToInt()
    }

    fun release() {
        enhancer?.let(::safeRelease)
        enhancer = null
    }

    @Suppress("TooGenericExceptionCaught")
    private fun createEnhancer(): LoudnessEnhancer = try {
        LoudnessEnhancer(GLOBAL_SESSION)
    } catch (error: RuntimeException) {
        // 平台 AudioEffect 以运行时异常报告会话无效或控制初始化失败。
        throw EffectException("创建全局响度增强效果器失败", error)
    }

    @Suppress("TooGenericExceptionCaught")
    private fun safeRelease(effect: LoudnessEnhancer) {
        try {
            effect.enabled = false
            effect.release()
        } catch (error: RuntimeException) {
            // 释放是尽力而为的清理；异常不覆盖正在上报的启用或更新失败。
            Log.w(TAG, "释放全局效果器失败", error)
        }
    }

    private companion object {
        const val GLOBAL_SESSION = 0
        const val TAG = "EffectController"
    }
}
