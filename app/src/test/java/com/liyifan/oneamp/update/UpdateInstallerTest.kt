// [INPUT]: 依赖 JUnit 4、Robolectric（AndroidJUnit4/ApplicationProvider）、UpdateInstaller、UpdateStorage、UpdateException 与 UpdateErrorKind
// [OUTPUT]: 提供安装器路径边界测试：updates 目录外的文件在拉起安装器前即抛 INSTALL_FAILED
// [POS]: app/update 安装器单元测试。覆盖 03-自动更新规格.md §5 的 canonical 路径断言在拉起 Intent 之前生效。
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
class UpdateInstallerTest {
    private val application: Application = ApplicationProvider.getApplicationContext()

    @Test
    fun launch_outside_updates_directory_fails_with_install_failed() {
        val storage = UpdateStorage(File(application.filesDir, "updates"))
        val installer = UpdateInstaller(application, storage)
        val outside = File(application.filesDir, "outside.apk").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val exception = assertThrows(UpdateException::class.java) { installer.launchInstall(outside) }
        assertEquals(UpdateErrorKind.INSTALL_FAILED, exception.kind)
    }

    @Test
    fun launch_missing_file_fails_with_install_failed() {
        val storage = UpdateStorage(File(application.filesDir, "updates"))
        val installer = UpdateInstaller(application, storage)
        val missing = File(storage.directory, "update.apk")
        val exception = assertThrows(UpdateException::class.java) { installer.launchInstall(missing) }
        assertEquals(UpdateErrorKind.INSTALL_FAILED, exception.kind)
    }
}
