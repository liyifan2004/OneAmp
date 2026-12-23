// [INPUT]: 依赖 JUnit 4 与 ReleaseLocation
// [OUTPUT]: 提供 ReleaseLocation 测试：绝对 URL、相对路径、query/fragment 剥离、URL 解码与失败返回 null
// [POS]: core 发布位置解析纯规则单元测试。覆盖 03-自动更新规格.md §2 的 Location 解析契约。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReleaseLocationTest {
    @Test
    fun tagFromLocation_parses_absolute_url() {
        assertEquals(
            "v0.2.0",
            ReleaseLocation.tagFromLocation("https://github.com/liyifan2004/OneAmp/releases/tag/v0.2.0"),
        )
    }

    @Test
    fun tagFromLocation_parses_relative_path() {
        assertEquals(
            "v0.2.0",
            ReleaseLocation.tagFromLocation("/liyifan2004/OneAmp/releases/tag/v0.2.0"),
        )
        assertEquals("v0.2.0", ReleaseLocation.tagFromLocation("/releases/tag/v0.2.0"))
    }

    @Test
    fun tagFromLocation_strips_query_fragment_and_trailing_slash() {
        assertEquals(
            "v0.2.0",
            ReleaseLocation.tagFromLocation("https://github.com/liyifan2004/OneAmp/releases/tag/v0.2.0?foo=1#bar"),
        )
        assertEquals(
            "v0.2.0",
            ReleaseLocation.tagFromLocation("https://github.com/liyifan2004/OneAmp/releases/tag/v0.2.0/"),
        )
    }

    @Test
    fun tagFromLocation_decodes_percent_escapes() {
        assertEquals(
            "v0.2.0+1",
            ReleaseLocation.tagFromLocation("https://github.com/liyifan2004/OneAmp/releases/tag/v0.2.0%2B1"),
        )
        assertEquals(
            "v0.2.0-beta",
            ReleaseLocation.tagFromLocation("/liyifan2004/OneAmp/releases/tag/v0.2.0%2Dbeta"),
        )
    }

    @Test
    fun tagFromLocation_returns_null_when_missing_or_invalid() {
        assertNull(ReleaseLocation.tagFromLocation(null))
        assertNull(ReleaseLocation.tagFromLocation(""))
        assertNull(ReleaseLocation.tagFromLocation("https://github.com/liyifan2004/OneAmp/releases"))
        assertNull(ReleaseLocation.tagFromLocation("https://github.com/liyifan2004/OneAmp/releases/tag/"))
        assertNull(ReleaseLocation.tagFromLocation("https://github.com/liyifan2004/OneAmp/releases/tag/?x=1"))
        assertNull(ReleaseLocation.tagFromLocation("https://github.com/liyifan2004/OneAmp"))
        assertNull(ReleaseLocation.tagFromLocation("/releases/latest"))
    }
}
