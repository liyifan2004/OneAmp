// [INPUT]: 依赖 java.io.File、:core 的 UpdateErrorKind 与 UpdateException
// [OUTPUT]: 提供 DownloadValidators（ETag/Last-Modified 校验器）与 UpdateStorage：管理 updates 目录下临时包、已校验包、校验器元数据与 VERIFIED 标记的读写与失配检测
// [POS]: app/update 文件布局唯一事实源。下载器、校验器、安装器与 UpdateManager 共用；只暴露 filesDir/updates 内固定文件名。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.update

import com.liyifan.oneamp.core.UpdateErrorKind
import java.io.File

data class DownloadValidators(
    val etag: String?,
    val lastModified: String?,
) {
    /** If-Range 取值：ETag 优先，否则 Last-Modified。 */
    val ifRangeValue: String?
        get() = etag?.takeIf { it.isNotBlank() } ?: lastModified?.takeIf { it.isNotBlank() }

    companion object {
        val NONE = DownloadValidators(etag = null, lastModified = null)
    }
}

data class VerificationMarker(
    val versionName: String,
    val length: Long,
    val lastModified: Long,
)

class UpdateStorage(val directory: File) {
    val tempFile = File(directory, TEMP_FILE_NAME)
    val apkFile = File(directory, APK_FILE_NAME)
    val markerFile = File(directory, MARKER_FILE_NAME)
    private val metadataFile = File(directory, METADATA_FILE_NAME)

    fun ensureDirectory(): Boolean = directory.exists() || directory.mkdirs()

    /** 取消或下载失败时保留临时文件；只有校验失败才调用它。 */
    fun deleteTemp() {
        tempFile.delete()
        clearValidators()
    }

    fun clearReady() {
        apkFile.delete()
        markerFile.delete()
    }

    /** 校验通过后把临时文件改名为 update.apk；失败抛 DOWNLOAD_FAILED 并保留临时文件。 */
    fun promoteTempToApk() {
        ensureDirectory()
        if (!tempFile.isFile) {
            throw UpdateException(UpdateErrorKind.DOWNLOAD_FAILED, "临时安装包不存在")
        }
        apkFile.delete()
        markerFile.delete()
        if (!tempFile.renameTo(apkFile)) {
            throw UpdateException(UpdateErrorKind.DOWNLOAD_FAILED, "无法保存已校验的安装包")
        }
        clearValidators()
    }

    fun markVerified(versionName: String) {
        ensureDirectory()
        val content = buildString {
            appendLine(MARKER_STATE_VERIFIED)
            appendLine(apkFile.length())
            appendLine(apkFile.lastModified())
            append(versionName)
        }
        markerFile.writeText(content)
    }

    fun readVerification(): VerificationMarker? {
        if (!markerFile.isFile) {
            return null
        }
        val lines = markerFile.readLines()
        if (lines.size < MARKER_LINE_COUNT || lines[MARKER_INDEX_STATE].trim() != MARKER_STATE_VERIFIED) {
            return null
        }
        val length = lines[MARKER_INDEX_LENGTH].trim().toLongOrNull()
        val lastModified = lines[MARKER_INDEX_MODIFIED].trim().toLongOrNull()
        val versionName = lines[MARKER_INDEX_VERSION].trim()
        return if (length != null && lastModified != null && versionName.isNotEmpty()) {
            VerificationMarker(versionName = versionName, length = length, lastModified = lastModified)
        } else {
            null
        }
    }

    /** 标记存在且文件长度与修改时间与标记一致。 */
    fun isVerifiedFileIntact(): Boolean {
        val marker = readVerification() ?: return false
        return apkFile.isFile &&
            apkFile.length() == marker.length &&
            apkFile.lastModified() == marker.lastModified
    }

    fun loadValidators(): DownloadValidators {
        if (!metadataFile.isFile) {
            return DownloadValidators.NONE
        }
        var etag: String? = null
        var lastModified: String? = null
        metadataFile.readLines().forEach { line ->
            when {
                line.startsWith(KEY_ETAG) -> etag = line.removePrefix(KEY_ETAG)
                line.startsWith(KEY_LAST_MODIFIED) -> lastModified = line.removePrefix(KEY_LAST_MODIFIED)
            }
        }
        return DownloadValidators(etag = etag, lastModified = lastModified)
    }

    fun saveValidators(validators: DownloadValidators) {
        if (validators.etag == null && validators.lastModified == null) {
            clearValidators()
            return
        }
        ensureDirectory()
        val content = buildString {
            validators.etag?.let { value -> appendLine(KEY_ETAG + value) }
            validators.lastModified?.let { value -> appendLine(KEY_LAST_MODIFIED + value) }
        }
        metadataFile.writeText(content)
    }

    fun clearValidators() {
        metadataFile.delete()
    }

    private companion object {
        const val TEMP_FILE_NAME = "update.apk.tmp"
        const val APK_FILE_NAME = "update.apk"
        const val MARKER_FILE_NAME = "update.verified"
        const val METADATA_FILE_NAME = "update.apk.meta"
        const val MARKER_STATE_VERIFIED = "VERIFIED"
        const val MARKER_LINE_COUNT = 4
        const val MARKER_INDEX_STATE = 0
        const val MARKER_INDEX_LENGTH = 1
        const val MARKER_INDEX_MODIFIED = 2
        const val MARKER_INDEX_VERSION = 3
        const val KEY_ETAG = "etag="
        const val KEY_LAST_MODIFIED = "lastModified="
    }
}
