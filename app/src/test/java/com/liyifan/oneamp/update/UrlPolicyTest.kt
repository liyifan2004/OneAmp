// [INPUT]: 依赖 JUnit 4、UrlPolicy、HttpRetryPolicy、UpdateException 与 UpdateErrorKind
// [OUTPUT]: 提供 URL 白名单、重定向解析与可重试 HTTP 状态码测试
// [POS]: app/update URL 安全边界单元测试。覆盖 03-自动更新规格.md §3 的 https/host 白名单与重定向逐跳校验。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.update

import com.liyifan.oneamp.core.UpdateErrorKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlPolicyTest {
    @Test
    fun allows_https_urls_on_whitelisted_hosts() {
        assertTrue(UrlPolicy.isAllowed("https://github.com/liyifan2004/OneAmp/releases/download/v0.2.0/app-release.apk"))
        assertTrue(UrlPolicy.isAllowed("https://objects.githubusercontent.com/github-production-release-asset/123"))
        assertTrue(UrlPolicy.isAllowed("https://release-assets.githubusercontent.com/path"))
        assertTrue(UrlPolicy.isAllowed("https://GITHUB.com/path"))
        assertTrue(UrlPolicy.isAllowed("https://github.com:443/path"))
    }

    @Test
    fun rejects_plain_http_and_non_whitelisted_hosts() {
        assertFalse(UrlPolicy.isAllowed("http://github.com/a"))
        assertFalse(UrlPolicy.isAllowed("https://example.com/a"))
        assertFalse(UrlPolicy.isAllowed("https://github.com.evil.com/a"))
        assertFalse(UrlPolicy.isAllowed("https://evilgithub.com/a"))
        assertFalse(UrlPolicy.isAllowed("https://user:pass@github.com/a"))
        assertFalse(UrlPolicy.isAllowed("https://github.com@evil.com/a"))
        assertFalse(UrlPolicy.isAllowed("https://github.com:8443/a"))
        assertFalse(UrlPolicy.isAllowed("ftp://github.com/a"))
        assertFalse(UrlPolicy.isAllowed(""))
        assertFalse(UrlPolicy.isAllowed("not a url"))
    }

    @Test
    fun resolveRedirect_supports_relative_and_allowed_absolute_targets() {
        assertEquals(
            "https://github.com/liyifan2004/OneAmp/releases/tag/v0.2.0",
            UrlPolicy.resolveRedirect(
                "https://github.com/liyifan2004/OneAmp/releases/latest",
                "/liyifan2004/OneAmp/releases/tag/v0.2.0",
            ),
        )
        assertEquals(
            "https://objects.githubusercontent.com/a/b",
            UrlPolicy.resolveRedirect("https://github.com/x", "https://objects.githubusercontent.com/a/b"),
        )
    }

    @Test
    fun resolveRedirect_rejects_missing_location_downgrade_and_non_whitelisted_targets() {
        assertPermanent { UrlPolicy.resolveRedirect("https://github.com/x", null) }
        assertPermanent { UrlPolicy.resolveRedirect("https://github.com/x", "") }
        assertPermanent { UrlPolicy.resolveRedirect("https://github.com/x", "http://github.com/x") }
        assertPermanent { UrlPolicy.resolveRedirect("https://github.com/x", "https://evil.com/x") }
        assertPermanent { UrlPolicy.resolveRedirect("http://github.com/x", "https://github.com/y") }
    }

    @Test
    fun redirect_status_codes_are_recognized() {
        assertTrue(UrlPolicy.isRedirect(301))
        assertTrue(UrlPolicy.isRedirect(302))
        assertTrue(UrlPolicy.isRedirect(303))
        assertTrue(UrlPolicy.isRedirect(307))
        assertTrue(UrlPolicy.isRedirect(308))
        assertFalse(UrlPolicy.isRedirect(200))
        assertFalse(UrlPolicy.isRedirect(304))
        assertFalse(UrlPolicy.isRedirect(404))
    }

    @Test
    fun retryable_statuses_are_408_429_and_5xx_only() {
        assertTrue(HttpRetryPolicy.isRetryableStatus(408))
        assertTrue(HttpRetryPolicy.isRetryableStatus(429))
        assertTrue(HttpRetryPolicy.isRetryableStatus(500))
        assertTrue(HttpRetryPolicy.isRetryableStatus(503))
        assertTrue(HttpRetryPolicy.isRetryableStatus(599))
        assertFalse(HttpRetryPolicy.isRetryableStatus(400))
        assertFalse(HttpRetryPolicy.isRetryableStatus(403))
        assertFalse(HttpRetryPolicy.isRetryableStatus(404))
        assertFalse(HttpRetryPolicy.isRetryableStatus(200))
        assertFalse(HttpRetryPolicy.isRetryableStatus(302))
    }

    private fun assertPermanent(block: () -> Unit) {
        val exception = assertThrows(UpdateException::class.java) { block() }
        assertEquals(UpdateErrorKind.HTTP_PERMANENT, exception.kind)
    }
}
