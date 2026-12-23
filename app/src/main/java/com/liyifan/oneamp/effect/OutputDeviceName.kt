// [INPUT]: 依赖 android.media.AudioManager 与 android.media.AudioDeviceInfo
// [OUTPUT]: 提供 OutputDeviceName：按蓝牙 A2DP、蓝牙 SCO、有线耳机、耳麦、USB 耳麦优先级解析输出设备名，否则回退「内置扬声器」
// [POS]: app 输出设备命名纯规则（R9）。BoostService 与 BoostCommands 只通过 current 查询；resolve 为无 Android 依赖的纯函数供单测。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.effect

import android.media.AudioDeviceInfo
import android.media.AudioManager

data class OutputDevice(
    val type: Int,
    val productName: String,
)

object OutputDeviceName {
    const val FALLBACK = "内置扬声器"

    private val PRIORITY_TYPES = listOf(
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_USB_HEADSET,
    )

    fun resolve(devices: List<OutputDevice>): String {
        for (type in PRIORITY_TYPES) {
            val match = devices.firstOrNull { it.type == type && it.productName.isNotBlank() }
            if (match != null) {
                return match.productName
            }
        }
        return FALLBACK
    }

    fun current(audioManager: AudioManager): String {
        val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).map { device ->
            OutputDevice(type = device.type, productName = device.productName?.toString().orEmpty())
        }
        return resolve(devices)
    }
}
