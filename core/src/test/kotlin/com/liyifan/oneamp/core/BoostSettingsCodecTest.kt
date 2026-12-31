// [INPUT]: 依赖 JUnit 4、BoostSettings 与 BoostSettingsCodec
// [OUTPUT]: 提供 BoostSettings 默认值、编解码固定格式、非法输入回退默认值与 percent 越界夹取测试
// [POS]: core 持久化格式单元测试。覆盖 02-MVP规格.md §3 的 BoostSettingsCodec 全部契约。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.core

import org.junit.Assert.assertEquals
import org.junit.Test

class BoostSettingsCodecTest {
    @Test
    fun default_settings_are_disabled_at_200_percent() {
        assertEquals(BoostSettings(enabled = false, percent = 200), BoostSettings())
    }

    @Test
    fun encode_uses_fixed_format() {
        assertEquals("enabled=true;percent=200", BoostSettingsCodec.encode(BoostSettings(true, 200)))
        assertEquals("enabled=false;percent=100", BoostSettingsCodec.encode(BoostSettings(false, 100)))
    }

    @Test
    fun decode_parses_valid_text() {
        assertEquals(BoostSettings(true, 200), BoostSettingsCodec.decode("enabled=true;percent=200"))
        assertEquals(BoostSettings(false, 100), BoostSettingsCodec.decode("enabled=false;percent=100"))
        assertEquals(BoostSettings(true, 300), BoostSettingsCodec.decode("enabled=true;percent=300"))
        assertEquals(BoostSettings(true, 500), BoostSettingsCodec.decode("enabled=true;percent=500"))
    }

    @Test
    fun round_trip_preserves_settings() {
        val samples = listOf(
            BoostSettings(false, 200),
            BoostSettings(true, 150),
            BoostSettings(true, 250),
        )
        for (sample in samples) {
            assertEquals(sample, BoostSettingsCodec.decode(BoostSettingsCodec.encode(sample)))
        }
    }

    @Test
    fun decode_null_or_blank_returns_default() {
        assertEquals(BoostSettings(), BoostSettingsCodec.decode(null))
        assertEquals(BoostSettings(), BoostSettingsCodec.decode(""))
        assertEquals(BoostSettings(), BoostSettingsCodec.decode("   "))
    }

    @Test
    fun decode_malformed_returns_default() {
        val malformed = listOf(
            "garbage",
            "enabled=maybe;percent=200",
            "enabled=true",
            "percent=200",
            "enabled=true;percent=abc",
            "enabled=true;percent=200;extra=1",
            "enabled=;percent=",
        )
        for (text in malformed) {
            assertEquals("text=$text", BoostSettings(), BoostSettingsCodec.decode(text))
        }
    }

    @Test
    fun decode_clamps_out_of_range_percent() {
        assertEquals(BoostSettings(true, 500), BoostSettingsCodec.decode("enabled=true;percent=999"))
        assertEquals(BoostSettings(false, 100), BoostSettingsCodec.decode("enabled=false;percent=50"))
        assertEquals(BoostSettings(true, 100), BoostSettingsCodec.decode("enabled=true;percent=-10"))
    }
}
