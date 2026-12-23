// [INPUT]: 依赖 java.net.URI 解析地址；依赖 UpdateErrorKind 与 UpdateException
// [OUTPUT]: 提供 UrlPolicy（https + 三域名白名单 + 重定向逐跳校验 + 重定向状态判定）与 HttpRetryPolicy（408/429/5xx 可重试、下载最大重试 4 次）
// [POS]: app/update 网络边界唯一守卫。检查器、下载器每次建连与每一跳重定向都经由它；禁止降级 http、禁止白名单外主机。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.update

import com.liyifan.oneamp.core.UpdateErrorKind
import java.net.URI
import java.net.URISyntaxException

object UrlPolicy {
    private const val HTTPS_SCHEME = "https"
    private const val HTTPS_PORT = 443
    private const val DEFAULT_PORT = -1
    const val MAX_REDIRECT_HOPS = 5
    private val ALLOWED_HOSTS = setOf(
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
    )

    fun isAllowed(url: String): Boolean {
        val uri = parseUri(url) ?: return false
        if (!uri.isAbsolute || uri.scheme?.lowercase() != HTTPS_SCHEME) return false
        if (uri.userInfo != null) return false
        val host = uri.host?.lowercase() ?: return false
        if (host !in ALLOWED_HOSTS) return false
        return uri.port == DEFAULT_PORT || uri.port == HTTPS_PORT
    }

    private const val REDIRECT_MOVED_PERMANENTLY = 301
    private const val REDIRECT_FOUND = 302
    private const val REDIRECT_SEE_OTHER = 303
    private const val REDIRECT_TEMPORARY = 307
    private const val REDIRECT_PERMANENT = 308

    fun isRedirect(statusCode: Int): Boolean = when (statusCode) {
        REDIRECT_MOVED_PERMANENTLY,
        REDIRECT_FOUND,
        REDIRECT_SEE_OTHER,
        REDIRECT_TEMPORARY,
        REDIRECT_PERMANENT,
        -> true
        else -> false
    }

    /** 将 Location 解析为绝对地址并逐跳校验；失败一律抛 HTTP_PERMANENT（不重试）。 */
    fun resolveRedirect(currentUrl: String, location: String?): String {
        val targetUrl = buildRedirectTarget(currentUrl, location)
        if (!isAllowed(targetUrl)) {
            throw permanent("重定向目标不在白名单")
        }
        return targetUrl
    }

    private fun buildRedirectTarget(currentUrl: String, location: String?): String {
        val base = parseUri(currentUrl)
        val trimmed = location?.trim().orEmpty()
        if (base == null || base.scheme?.lowercase() != HTTPS_SCHEME || trimmed.isEmpty()) {
            throw permanent("当前地址或重定向 Location 不合法")
        }
        return try {
            base.resolve(trimmed).toString()
        } catch (exception: IllegalArgumentException) {
            throw UpdateException(UpdateErrorKind.HTTP_PERMANENT, "重定向地址不合法", exception)
        }
    }

    @Suppress("SwallowedException")
    private fun parseUri(value: String): URI? = try {
        URI(value)
    } catch (exception: URISyntaxException) {
        null
    }

    private fun permanent(message: String): UpdateException = UpdateException(UpdateErrorKind.HTTP_PERMANENT, message)
}

object HttpRetryPolicy {
    const val MAX_DOWNLOAD_RETRIES = 4
    private const val STATUS_REQUEST_TIMEOUT = 408
    private const val STATUS_TOO_MANY_REQUESTS = 429
    private const val SERVER_ERROR_MIN = 500
    private const val SERVER_ERROR_MAX = 599

    fun isRetryableStatus(statusCode: Int): Boolean = statusCode == STATUS_REQUEST_TIMEOUT ||
        statusCode == STATUS_TOO_MANY_REQUESTS ||
        statusCode in SERVER_ERROR_MIN..SERVER_ERROR_MAX
}
