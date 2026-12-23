// [INPUT]: 依赖 JUnit 4（TemporaryFolder）、UpdateStorage、DownloadValidators 与 UpdateException
// [OUTPUT]: 提供临时文件提升、VERIFIED 标记读写与失配检测、元数据读写、临时文件清理测试
// [POS]: app/update 文件与标记持久化单元测试。覆盖 03-自动更新规格.md §4 的校验通过与安装前标记校验语义。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.update

import com.liyifan.oneamp.core.UpdateErrorKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class UpdateStorageTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private fun newStorage(): UpdateStorage = UpdateStorage(File(temporaryFolder.root, "updates"))

    @Test
    fun promote_and_mark_verified_round_trip() {
        val storage = newStorage()
        assertTrue(storage.ensureDirectory())
        storage.tempFile.writeBytes(ByteArray(16) { index -> index.toByte() })

        storage.promoteTempToApk()
        assertFalse(storage.tempFile.exists())
        assertTrue(storage.apkFile.exists())
        assertEquals(16L, storage.apkFile.length())

        storage.markVerified("0.2.0")
        val marker = storage.readVerification()
        assertNotNull(marker)
        assertEquals("0.2.0", marker?.versionName)
        assertEquals(16L, marker?.length)
        assertTrue(storage.isVerifiedFileIntact())
    }

    @Test
    fun marker_mismatch_is_detected_when_file_length_or_time_changes() {
        val storage = newStorage()
        storage.ensureDirectory()
        storage.tempFile.writeBytes(ByteArray(8) { 1 })
        storage.promoteTempToApk()
        storage.markVerified("0.2.0")
        assertTrue(storage.isVerifiedFileIntact())

        storage.apkFile.appendBytes(byteArrayOf(2))
        assertFalse(storage.isVerifiedFileIntact())

        storage.clearReady()
        assertFalse(storage.apkFile.exists())
        assertNull(storage.readVerification())
    }

    @Test
    fun marker_mismatch_is_detected_when_modified_time_changes() {
        val storage = newStorage()
        storage.ensureDirectory()
        storage.tempFile.writeBytes(ByteArray(8) { 1 })
        storage.promoteTempToApk()
        storage.markVerified("0.2.0")
        val originalModified = storage.apkFile.lastModified()
        assertTrue(storage.apkFile.setLastModified(originalModified - 5_000L))
        assertFalse(storage.isVerifiedFileIntact())
    }

    @Test
    fun corrupt_marker_is_rejected() {
        val storage = newStorage()
        storage.ensureDirectory()
        storage.markerFile.writeText("garbage")
        assertNull(storage.readVerification())
        assertFalse(storage.isVerifiedFileIntact())
    }

    @Test
    fun delete_temp_removes_temp_file_and_validators() {
        val storage = newStorage()
        storage.ensureDirectory()
        storage.tempFile.writeBytes(byteArrayOf(1, 2, 3))
        storage.saveValidators(DownloadValidators(etag = "\"abc\"", lastModified = null))
        assertEquals("\"abc\"", storage.loadValidators().etag)

        storage.deleteTemp()
        assertFalse(storage.tempFile.exists())
        assertEquals(DownloadValidators.NONE, storage.loadValidators())
    }

    @Test
    fun validators_round_trip_and_clear() {
        val storage = newStorage()
        storage.ensureDirectory()
        val validators = DownloadValidators(etag = null, lastModified = "Wed, 21 Oct 2015 07:28:00 GMT")
        storage.saveValidators(validators)
        assertEquals(validators, storage.loadValidators())
        storage.clearValidators()
        assertEquals(DownloadValidators.NONE, storage.loadValidators())
    }

    @Test
    fun promote_without_temp_file_throws_download_failed() {
        val storage = newStorage()
        storage.ensureDirectory()
        val exception = assertThrows(UpdateException::class.java) { storage.promoteTempToApk() }
        assertEquals(UpdateErrorKind.DOWNLOAD_FAILED, exception.kind)
    }
}
