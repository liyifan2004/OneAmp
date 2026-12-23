// [INPUT]: 依赖 JUnit 4 与 ProgressThrottle
// [OUTPUT]: 提供下载进度节流测试：首次必发、1% 变化或 1 秒间隔才发、force 必发、未知总长
// [POS]: app/update 进度节流纯规则单元测试。覆盖 03-自动更新规格.md §6 的进度节流规则。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressThrottleTest {
    @Test
    fun first_update_is_always_emitted() {
        val throttle = ProgressThrottle()
        assertTrue(throttle.shouldEmit(downloadedBytes = 0, totalBytes = 1000, nowMillis = 0))
    }

    @Test
    fun suppresses_updates_within_same_percent_and_window() {
        val throttle = ProgressThrottle()
        assertTrue(throttle.shouldEmit(1, 1000, 0))
        assertFalse(throttle.shouldEmit(2, 1000, 100))
        assertFalse(throttle.shouldEmit(5, 1000, 500))
        assertFalse(throttle.shouldEmit(9, 1000, 999))
    }

    @Test
    fun emits_when_percent_increases_by_at_least_one() {
        val throttle = ProgressThrottle()
        assertTrue(throttle.shouldEmit(0, 1000, 0))
        assertFalse(throttle.shouldEmit(5, 1000, 100))
        assertTrue(throttle.shouldEmit(10, 1000, 200))
        assertFalse(throttle.shouldEmit(15, 1000, 300))
        assertTrue(throttle.shouldEmit(20, 1000, 400))
    }

    @Test
    fun emits_after_one_second_even_without_percent_change() {
        val throttle = ProgressThrottle()
        assertTrue(throttle.shouldEmit(0, 2000, 0))
        assertFalse(throttle.shouldEmit(10, 2000, 999))
        assertTrue(throttle.shouldEmit(10, 2000, 1000))
        assertFalse(throttle.shouldEmit(10, 2000, 1500))
    }

    @Test
    fun force_emits_regardless_of_thresholds() {
        val throttle = ProgressThrottle()
        assertTrue(throttle.shouldEmit(0, 1000, 0))
        assertFalse(throttle.shouldEmit(5, 1000, 100))
        assertTrue(throttle.shouldEmit(5, 1000, 100, force = true))
    }

    @Test
    fun unknown_total_is_treated_as_zero_percent() {
        assertEquals(0, ProgressThrottle.percentOf(500, -1))
        assertEquals(0, ProgressThrottle.percentOf(500, 0))
        assertEquals(50, ProgressThrottle.percentOf(500, 1000))
        assertEquals(100, ProgressThrottle.percentOf(1200, 1000))
        assertEquals(0, ProgressThrottle.percentOf(-5, 1000))
    }

    @Test
    fun reset_clears_previous_emission() {
        val throttle = ProgressThrottle()
        assertTrue(throttle.shouldEmit(0, 1000, 0))
        assertFalse(throttle.shouldEmit(0, 1000, 10))
        throttle.reset()
        assertTrue(throttle.shouldEmit(0, 1000, 10))
    }
}
