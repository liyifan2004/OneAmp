// [INPUT]: 依赖 :core 的 ResumeAction/ResumeDecision/UpdateErrorKind/retryable、UrlPolicy/HttpRetryPolicy、ReleaseEndpoints、UpdateStorage/DownloadValidators、UpdateException，以及 HttpURLConnection/FileOutputStream
// [OUTPUT]: 提供 UpdateDownloader 接口与 HttpUpdateDownloader：Range 续传、If-Range 校验器、重定向逐跳白名单、最多 4 次重试、超时 30s/60s、取消保留临时文件
// [POS]: app/update 唯一下载实现。直连 GitHub 资产地址写入 filesDir/updates/update.apk.tmp，不做校验与改名（交给 UpdateManager 与 UpdateApkVerifier）。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.update

import com.liyifan.oneamp.core.ResumeAction
import com.liyifan.oneamp.core.ResumeDecision
import com.liyifan.oneamp.core.UpdateErrorKind
import com.liyifan.oneamp.core.retryable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

interface UpdateDownloader {
    /**
     * 下载到 filesDir/updates/update.apk.tmp 并返回它。
     * 失败抛 UpdateException，取消抛 CancellationException；两种情况下临时文件都保留供下次续传。
     */
    suspend fun download(
        release: ReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): File
}

class HttpUpdateDownloader(
    private val storage: UpdateStorage,
    private val maxRetries: Int = HttpRetryPolicy.MAX_DOWNLOAD_RETRIES,
    private val retryDelayMillis: Long = DEFAULT_RETRY_DELAY_MILLIS,
) : UpdateDownloader {
    override suspend fun download(
        release: ReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        if (!storage.ensureDirectory()) {
            throw UpdateException(UpdateErrorKind.DOWNLOAD_FAILED, "无法创建更新目录")
        }
        val initialUrl = ReleaseEndpoints.apkDownloadUrl(release.versionName)
        if (!UrlPolicy.isAllowed(initialUrl)) {
            throw UpdateException(UpdateErrorKind.HTTP_PERMANENT, "下载地址不在白名单")
        }
        val restartBudget = RestartBudget(MAX_RESTARTS)
        var attempt = 0
        var lastError: UpdateException? = null
        while (attempt <= maxRetries) {
            currentCoroutineContext().ensureActive()
            try {
                downloadAttempt(initialUrl, onProgress, restartBudget)
                return@withContext storage.tempFile
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: UpdateException) {
                if (!exception.kind.retryable) throw exception
                lastError = exception
            } catch (exception: IOException) {
                lastError = UpdateException(UpdateErrorKind.DOWNLOAD_FAILED, "下载失败：${exception.message}", exception)
            }
            attempt += 1
            if (attempt <= maxRetries) {
                val waitMillis = retryDelayMillis * attempt
                if (waitMillis > 0) delay(waitMillis)
            }
        }
        throw lastError ?: UpdateException(UpdateErrorKind.DOWNLOAD_FAILED, "下载失败")
    }

    private suspend fun downloadAttempt(
        initialUrl: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        restartBudget: RestartBudget,
    ) {
        while (true) {
            val existingBytes = if (storage.tempFile.isFile) storage.tempFile.length() else 0L
            val validators = if (existingBytes > 0) storage.loadValidators() else DownloadValidators.NONE
            val connection = openWithRedirects(initialUrl) { connection ->
                if (existingBytes > 0) {
                    connection.setRequestProperty(HEADER_RANGE, "bytes=$existingBytes-")
                    validators.ifRangeValue?.let { value ->
                        connection.setRequestProperty(HEADER_IF_RANGE, value)
                    }
                }
            }
            val shouldRetryWithoutRange = try {
                handleResponse(connection, existingBytes, onProgress, restartBudget)
            } finally {
                connection.disconnect()
            }
            if (!shouldRetryWithoutRange) return
        }
    }

    /** 处理一次已连上的响应；返回 true 表示 412 要求删除临时文件后不带 Range 重新请求。 */
    private suspend fun handleResponse(
        connection: HttpURLConnection,
        existingBytes: Long,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        restartBudget: RestartBudget,
    ): Boolean {
        val status = connection.responseCode
        val contentRange = ContentRange.parse(connection.getHeaderField(HEADER_CONTENT_RANGE))
        val totalBytes = resolveTotalBytes(status, existingBytes, connection.contentLengthLong, contentRange)
        return when (ResumeDecision.classify(status, existingBytes, totalBytes)) {
            ResumeAction.APPEND -> {
                ensureRangeStart(contentRange, existingBytes)
                storage.saveValidators(extractValidators(connection))
                streamBody(connection, append = true, startBytes = existingBytes, totalBytes = totalBytes, onProgress = onProgress)
                false
            }
            ResumeAction.RESTART -> handleRestart(
                RestartRequest(
                    connection = connection,
                    preconditionFailed = status == HTTP_PRECONDITION_FAILED,
                    consumeBudget = existingBytes > 0 || status == HTTP_PRECONDITION_FAILED,
                    totalBytes = totalBytes,
                ),
                onProgress = onProgress,
                restartBudget = restartBudget,
            )
            ResumeAction.VERIFY -> false
            ResumeAction.FAIL -> throw httpFailure(status)
        }
    }

    private data class RestartRequest(
        val connection: HttpURLConnection,
        val preconditionFailed: Boolean,
        val consumeBudget: Boolean,
        val totalBytes: Long,
    )

    private suspend fun handleRestart(
        request: RestartRequest,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        restartBudget: RestartBudget,
    ): Boolean {
        if (request.consumeBudget) {
            restartBudget.consume()
        }
        storage.tempFile.delete()
        storage.clearValidators()
        if (request.preconditionFailed) {
            return true
        }
        storage.saveValidators(extractValidators(request.connection))
        streamBody(request.connection, append = false, startBytes = 0L, totalBytes = request.totalBytes, onProgress = onProgress)
        return false
    }

    private suspend fun streamBody(
        connection: HttpURLConnection,
        append: Boolean,
        startBytes: Long,
        totalBytes: Long,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ) {
        val inputStream = connection.inputStream
            ?: throw UpdateException(UpdateErrorKind.DOWNLOAD_FAILED, "下载响应没有内容")
        val outputStream = FileOutputStream(storage.tempFile, append)
        try {
            copyBody(inputStream, outputStream, startBytes, totalBytes, onProgress)
        } finally {
            try {
                outputStream.close()
            } finally {
                inputStream.close()
            }
        }
        if (totalBytes > 0 && storage.tempFile.length() < totalBytes) {
            throw UpdateException(UpdateErrorKind.DOWNLOAD_FAILED, "下载不完整")
        }
    }

    private suspend fun copyBody(
        inputStream: InputStream,
        outputStream: FileOutputStream,
        startBytes: Long,
        totalBytes: Long,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ) {
        val buffer = ByteArray(BUFFER_SIZE)
        var downloadedBytes = startBytes
        while (true) {
            currentCoroutineContext().ensureActive()
            val readBytes = inputStream.read(buffer)
            if (readBytes < 0) {
                return
            }
            outputStream.write(buffer, 0, readBytes)
            downloadedBytes += readBytes
            onProgress(downloadedBytes, totalBytes)
        }
    }

    private fun openWithRedirects(initialUrl: String, configure: (HttpURLConnection) -> Unit): HttpURLConnection {
        var currentUrl = initialUrl
        var hops = 0
        while (true) {
            val connection = createConnection(currentUrl)
            configure(connection)
            val status = try {
                connection.responseCode
            } catch (exception: IOException) {
                connection.disconnect()
                throw exception
            }
            if (!UrlPolicy.isRedirect(status)) {
                return connection
            }
            val location = connection.getHeaderField(HEADER_LOCATION)
            connection.disconnect()
            if (hops >= UrlPolicy.MAX_REDIRECT_HOPS) {
                throw UpdateException(UpdateErrorKind.HTTP_PERMANENT, "重定向次数过多")
            }
            currentUrl = UrlPolicy.resolveRedirect(currentUrl, location)
            hops += 1
        }
    }

    private fun createConnection(url: String): HttpURLConnection {
        if (!UrlPolicy.isAllowed(url)) {
            throw UpdateException(UpdateErrorKind.HTTP_PERMANENT, "下载地址不在白名单")
        }
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.instanceFollowRedirects = false
        connection.requestMethod = "GET"
        connection.connectTimeout = CONNECT_TIMEOUT_MS
        connection.readTimeout = READ_TIMEOUT_MS
        connection.setRequestProperty(HEADER_USER_AGENT, USER_AGENT)
        connection.setRequestProperty(HEADER_ACCEPT_ENCODING, "identity")
        return connection
    }

    private fun ensureRangeStart(contentRange: ContentRange?, existingBytes: Long) {
        if (contentRange != null && contentRange.start >= 0 && contentRange.start != existingBytes) {
            throw UpdateException(UpdateErrorKind.DOWNLOAD_FAILED, "续传位置与服务端返回不一致")
        }
    }

    private fun resolveTotalBytes(
        status: Int,
        existingBytes: Long,
        contentLength: Long,
        contentRange: ContentRange?,
    ): Long = when (status) {
        HTTP_OK -> contentLength
        HTTP_PARTIAL_CONTENT -> when {
            contentRange != null && contentRange.total >= 0 -> contentRange.total
            contentLength >= 0 -> existingBytes + contentLength
            else -> -1L
        }
        HTTP_RANGE_NOT_SATISFIABLE -> contentRange?.total ?: -1L
        else -> -1L
    }

    private fun extractValidators(connection: HttpURLConnection): DownloadValidators = DownloadValidators(
        etag = connection.getHeaderField(HEADER_ETAG),
        lastModified = connection.getHeaderField(HEADER_LAST_MODIFIED),
    )

    private fun httpFailure(status: Int): UpdateException = if (HttpRetryPolicy.isRetryableStatus(status)) {
        UpdateException(UpdateErrorKind.DOWNLOAD_FAILED, "下载失败：HTTP $status")
    } else {
        UpdateException(UpdateErrorKind.HTTP_PERMANENT, "下载失败：HTTP $status")
    }

    private data class ContentRange(val start: Long, val total: Long) {
        companion object {
            private const val PREFIX = "bytes "
            private const val UNKNOWN = -1L

            fun parse(header: String?): ContentRange? {
                if (header == null) return null
                val trimmed = header.trim()
                if (!trimmed.startsWith(PREFIX)) return null
                val body = trimmed.removePrefix(PREFIX).trim()
                val slashIndex = body.indexOf('/')
                if (slashIndex < 0) return null
                val total = parseTotal(body.substring(slashIndex + 1))
                val start = parseStart(body.substring(0, slashIndex))
                return if (start != null && total != null) ContentRange(start = start, total = total) else null
            }

            private fun parseTotal(part: String): Long? = if (part == "*") UNKNOWN else part.toLongOrNull()

            private fun parseStart(rangePart: String): Long? {
                if (rangePart == "*") return UNKNOWN
                val dashIndex = rangePart.indexOf('-')
                if (dashIndex < 0) return null
                return rangePart.substring(0, dashIndex).toLongOrNull()
            }
        }
    }

    private class RestartBudget(private var remaining: Int) {
        fun consume() {
            if (remaining <= 0) {
                throw UpdateException(UpdateErrorKind.HTTP_PERMANENT, "服务器要求重复从头下载")
            }
            remaining -= 1
        }
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 30_000
        const val READ_TIMEOUT_MS = 60_000
        const val BUFFER_SIZE = 16 * 1024
        const val DEFAULT_RETRY_DELAY_MILLIS = 500L
        const val MAX_RESTARTS = 1
        const val HTTP_OK = 200
        const val HTTP_PARTIAL_CONTENT = 206
        const val HTTP_PRECONDITION_FAILED = 412
        const val HTTP_RANGE_NOT_SATISFIABLE = 416
        const val HEADER_RANGE = "Range"
        const val HEADER_IF_RANGE = "If-Range"
        const val HEADER_CONTENT_RANGE = "Content-Range"
        const val HEADER_ETAG = "ETag"
        const val HEADER_LAST_MODIFIED = "Last-Modified"
        const val HEADER_LOCATION = "Location"
        const val HEADER_USER_AGENT = "User-Agent"
        const val HEADER_ACCEPT_ENCODING = "Accept-Encoding"
        const val USER_AGENT = "OneAmp"
    }
}
