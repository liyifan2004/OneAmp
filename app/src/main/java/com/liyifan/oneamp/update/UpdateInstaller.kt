// [INPUT]: 依赖 Android 的 Context/Intent/Uri/ClipData/Settings/ActivityNotFoundException、androidx.core 的 FileProvider、UpdateStorage、UpdateException 与 java.util.concurrent.atomic.AtomicBoolean
// [OUTPUT]: 提供 InstallLauncher 接口、InstallPathPolicy（canonical 路径断言）与 UpdateInstaller：未知来源权限查询与设置引导、FileProvider URI + ACTION_VIEW 拉起系统安装器、AtomicBoolean 防重复触发
// [POS]: app/update 系统安装器唯一入口。UpdateManager 先做安装前校验再调用它；它只接受 updates 目录内的文件，不解释版本信息。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.update

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.liyifan.oneamp.core.UpdateErrorKind
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

interface InstallLauncher {
    fun canRequestPackageInstalls(): Boolean
    fun openUnknownSourcesSettings()

    /** 校验 canonical 路径后拉起系统安装器；失败抛 UpdateException(INSTALL_FAILED)。重复触发直接返回。 */
    fun launchInstall(apkFile: File)

    /** 释放重复触发保护；返回前台时调用。 */
    fun resetLaunchGuard()
}

object InstallPathPolicy {
    fun isInsideUpdatesDirectory(updatesDirectory: File, apkFile: File): Boolean {
        val directoryPath = updatesDirectory.canonicalFile.path + File.separator
        return apkFile.canonicalFile.path.startsWith(directoryPath)
    }
}

class UpdateInstaller(
    context: Context,
    private val storage: UpdateStorage,
) : InstallLauncher {
    private val appContext = context.applicationContext
    private val launching = AtomicBoolean(false)

    override fun canRequestPackageInstalls(): Boolean = appContext.packageManager.canRequestPackageInstalls()

    override fun openUnknownSourcesSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${appContext.packageName}"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            appContext.startActivity(intent)
        } catch (exception: ActivityNotFoundException) {
            throw UpdateException(UpdateErrorKind.INSTALL_FAILED, "无法打开未知来源安装设置", exception)
        }
    }

    override fun launchInstall(apkFile: File) {
        if (!InstallPathPolicy.isInsideUpdatesDirectory(storage.directory, apkFile)) {
            throw UpdateException(UpdateErrorKind.INSTALL_FAILED, "安装文件不在更新目录内")
        }
        if (!apkFile.isFile) {
            throw UpdateException(UpdateErrorKind.INSTALL_FAILED, "安装文件不存在")
        }
        if (!launching.compareAndSet(false, true)) {
            return
        }
        try {
            val uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, APK_MIME_TYPE)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                clipData = ClipData.newRawUri(CLIP_LABEL, uri)
            }
            appContext.startActivity(intent)
        } catch (exception: IllegalArgumentException) {
            failLaunch(exception)
        } catch (exception: ActivityNotFoundException) {
            failLaunch(exception)
        } catch (exception: SecurityException) {
            failLaunch(exception)
        }
    }

    override fun resetLaunchGuard() {
        launching.set(false)
    }

    private fun failLaunch(cause: Exception): Nothing {
        launching.set(false)
        throw UpdateException(UpdateErrorKind.INSTALL_FAILED, "无法拉起系统安装器", cause)
    }

    private companion object {
        const val APK_MIME_TYPE = "application/vnd.android.package-archive"
        const val CLIP_LABEL = "update"
    }
}
