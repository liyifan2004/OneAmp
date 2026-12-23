// [INPUT]: 依赖 JUnit 4、android.media.AudioDeviceInfo 类型常量与 OutputDeviceName/OutputDevice
// [OUTPUT]: 提供输出设备名解析规则测试：蓝牙优先于有线与 USB、同级取首个、无匹配回退内置扬声器、空白名称跳过
// [POS]: app 平台纯规则单元测试。覆盖 02-MVP规格.md R9 的 outputDeviceName 判定。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.effect

import android.media.AudioDeviceInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class OutputDeviceNameTest {
    @Test
    fun resolve_returns_builtin_speaker_when_no_match() {
        val devices = listOf(OutputDevice(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, "Speaker"))
        assertEquals("内置扬声器", OutputDeviceName.resolve(devices))
    }

    @Test
    fun resolve_returns_empty_fallback_when_no_devices() {
        assertEquals("内置扬声器", OutputDeviceName.resolve(emptyList()))
    }

    @Test
    fun resolve_prefers_bluetooth_a2dp_over_wired_and_usb() {
        val devices = listOf(
            OutputDevice(AudioDeviceInfo.TYPE_USB_HEADSET, "USB DAC"),
            OutputDevice(AudioDeviceInfo.TYPE_WIRED_HEADPHONES, "有线耳机"),
            OutputDevice(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, "AirPods"),
        )
        assertEquals("AirPods", OutputDeviceName.resolve(devices))
    }

    @Test
    fun resolve_orders_bluetooth_sco_then_wired_then_usb() {
        val wiredVsUsb = listOf(
            OutputDevice(AudioDeviceInfo.TYPE_USB_HEADSET, "USB DAC"),
            OutputDevice(AudioDeviceInfo.TYPE_WIRED_HEADSET, "耳麦"),
        )
        assertEquals("耳麦", OutputDeviceName.resolve(wiredVsUsb))

        val scoVsWired = listOf(
            OutputDevice(AudioDeviceInfo.TYPE_BLUETOOTH_SCO, "通话蓝牙"),
            OutputDevice(AudioDeviceInfo.TYPE_WIRED_HEADPHONES, "有线耳机"),
        )
        assertEquals("通话蓝牙", OutputDeviceName.resolve(scoVsWired))
    }

    @Test
    fun resolve_skips_blank_product_name() {
        val devices = listOf(
            OutputDevice(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, "  "),
            OutputDevice(AudioDeviceInfo.TYPE_WIRED_HEADPHONES, "有线耳机"),
        )
        assertEquals("有线耳机", OutputDeviceName.resolve(devices))
    }
}
