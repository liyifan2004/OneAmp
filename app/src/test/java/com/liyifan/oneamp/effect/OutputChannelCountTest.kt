// [INPUT]: 依赖 JUnit 与同包的 OutputChannelCount
// [OUTPUT]: 提供输出设备声道数解析测试：空列表回退 2、取最大声道数、非正数回退 2
// [POS]: app 输出声道数纯规则单元测试。覆盖 05-M4-体验修复.md §I.2 第 2 条（DynamicsProcessing channelCount 回退 2）。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.effect

import org.junit.Assert.assertEquals
import org.junit.Test

class OutputChannelCountTest {
    @Test
    fun empty_devices_fall_back_to_two_channels() {
        assertEquals(2, OutputChannelCount.resolve(emptyList()))
    }

    @Test
    fun resolve_uses_largest_positive_channel_count() {
        val devices = listOf(intArrayOf(2), intArrayOf(6, 2), intArrayOf(1))
        assertEquals(6, OutputChannelCount.resolve(devices))
    }

    @Test
    fun resolve_ignores_non_positive_counts_and_falls_back() {
        val devices = listOf(intArrayOf(0, -1), intArrayOf())
        assertEquals(2, OutputChannelCount.resolve(devices))
    }
}
