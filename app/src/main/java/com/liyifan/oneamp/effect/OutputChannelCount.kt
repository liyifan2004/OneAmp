// [INPUT]: 依赖 android.media.AudioManager 与 android.media.AudioDeviceInfo
// [OUTPUT]: 提供 OutputChannelCount：resolve 从各设备声道数数组取最大正值，否则回退 2；current 查询当前输出设备声道数
// [POS]: app 输出声道数纯规则。DynamicsProcessingEngine 用它填写 Config.Builder 的 channelCount，构造不依赖 Android 的 resolve 供单测。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.effect

import android.media.AudioDeviceInfo
import android.media.AudioManager

object OutputChannelCount {
    const val FALLBACK = 2

    fun resolve(counts: List<IntArray>): Int = counts.flatMap { it.toList() }.filter { it > 0 }.maxOrNull() ?: FALLBACK

    fun current(audioManager: AudioManager): Int {
        val devices: Array<AudioDeviceInfo> = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        return resolve(devices.map { device -> device.channelCounts })
    }
}
