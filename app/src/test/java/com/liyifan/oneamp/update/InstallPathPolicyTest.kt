// [INPUT]: 依赖 JUnit 4（TemporaryFolder）、InstallPathPolicy 与 java.io.File
// [OUTPUT]: 提供安装文件 canonical 路径断言测试：只接受 updates 目录内的直接文件
// [POS]: app/update 安装路径边界纯规则单元测试。覆盖 03-自动更新规格.md §5 的 canonical 路径断言。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class InstallPathPolicyTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun accepts_file_inside_updates_directory() {
        val updatesDirectory = temporaryFolder.newFolder("updates")
        assertTrue(InstallPathPolicy.isInsideUpdatesDirectory(updatesDirectory, File(updatesDirectory, "update.apk")))
    }

    @Test
    fun rejects_parent_traversal_sibling_prefix_and_other_directories() {
        val updatesDirectory = temporaryFolder.newFolder("updates")
        val sibling = temporaryFolder.newFolder("updates-evil")
        assertFalse(InstallPathPolicy.isInsideUpdatesDirectory(updatesDirectory, File(updatesDirectory, "../outside.apk")))
        assertFalse(InstallPathPolicy.isInsideUpdatesDirectory(updatesDirectory, File(sibling, "update.apk")))
        assertFalse(InstallPathPolicy.isInsideUpdatesDirectory(updatesDirectory, File(temporaryFolder.root, "update.apk")))
        assertFalse(InstallPathPolicy.isInsideUpdatesDirectory(updatesDirectory, updatesDirectory))
    }
}
