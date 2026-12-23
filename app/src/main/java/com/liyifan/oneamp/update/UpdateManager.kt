// [INPUT]: 依赖 :core 的 VersionNames/UpdateErrorKind、UpdateChecker/UpdateDownloader/UpdateApkVerifier/InstallLauncher/SkippedVersionStore/UpdateStorage/ProgressThrottle/UpdateUiState/UpdateException、kotlinx.coroutines、androidx.annotation.VisibleForTesting 与 BuildConfig
// [OUTPUT]: 提供 UpdateManager 单例与 start(context)：StateFlow 状态机（检查节流 60s / 忽略 / 稍后 / 下载进度节流 / 取消 / 下载后与安装前两次校验 / 未知来源权限返回续装 / 重新打开安装器 / 错误重试）
// [POS]: app/update 唯一编排者。所有副作用经由注入的接口完成；MainActivity 只调用 onForeground/checkManually/installUpdate 等公开方法并收集 state。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.update

import android.content.Context
import androidx.annotation.VisibleForTesting
import com.liyifan.oneamp.BuildConfig
import com.liyifan.oneamp.core.UpdateErrorKind
import com.liyifan.oneamp.core.VersionNames
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

@Suppress("LongParameterList")
class UpdateManager(
    private val currentVersionName: String,
    private val checker: UpdateChecker,
    private val downloader: UpdateDownloader,
    private val verifier: UpdateApkVerifier,
    private val storage: UpdateStorage,
    private val installer: InstallLauncher,
    private val skippedVersionStore: SkippedVersionStore,
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val mutableState = MutableStateFlow(
        UpdateUiState(
            currentVersionName = currentVersionName,
            skippedVersion = skippedVersionStore.load(),
        ),
    )
    val state: StateFlow<UpdateUiState> = mutableState.asStateFlow()

    private val downloadGeneration = AtomicInteger(0)
    private var activeDownloadJob: Job? = null
    private var lastAutoCheckMillis: Long? = null
    private var lastFailedOperation: FailedOperation? = null
    private var pendingInstall = false
    private var promptDismissedVersion: String? = null

    /** 当前是否已授予「安装未知应用」权限；界面据此切换「安装更新 / 允许安装」文案。 */
    fun canInstallUpdates(): Boolean = installer.canRequestPackageInstalls()

    /** MainActivity.onResume 每次调用：释放安装防重入、处理返回续装、60 秒节流自动检查。 */
    fun onForeground() {
        installer.resetLaunchGuard()
        if (mutableState.value.phase == UpdatePhase.INSTALLING_EXTERNAL) {
            mutableState.update { current -> current.copy(phase = UpdatePhase.IDLE, progress = null) }
        }
        if (pendingInstall) {
            if (!installer.canRequestPackageInstalls()) {
                return
            }
            pendingInstall = false
            performInstall()
            return
        }
        autoCheckIfDue()
    }

    /** 手动检查：不受节流限制，并清除 skippedVersion 与 promptDismissedVersion。 */
    fun checkManually() {
        if (isLockedPhase(mutableState.value.phase)) {
            return
        }
        clearManualSuppression()
        startCheck(manual = true)
    }

    /** 忽略此版本：持久化 skippedVersion，自动检查不再提示。 */
    fun skipVersion() {
        val versionName = mutableState.value.availableVersionName ?: return
        skippedVersionStore.save(versionName)
        mutableState.update {
            it.copy(
                phase = UpdatePhase.UP_TO_DATE,
                availableVersionName = null,
                progress = null,
                skippedVersion = versionName,
            )
        }
    }

    /** 稍后：同一版本本进程内不再自动提示；手动检查清除。 */
    fun dismissPrompt() {
        val versionName = mutableState.value.availableVersionName ?: return
        promptDismissedVersion = versionName
        mutableState.update {
            it.copy(
                phase = UpdatePhase.UP_TO_DATE,
                availableVersionName = null,
                progress = null,
                promptDismissedVersion = versionName,
            )
        }
    }

    fun downloadUpdate() {
        val snapshot = mutableState.value
        if (snapshot.phase != UpdatePhase.AVAILABLE) return
        val versionName = snapshot.availableVersionName ?: return
        startDownload(versionName)
    }

    /** 取消下载：保留临时文件，回到 AVAILABLE。 */
    fun cancelDownload() {
        if (mutableState.value.phase != UpdatePhase.DOWNLOADING) return
        downloadGeneration.incrementAndGet()
        activeDownloadJob?.cancel()
        activeDownloadJob = null
        lastFailedOperation = null
        mutableState.update { it.copy(phase = UpdatePhase.AVAILABLE, progress = null) }
    }

    /** 安装：未授权未知来源时跳设置并记 pendingInstall；已授权则先做安装前校验再拉起系统安装器。 */
    fun installUpdate() {
        if (mutableState.value.phase != UpdatePhase.READY) return
        if (!installer.canRequestPackageInstalls()) {
            pendingInstall = true
            try {
                installer.openUnknownSourcesSettings()
            } catch (exception: UpdateException) {
                pendingInstall = false
                failInstall(exception.kind, exception.message)
            }
            return
        }
        performInstall()
    }

    /** 重新打开安装器：同样先做安装前校验。 */
    fun reopenInstaller() {
        if (mutableState.value.phase != UpdatePhase.INSTALLING_EXTERNAL) return
        installer.resetLaunchGuard()
        performInstall()
    }

    /** 错误态重试：按失败步骤回到检查、下载或安装。 */
    fun retry() {
        val snapshot = mutableState.value
        if (snapshot.phase != UpdatePhase.ERROR) return
        when (lastFailedOperation) {
            FailedOperation.CHECK, null -> startCheck(manual = false)
            FailedOperation.DOWNLOAD -> {
                val versionName = snapshot.availableVersionName
                if (versionName != null) startDownload(versionName) else startCheck(manual = false)
            }
            FailedOperation.INSTALL -> performInstall()
        }
    }

    private fun isLockedPhase(phase: UpdatePhase): Boolean = when (phase) {
        UpdatePhase.CHECKING,
        UpdatePhase.DOWNLOADING,
        UpdatePhase.VERIFYING,
        UpdatePhase.READY,
        UpdatePhase.INSTALLING_EXTERNAL,
        -> true
        else -> false
    }

    private fun clearManualSuppression() {
        skippedVersionStore.save(null)
        promptDismissedVersion = null
        mutableState.update { it.copy(skippedVersion = null, promptDismissedVersion = null) }
    }

    private fun autoCheckIfDue() {
        val phase = mutableState.value.phase
        if (phase != UpdatePhase.IDLE && phase != UpdatePhase.UP_TO_DATE) return
        val previousCheck = lastAutoCheckMillis
        if (previousCheck != null && clock() - previousCheck < AUTO_CHECK_THROTTLE_MILLIS) return
        startCheck(manual = false)
    }

    private fun startCheck(manual: Boolean) {
        lastAutoCheckMillis = clock()
        mutableState.update {
            it.copy(
                phase = UpdatePhase.CHECKING,
                availableVersionName = null,
                progress = null,
                errorKind = null,
                errorDetail = null,
            )
        }
        scope.launch {
            try {
                val release = checker.check()
                handleCheckResult(release, manual)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: UpdateException) {
                failCheck(exception.kind, exception.message)
            }
        }
    }

    private fun handleCheckResult(release: ReleaseInfo?, manual: Boolean) {
        if (release == null || VersionNames.compare(release.versionName, currentVersionName) <= 0) {
            markUpToDate()
            return
        }
        val suppressedBySkip = !manual && skippedVersionStore.load() == release.versionName
        val suppressedByPrompt = !manual && promptDismissedVersion == release.versionName
        if (suppressedBySkip || suppressedByPrompt) {
            markUpToDate()
            return
        }
        lastFailedOperation = null
        mutableState.update {
            it.copy(
                phase = UpdatePhase.AVAILABLE,
                availableVersionName = release.versionName,
                progress = null,
                errorKind = null,
                errorDetail = null,
            )
        }
    }

    private fun markUpToDate() {
        mutableState.update {
            it.copy(phase = UpdatePhase.UP_TO_DATE, availableVersionName = null, progress = null)
        }
    }

    private fun failCheck(kind: UpdateErrorKind, detail: String?) {
        lastFailedOperation = FailedOperation.CHECK
        mutableState.update {
            it.copy(phase = UpdatePhase.ERROR, progress = null, errorKind = kind, errorDetail = detail)
        }
    }

    private fun startDownload(versionName: String) {
        val generation = downloadGeneration.incrementAndGet()
        lastFailedOperation = null
        mutableState.update {
            it.copy(
                phase = UpdatePhase.DOWNLOADING,
                availableVersionName = versionName,
                progress = 0f,
                errorKind = null,
                errorDetail = null,
            )
        }
        val throttle = ProgressThrottle()
        val release = ReleaseInfo(tag = "v$versionName", versionName = versionName)
        activeDownloadJob = scope.launch {
            try {
                withContext(ioDispatcher) {
                    val tempFile = downloader.download(release) { downloadedBytes, totalBytes ->
                        onDownloadProgress(generation, versionName, downloadedBytes, totalBytes, throttle)
                    }
                    if (downloadGeneration.get() != generation) return@withContext
                    mutableState.update { it.copy(phase = UpdatePhase.VERIFYING, progress = null) }
                    verifier.validate(tempFile, versionName)
                    storage.promoteTempToApk()
                    storage.markVerified(versionName)
                }
                if (downloadGeneration.get() != generation) return@launch
                mutableState.update {
                    it.copy(
                        phase = UpdatePhase.READY,
                        availableVersionName = versionName,
                        progress = null,
                        errorKind = null,
                        errorDetail = null,
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: UpdateException) {
                if (downloadGeneration.get() != generation) return@launch
                if (exception.kind == UpdateErrorKind.VERIFY_FAILED) {
                    storage.deleteTemp()
                }
                failDownload(exception.kind, exception.message)
            } finally {
                if (downloadGeneration.get() == generation) {
                    activeDownloadJob = null
                }
            }
        }
    }

    private fun onDownloadProgress(
        generation: Int,
        versionName: String,
        downloadedBytes: Long,
        totalBytes: Long,
        throttle: ProgressThrottle,
    ) {
        if (downloadGeneration.get() != generation) return
        val force = totalBytes > 0 && downloadedBytes >= totalBytes
        if (!throttle.shouldEmit(downloadedBytes, totalBytes, clock(), force = force)) return
        val progress = if (totalBytes > 0) {
            (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            null
        }
        mutableState.update { current ->
            if (downloadGeneration.get() != generation) {
                current
            } else {
                current.copy(phase = UpdatePhase.DOWNLOADING, availableVersionName = versionName, progress = progress)
            }
        }
    }

    private fun failDownload(kind: UpdateErrorKind, detail: String?) {
        lastFailedOperation = FailedOperation.DOWNLOAD
        mutableState.update {
            it.copy(phase = UpdatePhase.ERROR, progress = null, errorKind = kind, errorDetail = detail)
        }
    }

    private fun performInstall() {
        val marker = storage.readVerification()
        if (marker == null || !storage.isVerifiedFileIntact()) {
            invalidateReadyFile()
            return
        }
        val versionName = marker.versionName
        val apkFile = storage.apkFile
        scope.launch {
            try {
                withContext(ioDispatcher) {
                    verifier.validate(apkFile, versionName)
                    if (!storage.isVerifiedFileIntact()) {
                        throw UpdateException(UpdateErrorKind.VERIFY_FAILED, "安装包已失效，请重新下载")
                    }
                }
                installer.launchInstall(apkFile)
                lastFailedOperation = null
                pendingInstall = false
                mutableState.update {
                    it.copy(
                        phase = UpdatePhase.INSTALLING_EXTERNAL,
                        availableVersionName = versionName,
                        progress = null,
                        errorKind = null,
                        errorDetail = null,
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: UpdateException) {
                if (exception.kind == UpdateErrorKind.VERIFY_FAILED) {
                    storage.clearReady()
                    failDownload(exception.kind, exception.message)
                } else {
                    failInstall(exception.kind, exception.message)
                }
            }
        }
    }

    private fun invalidateReadyFile() {
        storage.clearReady()
        val detail = "安装包已失效，请重新下载"
        if (mutableState.value.availableVersionName != null) {
            failDownload(UpdateErrorKind.VERIFY_FAILED, detail)
        } else {
            failCheck(UpdateErrorKind.VERIFY_FAILED, detail)
        }
    }

    private fun failInstall(kind: UpdateErrorKind, detail: String?) {
        lastFailedOperation = FailedOperation.INSTALL
        mutableState.update {
            it.copy(phase = UpdatePhase.ERROR, progress = null, errorKind = kind, errorDetail = detail)
        }
    }

    private enum class FailedOperation { CHECK, DOWNLOAD, INSTALL }

    companion object {
        private const val AUTO_CHECK_THROTTLE_MILLIS = 60_000L
        private const val UPDATES_DIRECTORY = "updates"

        @Volatile
        private var instance: UpdateManager? = null

        fun start(context: Context): UpdateManager {
            instance?.let { existing -> return existing }
            return synchronized(this) {
                instance ?: createProduction(context.applicationContext).also { created -> instance = created }
            }
        }

        fun current(): UpdateManager? = instance

        @VisibleForTesting
        fun resetForTest() {
            instance = null
        }

        private fun createProduction(context: Context): UpdateManager {
            val storage = UpdateStorage(File(context.filesDir, UPDATES_DIRECTORY))
            return UpdateManager(
                currentVersionName = BuildConfig.VERSION_NAME,
                checker = HttpUpdateChecker(),
                downloader = HttpUpdateDownloader(storage),
                verifier = AndroidUpdateApkVerifier(context),
                storage = storage,
                installer = UpdateInstaller(context, storage),
                skippedVersionStore = SharedPreferencesSkippedVersionStore(context),
                scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
            )
        }
    }
}
