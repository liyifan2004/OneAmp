// [INPUT]: 依赖 Android 的 Context/PackageInfo/PackageManager/Signature/Build、androidx.core 的 PackageInfoCompat、:core 的 UpdateErrorKind 与 VersionNames、UpdateException 与 java.security.MessageDigest
// [OUTPUT]: 提供 UpdateApkVerifier 接口、纯规则 ApkValidationRules、证书指纹 CertificateFingerprint 与 AndroidUpdateApkVerifier（文件非空、可解析、包名、严格更高 versionCode、versionName 等于去 v 标签、证书 SHA-256 集合一致）
// [POS]: app/update 安装包校验唯一实现。下载完成与安装前各由 UpdateManager 调用一次；任何不符都抛 UpdateException(VERIFY_FAILED)。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import com.liyifan.oneamp.core.UpdateErrorKind
import com.liyifan.oneamp.core.VersionNames
import java.io.File
import java.security.MessageDigest

interface UpdateApkVerifier {
    /** 任一检查不过抛 UpdateException(VERIFY_FAILED)。expectedVersionName 为发布标签（可带 v）。 */
    fun validate(file: File, expectedVersionName: String)
}

object ApkValidationRules {
    const val PACKAGE_NAME = "com.liyifan.oneamp"

    @Suppress("LongParameterList")
    fun validate(
        installedVersionCode: Long,
        installedCertificates: Set<String>,
        candidatePackageName: String?,
        candidateVersionCode: Long,
        candidateVersionName: String?,
        candidateCertificates: Set<String>,
        expectedVersionName: String,
    ) {
        val failure = when {
            candidatePackageName != PACKAGE_NAME -> "安装包包名不符"
            candidateVersionCode <= installedVersionCode -> "安装包版本号未高于当前版本"
            !matchesExpectedVersion(candidateVersionName, expectedVersionName) -> "安装包版本名与发布标签不符"
            !certificatesMatch(installedCertificates, candidateCertificates) -> "安装包签名证书不一致"
            else -> null
        }
        if (failure != null) {
            throw fail(failure)
        }
    }

    private fun matchesExpectedVersion(candidateVersionName: String?, expectedVersionName: String): Boolean {
        val expected = VersionNames.normalize(expectedVersionName)
        return expected.isNotEmpty() && !candidateVersionName.isNullOrEmpty() && candidateVersionName == expected
    }

    private fun certificatesMatch(installed: Set<String>, candidate: Set<String>): Boolean = installed.isNotEmpty() && candidate.isNotEmpty() && installed == candidate

    private fun fail(detail: String): UpdateException = UpdateException(UpdateErrorKind.VERIFY_FAILED, detail)
}

object CertificateFingerprint {
    private const val ALGORITHM = "SHA-256"
    private const val BYTE_MASK = 0xFF
    private const val NIBBLE_BITS = 4
    private const val NIBBLE_MASK = 0x0F
    private const val HEX_CHARS = "0123456789abcdef"

    fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance(ALGORITHM).digest(bytes)
        return buildString(digest.size * 2) {
            digest.forEach { byte ->
                val value = byte.toInt() and BYTE_MASK
                append(HEX_CHARS[value ushr NIBBLE_BITS])
                append(HEX_CHARS[value and NIBBLE_MASK])
            }
        }
    }
}

class AndroidUpdateApkVerifier(context: Context) : UpdateApkVerifier {
    private val appContext = context.applicationContext

    override fun validate(file: File, expectedVersionName: String) {
        if (!file.isFile || file.length() <= 0L) {
            throw UpdateException(UpdateErrorKind.VERIFY_FAILED, "安装包文件为空")
        }
        val packageManager = appContext.packageManager
        val archiveInfo = readArchiveInfo(packageManager, file)
            ?: throw UpdateException(UpdateErrorKind.VERIFY_FAILED, "安装包无法解析")
        val installedInfo = try {
            packageManager.getPackageInfo(appContext.packageName, certificateFlags())
        } catch (exception: PackageManager.NameNotFoundException) {
            throw UpdateException(UpdateErrorKind.VERIFY_FAILED, "无法读取当前应用信息", exception)
        }
        ApkValidationRules.validate(
            installedVersionCode = PackageInfoCompat.getLongVersionCode(installedInfo),
            installedCertificates = signingCertificates(installedInfo),
            candidatePackageName = archiveInfo.packageName,
            candidateVersionCode = PackageInfoCompat.getLongVersionCode(archiveInfo),
            candidateVersionName = archiveInfo.versionName,
            candidateCertificates = signingCertificates(archiveInfo),
            expectedVersionName = expectedVersionName,
        )
    }

    @Suppress("DEPRECATION")
    private fun readArchiveInfo(packageManager: PackageManager, file: File): PackageInfo? = packageManager.getPackageArchiveInfo(file.absolutePath, certificateFlags())

    @Suppress("DEPRECATION")
    private fun certificateFlags(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        PackageManager.GET_SIGNING_CERTIFICATES
    } else {
        PackageManager.GET_SIGNATURES
    }

    @Suppress("DEPRECATION")
    private fun signingCertificates(info: PackageInfo): Set<String> {
        val signatures: Array<out Signature>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners
        } else {
            info.signatures
        }
        return signatures
            ?.map { signature -> CertificateFingerprint.sha256(signature.toByteArray()) }
            ?.toSet()
            ?: emptySet()
    }
}
