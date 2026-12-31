// [INPUT]: 依赖 kotlin.math 的 log10、pow、roundToInt 与 java.util.Locale
// [OUTPUT]: 提供 GainPolicy：百分比范围夹取与步进、百分比与 mB / dB 互转、关键档磁吸、百分比与 dB 文案格式化
// [POS]: core 领域规则唯一事实源。:app 的 UI、服务与持久化只经由它换算增益；无状态、无 Android 依赖。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.core

import java.util.Locale
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

object GainPolicy {
    const val MIN_PERCENT = 100
    const val MAX_PERCENT = 500
    const val STEP_PERCENT = 5
    val KEY_LEVELS = listOf(100, 150, 200, 250, 300, 400, 500)

    private const val MB_PER_DECADE = 2000.0
    private const val DECIBELS_PER_DECADE = 20.0
    private const val UNIT_PERCENT = 100.0
    private const val DEFAULT_SNAP_THRESHOLD = 3
    private const val MILLIBELS_PER_DECIBEL = 100.0

    fun clampPercent(percent: Int): Int {
        val clamped = percent.coerceIn(MIN_PERCENT, MAX_PERCENT)
        val stepped = (clamped.toDouble() / STEP_PERCENT).roundToInt() * STEP_PERCENT
        return stepped.coerceIn(MIN_PERCENT, MAX_PERCENT)
    }

    fun mbFromPercent(percent: Int): Int = (MB_PER_DECADE * log10(percent / UNIT_PERCENT)).roundToInt()

    fun dbFromPercent(percent: Int): Float = (DECIBELS_PER_DECADE * log10(percent / UNIT_PERCENT)).toFloat()

    fun percentFromMb(mb: Int): Int = (UNIT_PERCENT * 10.0.pow(mb / MB_PER_DECADE)).roundToInt().let(::clampPercent)

    fun snapToKeyLevel(percent: Int, threshold: Int = DEFAULT_SNAP_THRESHOLD): Int {
        val nearest = KEY_LEVELS.minByOrNull { abs(it - percent) } ?: return percent
        return if (abs(nearest - percent) <= threshold) nearest else percent
    }

    fun formatPercent(percent: Int): String = "$percent%"

    fun formatDb(mb: Int): String = String.format(Locale.US, "%+.1f dB", mb / MILLIBELS_PER_DECIBEL)
}
