// [INPUT]: 依赖 JUnit 4、Robolectric（AndroidJUnit4/ApplicationProvider）、AndroidUpdateApkVerifier、UpdateException 与 UpdateErrorKind
// [OUTPUT]: 提供 Android 安装包校验器测试：缺失文件、空文件与无法解析的文件均抛 VERIFY_FAILED
// [POS]: app/update Android 层校验器单元测试。覆盖 03-自动更新规格.md §4 第 1–2 条的文件级检查。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.update

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.liyifan.oneamp.core.UpdateErrorKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AndroidUpdateApkVerifierTest {
    private val application: Application = ApplicationProvider.getApplicationContext()
    private val verifier = AndroidUpdateApkVerifier(application)

    @Test
    fun rejects_missing_file() {
        val missing = File(application.filesDir, "missing.apk")
        assertVerifyFailed { verifier.validate(missing, "0.2.0") }
    }

    @Test
    fun rejects_empty_file() {
        val empty = File(application.filesDir, "empty.apk").apply { writeBytes(ByteArray(0)) }
        assertVerifyFailed { verifier.validate(empty, "0.2.0") }
    }

    @Test
    fun rejects_unparsable_file() {
        val garbage = File(application.filesDir, "garbage.apk").apply { writeText("not an apk") }
        assertVerifyFailed { verifier.validate(garbage, "0.2.0") }
    }

    private fun assertVerifyFailed(block: () -> Unit) {
        val exception = assertThrows(UpdateException::class.java) { block() }
        assertEquals(UpdateErrorKind.VERIFY_FAILED, exception.kind)
    }
}
