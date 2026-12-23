// [INPUT]: 依赖 JUnit 4、ApkValidationRules、CertificateFingerprint、UpdateException 与 UpdateErrorKind
// [OUTPUT]: 提供 APK 校验规则测试：包名、严格更高版本号、versionName 等于去 v 的标签、证书集合完全一致；以及 SHA-256 指纹
// [POS]: app/update 校验规则纯函数单元测试。覆盖 03-自动更新规格.md §4 第 3–6 条。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.update

import com.liyifan.oneamp.core.UpdateErrorKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ApkValidationRulesTest {
    private val validCertificates = setOf("cert-a", "cert-b")

    private fun validate(
        candidatePackageName: String? = ApkValidationRules.PACKAGE_NAME,
        candidateVersionCode: Long = 2,
        candidateVersionName: String? = "0.2.0",
        candidateCertificates: Set<String> = validCertificates,
        expectedVersionName: String = "v0.2.0",
        installedVersionCode: Long = 1,
        installedCertificates: Set<String> = validCertificates,
    ) {
        ApkValidationRules.validate(
            installedVersionCode = installedVersionCode,
            installedCertificates = installedCertificates,
            candidatePackageName = candidatePackageName,
            candidateVersionCode = candidateVersionCode,
            candidateVersionName = candidateVersionName,
            candidateCertificates = candidateCertificates,
            expectedVersionName = expectedVersionName,
        )
    }

    @Test
    fun passes_when_all_conditions_hold() {
        validate()
        validate(expectedVersionName = "0.2.0")
    }

    @Test
    fun rejects_wrong_package_name() {
        assertVerifyFailed { validate(candidatePackageName = "com.liyifan.other") }
        assertVerifyFailed { validate(candidatePackageName = null) }
    }

    @Test
    fun rejects_version_code_not_strictly_greater() {
        assertVerifyFailed { validate(candidateVersionCode = 1, installedVersionCode = 1) }
        assertVerifyFailed { validate(candidateVersionCode = 1, installedVersionCode = 2) }
    }

    @Test
    fun rejects_missing_or_mismatched_version_name() {
        assertVerifyFailed { validate(candidateVersionName = null) }
        assertVerifyFailed { validate(candidateVersionName = "") }
        assertVerifyFailed { validate(candidateVersionName = "0.1.0") }
        assertVerifyFailed { validate(candidateVersionName = "0.2.0", expectedVersionName = "0.3.0") }
        assertVerifyFailed { validate(expectedVersionName = "") }
    }

    @Test
    fun rejects_certificate_set_mismatch() {
        assertVerifyFailed { validate(candidateCertificates = setOf("cert-a")) }
        assertVerifyFailed { validate(candidateCertificates = setOf("cert-a", "cert-c")) }
        assertVerifyFailed { validate(candidateCertificates = emptySet()) }
        assertVerifyFailed { validate(installedCertificates = emptySet()) }
    }

    @Test
    fun compares_certificates_as_sets() {
        validate(candidateCertificates = setOf("cert-b", "cert-a"))
    }

    @Test
    fun certificate_fingerprint_is_sha256_hex() {
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            CertificateFingerprint.sha256(ByteArray(0)),
        )
        assertEquals(64, CertificateFingerprint.sha256(byteArrayOf(1, 2, 3)).length)
    }

    private fun assertVerifyFailed(block: () -> Unit) {
        val exception = assertThrows(UpdateException::class.java) { block() }
        assertEquals(UpdateErrorKind.VERIFY_FAILED, exception.kind)
    }
}
