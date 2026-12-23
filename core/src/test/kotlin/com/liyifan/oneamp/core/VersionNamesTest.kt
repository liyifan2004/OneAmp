// [INPUT]: 依赖 JUnit 4 与 VersionNames
// [OUTPUT]: 提供 VersionNames 测试：去 v/V 与后缀归一化、三段数字逐位比较、非法输入返回 0
// [POS]: core 版本比较纯规则单元测试。覆盖 03-自动更新规格.md §2 的版本比较契约。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionNamesTest {
    @Test
    fun normalize_strips_prefix_v_and_suffixes() {
        assertEquals("0.1.0", VersionNames.normalize("v0.1.0"))
        assertEquals("0.1.0", VersionNames.normalize("V0.1.0"))
        assertEquals("0.1.0", VersionNames.normalize("0.1.0"))
        assertEquals("1.2.3", VersionNames.normalize("v1.2.3-beta.1"))
        assertEquals("1.2.3", VersionNames.normalize("1.2.3+build.7"))
        assertEquals("1.2.3", VersionNames.normalize("v1.2.3-rc.1+sha.abc"))
        assertEquals("2.0.0", VersionNames.normalize("  v2.0.0  "))
    }

    @Test
    fun compare_orders_three_numeric_segments() {
        assertTrue(VersionNames.compare("0.2.0", "0.1.0") > 0)
        assertTrue(VersionNames.compare("0.1.0", "0.2.0") < 0)
        assertEquals(0, VersionNames.compare("0.1.0", "v0.1.0"))
        assertTrue(VersionNames.compare("v0.1.10", "0.1.9") > 0)
        assertTrue(VersionNames.compare("0.10.0", "0.9.9") > 0)
        assertTrue(VersionNames.compare("1.0.0", "0.99.99") > 0)
        assertTrue(VersionNames.compare("0.1.1", "0.1.0") > 0)
    }

    @Test
    fun compare_ignores_prerelease_suffix() {
        assertEquals(0, VersionNames.compare("0.2.0-beta.1", "0.2.0"))
        assertTrue(VersionNames.compare("v0.2.0-rc.1", "0.1.0") > 0)
    }

    @Test
    fun compare_returns_zero_when_either_side_fails_to_parse() {
        assertEquals(0, VersionNames.compare(null, "0.1.0"))
        assertEquals(0, VersionNames.compare("0.1.0", null))
        assertEquals(0, VersionNames.compare(null, null))
        assertEquals(0, VersionNames.compare("", "0.1.0"))
        assertEquals(0, VersionNames.compare("1.0", "0.1.0"))
        assertEquals(0, VersionNames.compare("1.0.0.0", "0.1.0"))
        assertEquals(0, VersionNames.compare("v1.x.0", "0.1.0"))
        assertEquals(0, VersionNames.compare("latest", "0.1.0"))
        assertEquals(0, VersionNames.compare("1..0", "0.1.0"))
        assertEquals(0, VersionNames.compare("1.0.0", "not-a-version"))
    }
}
