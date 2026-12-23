// [INPUT]: 依赖 :core 的 ReleaseLocation/VersionNames/UpdateErrorKind、UrlPolicy/HttpRetryPolicy、ReleaseInfo/ReleaseEndpoints、UpdateException 与 HttpURLConnection
// [OUTPUT]: 提供 UpdateChecker 接口与 HttpUpdateChecker：GET releases/latest 不跟随重定向，只读 302 Location 取 tag，404 或无 tag 返回 null
// [POS]: app/update 检查更新实现。UpdateManager 只依赖 UpdateChecker 接口；HttpUpdateChecker 是唯一调用 releases/latest 的地方。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.update

import com.liyifan.oneamp.core.ReleaseLocation
import com.liyifan.oneamp.core.UpdateErrorKind
import com.liyifan.oneamp.core.VersionNames
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

interface UpdateChecker {
    /** 返回最新发布；null 表示尚无发布（404 或无 tag），视为已是最新。失败抛 UpdateException。 */
    suspend fun check(): ReleaseInfo?
}

class HttpUpdateChecker(
    private val latestReleaseUrl: String = ReleaseEndpoints.LATEST_RELEASE_URL,
) : UpdateChecker {
    override suspend fun check(): ReleaseInfo? = withContext(Dispatchers.IO) {
        val connection = openConnection(latestReleaseUrl)
        try {
            val status = connection.responseCode
            resolveRelease(status, connection.getHeaderField(HEADER_LOCATION))
        } catch (exception: IOException) {
            throw UpdateException(UpdateErrorKind.NETWORK, "检查更新失败：网络不可用", exception)
        } finally {
            connection.disconnect()
        }
    }

    private fun openConnection(url: String): HttpURLConnection {
        if (!UrlPolicy.isAllowed(url)) {
            throw UpdateException(UpdateErrorKind.HTTP_PERMANENT, "更新源地址不在白名单")
        }
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.instanceFollowRedirects = false
        connection.requestMethod = "GET"
        connection.connectTimeout = CONNECT_TIMEOUT_MS
        connection.readTimeout = READ_TIMEOUT_MS
        connection.setRequestProperty(HEADER_USER_AGENT, USER_AGENT)
        return connection
    }

    private fun resolveRelease(statusCode: Int, location: String?): ReleaseInfo? = when {
        statusCode == HTTP_NOT_FOUND -> null
        UrlPolicy.isRedirect(statusCode) -> parseRelease(location)
        HttpRetryPolicy.isRetryableStatus(statusCode) ->
            throw UpdateException(UpdateErrorKind.NETWORK, "检查更新失败：HTTP $statusCode")
        else -> throw UpdateException(UpdateErrorKind.CHECK_FAILED, "检查更新失败：HTTP $statusCode")
    }

    private fun parseRelease(location: String?): ReleaseInfo? {
        val tag = ReleaseLocation.tagFromLocation(location) ?: return null
        val versionName = VersionNames.normalize(tag)
        return if (versionName.isEmpty()) null else ReleaseInfo(tag = tag, versionName = versionName)
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 10_000
        const val READ_TIMEOUT_MS = 15_000
        const val HTTP_NOT_FOUND = 404
        const val HEADER_LOCATION = "Location"
        const val HEADER_USER_AGENT = "User-Agent"
        const val USER_AGENT = "OneAmp"
    }
}
