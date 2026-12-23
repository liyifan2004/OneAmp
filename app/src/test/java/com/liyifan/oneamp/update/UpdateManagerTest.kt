// [INPUT]: 依赖 JUnit 4（TemporaryFolder/Assert）、kotlinx.coroutines（CoroutineScope、Dispatchers、CompletableDeferred、SupervisorJob、launch、cancel）、UpdateManager 与其注入接口
// [OUTPUT]: 提供 UpdateManager 状态机测试：检查/节流/忽略/稍后/下载进度节流/取消/校验失败/安装前置校验与未知来源引导/返回续装/错误重试
// [POS]: app/update 状态机单元测试。以 fake checker/downloader/verifier/installer 驱动，覆盖 03-自动更新规格.md §2–§6 的行为契约。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.update

import com.liyifan.oneamp.core.UpdateErrorKind
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class UpdateManagerTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private var now = 1_000_000L
    private lateinit var storage: UpdateStorage
    private lateinit var checker: FakeChecker
    private lateinit var downloader: FakeDownloader
    private lateinit var verifier: FakeVerifier
    private lateinit var installer: FakeInstaller
    private lateinit var skippedStore: FakeSkippedStore

    @Before
    fun setUp() {
        now = 1_000_000L
        storage = UpdateStorage(File(temporaryFolder.root, "updates")).also { it.ensureDirectory() }
        checker = FakeChecker()
        downloader = FakeDownloader(storage) { elapsed -> now += elapsed }
        verifier = FakeVerifier()
        installer = FakeInstaller()
        skippedStore = FakeSkippedStore()
    }

    private fun newManager(currentVersionName: String = "0.1.0"): UpdateManager = UpdateManager(
        currentVersionName = currentVersionName,
        checker = checker,
        downloader = downloader,
        verifier = verifier,
        storage = storage,
        installer = installer,
        skippedVersionStore = skippedStore,
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
        clock = { now },
        ioDispatcher = Dispatchers.Unconfined,
    )

    private fun availableManager(versionName: String = "0.2.0"): UpdateManager {
        val manager = newManager()
        checker.result = { ReleaseInfo(tag = "v$versionName", versionName = versionName) }
        manager.checkManually()
        assertEquals(UpdatePhase.AVAILABLE, manager.state.value.phase)
        return manager
    }

    private fun readyManager(): UpdateManager {
        val manager = availableManager()
        downloader.steps = listOf(ProgressStep(downloaded = 100, total = 100))
        manager.downloadUpdate()
        assertEquals(UpdatePhase.READY, manager.state.value.phase)
        return manager
    }

    @Test
    fun initial_state_is_idle_with_current_version() {
        val manager = newManager("0.1.0")
        val state = manager.state.value
        assertEquals(UpdatePhase.IDLE, state.phase)
        assertEquals("0.1.0", state.currentVersionName)
        assertNull(state.availableVersionName)
        assertNull(state.errorKind)
        assertNull(state.skippedVersion)
        assertNull(state.promptDismissedVersion)
    }

    @Test
    fun check_finds_newer_version_and_enters_available() {
        val manager = newManager()
        checker.result = { ReleaseInfo(tag = "v0.2.0", versionName = "0.2.0") }
        manager.checkManually()
        val state = manager.state.value
        assertEquals(UpdatePhase.AVAILABLE, state.phase)
        assertEquals("0.2.0", state.availableVersionName)
        assertNull(state.errorKind)
        assertEquals(1, checker.calls)
    }

    @Test
    fun check_treats_missing_same_older_and_invalid_versions_as_up_to_date() {
        val results = listOf<() -> ReleaseInfo?>(
            { null },
            { ReleaseInfo(tag = "v0.1.0", versionName = "0.1.0") },
            { ReleaseInfo(tag = "v0.0.9", versionName = "0.0.9") },
            { ReleaseInfo(tag = "latest", versionName = "latest") },
        )
        results.forEach { result ->
            val manager = newManager()
            checker.result = result
            manager.checkManually()
            assertEquals(UpdatePhase.UP_TO_DATE, manager.state.value.phase)
            assertNull(manager.state.value.availableVersionName)
        }
    }

    @Test
    fun foreground_auto_check_is_throttled_for_sixty_seconds() {
        val manager = newManager()
        manager.onForeground()
        assertEquals(1, checker.calls)
        assertEquals(UpdatePhase.UP_TO_DATE, manager.state.value.phase)

        now += 30_000L
        manager.onForeground()
        assertEquals(1, checker.calls)

        now += 29_999L
        manager.onForeground()
        assertEquals(1, checker.calls)

        now += 1L
        manager.onForeground()
        assertEquals(2, checker.calls)
    }

    @Test
    fun manual_check_bypasses_throttle() {
        val manager = newManager()
        manager.onForeground()
        assertEquals(1, checker.calls)

        checker.result = { ReleaseInfo(tag = "v0.2.0", versionName = "0.2.0") }
        now += 1_000L
        manager.checkManually()
        assertEquals(2, checker.calls)
        assertEquals(UpdatePhase.AVAILABLE, manager.state.value.phase)
    }

    @Test
    fun auto_check_is_skipped_while_update_is_available_or_ready() {
        val manager = availableManager()
        now += 60_000L
        manager.onForeground()
        assertEquals(1, checker.calls)
        assertEquals(UpdatePhase.AVAILABLE, manager.state.value.phase)

        downloader.steps = listOf(ProgressStep(100, 100))
        manager.downloadUpdate()
        assertEquals(UpdatePhase.READY, manager.state.value.phase)
        now += 60_000L
        manager.onForeground()
        assertEquals(1, checker.calls)
        assertEquals(UpdatePhase.READY, manager.state.value.phase)
    }

    @Test
    fun skip_persists_version_and_suppresses_auto_check_until_manual_check() {
        val manager = availableManager()
        manager.skipVersion()
        val skipped = manager.state.value
        assertEquals(UpdatePhase.UP_TO_DATE, skipped.phase)
        assertNull(skipped.availableVersionName)
        assertEquals("0.2.0", skipped.skippedVersion)
        assertEquals("0.2.0", skippedStore.value)

        now += 60_000L
        manager.onForeground()
        assertEquals(UpdatePhase.UP_TO_DATE, manager.state.value.phase)
        assertNull(manager.state.value.availableVersionName)
        assertEquals(2, checker.calls)

        manager.checkManually()
        assertEquals(UpdatePhase.AVAILABLE, manager.state.value.phase)
        assertNull(skippedStore.value)
        assertNull(manager.state.value.skippedVersion)
    }

    @Test
    fun skipped_version_survives_restart() {
        val first = availableManager()
        first.skipVersion()

        val second = newManager()
        second.onForeground()
        assertEquals(UpdatePhase.UP_TO_DATE, second.state.value.phase)
        assertEquals("0.2.0", second.state.value.skippedVersion)

        second.checkManually()
        assertEquals(UpdatePhase.AVAILABLE, second.state.value.phase)
        assertNull(skippedStore.value)
    }

    @Test
    fun dismiss_prompt_suppresses_auto_prompt_for_same_version_until_manual_check() {
        val manager = availableManager()
        manager.dismissPrompt()
        assertEquals(UpdatePhase.UP_TO_DATE, manager.state.value.phase)
        assertEquals("0.2.0", manager.state.value.promptDismissedVersion)
        assertNull(manager.state.value.availableVersionName)

        now += 60_000L
        manager.onForeground()
        assertEquals(UpdatePhase.UP_TO_DATE, manager.state.value.phase)
        assertEquals("0.2.0", manager.state.value.promptDismissedVersion)

        manager.checkManually()
        assertEquals(UpdatePhase.AVAILABLE, manager.state.value.phase)
        assertNull(manager.state.value.promptDismissedVersion)
    }

    @Test
    fun download_success_verifies_promotes_and_marks_ready() {
        val manager = availableManager()
        downloader.steps = listOf(ProgressStep(50, 100), ProgressStep(100, 100))
        downloader.payload = byteArrayOf(7, 8, 9)
        manager.downloadUpdate()

        val state = manager.state.value
        assertEquals(UpdatePhase.READY, state.phase)
        assertEquals("0.2.0", state.availableVersionName)
        assertNull(state.progress)
        assertEquals(1, downloader.calls)
        assertEquals(1, verifier.calls)
        assertEquals("0.2.0", verifier.validated.single().second)
        assertFalse(storage.tempFile.exists())
        assertTrue(storage.apkFile.exists())
        assertTrue(storage.isVerifiedFileIntact())
        assertEquals("0.2.0", storage.readVerification()?.versionName)
    }

    @Test
    fun download_progress_emits_only_when_percent_changes_or_second_elapses() {
        val manager = availableManager()
        downloader.progressReader = { manager.state.value.progress }
        downloader.steps = listOf(
            ProgressStep(0, 1000, elapsedMillis = 0),
            ProgressStep(4, 1000, elapsedMillis = 100),
            ProgressStep(6, 1000, elapsedMillis = 100),
            ProgressStep(10, 1000, elapsedMillis = 100),
            ProgressStep(15, 1000, elapsedMillis = 100),
            ProgressStep(20, 1000, elapsedMillis = 100),
            ProgressStep(21, 1000, elapsedMillis = 1_000),
        )
        manager.downloadUpdate()

        assertEquals(UpdatePhase.READY, manager.state.value.phase)
        val progressValues = downloader.observedProgress
        assertEquals(7, progressValues.size)
        assertEquals(0f, progressValues[0]!!, 0.00001f)
        assertEquals(0f, progressValues[1]!!, 0.00001f)
        assertEquals(0f, progressValues[2]!!, 0.00001f)
        assertEquals(10f / 1000f, progressValues[3]!!, 0.00001f)
        assertEquals(10f / 1000f, progressValues[4]!!, 0.00001f)
        assertEquals(20f / 1000f, progressValues[5]!!, 0.00001f)
        assertEquals(21f / 1000f, progressValues[6]!!, 0.00001f)
    }

    @Test
    fun cancel_download_keeps_temp_file_and_returns_to_available() {
        val manager = availableManager()
        val gate = CompletableDeferred<Unit>()
        downloader.gate = gate
        downloader.steps = listOf(ProgressStep(50, 100))
        manager.downloadUpdate()
        assertEquals(UpdatePhase.DOWNLOADING, manager.state.value.phase)
        assertTrue(storage.tempFile.exists())

        manager.cancelDownload()
        val state = manager.state.value
        assertEquals(UpdatePhase.AVAILABLE, state.phase)
        assertEquals("0.2.0", state.availableVersionName)
        assertNull(state.progress)
        assertNull(state.errorKind)
        assertTrue(storage.tempFile.exists())
        assertFalse(storage.apkFile.exists())
    }

    @Test
    fun verify_failure_deletes_temp_file_and_retry_redownloads() {
        val manager = availableManager()
        verifier.failure = UpdateException(UpdateErrorKind.VERIFY_FAILED, "校验失败")
        downloader.steps = listOf(ProgressStep(100, 100))
        manager.downloadUpdate()

        val errorState = manager.state.value
        assertEquals(UpdatePhase.ERROR, errorState.phase)
        assertEquals(UpdateErrorKind.VERIFY_FAILED, errorState.errorKind)
        assertEquals("0.2.0", errorState.availableVersionName)
        assertFalse(storage.tempFile.exists())
        assertFalse(storage.apkFile.exists())

        verifier.failure = null
        manager.retry()
        assertEquals(UpdatePhase.READY, manager.state.value.phase)
        assertEquals(2, downloader.calls)
    }

    @Test
    fun download_failure_keeps_temp_file_and_retry_redownloads() {
        val manager = availableManager()
        downloader.failure = UpdateException(UpdateErrorKind.DOWNLOAD_FAILED, "连接中断")
        manager.downloadUpdate()

        val errorState = manager.state.value
        assertEquals(UpdatePhase.ERROR, errorState.phase)
        assertEquals(UpdateErrorKind.DOWNLOAD_FAILED, errorState.errorKind)
        assertTrue(storage.tempFile.exists())

        downloader.failure = null
        manager.retry()
        assertEquals(UpdatePhase.READY, manager.state.value.phase)
        assertEquals(2, downloader.calls)
    }

    @Test
    fun check_failure_sets_error_and_retry_rechecks() {
        val manager = newManager()
        checker.result = { throw UpdateException(UpdateErrorKind.NETWORK, "离线") }
        manager.checkManually()
        assertEquals(UpdatePhase.ERROR, manager.state.value.phase)
        assertEquals(UpdateErrorKind.NETWORK, manager.state.value.errorKind)

        checker.result = { ReleaseInfo(tag = "v0.2.0", versionName = "0.2.0") }
        manager.retry()
        assertEquals(UpdatePhase.AVAILABLE, manager.state.value.phase)
        assertEquals(2, checker.calls)
    }

    @Test
    fun install_with_permission_revalidates_then_launches_installer() {
        val manager = readyManager()
        assertEquals(1, verifier.calls)

        manager.installUpdate()
        assertEquals(UpdatePhase.INSTALLING_EXTERNAL, manager.state.value.phase)
        assertEquals(2, verifier.calls)
        assertEquals(1, installer.launches)
        assertEquals(0, installer.settingsOpened)
    }

    @Test
    fun install_without_permission_opens_settings_and_resumes_after_grant() {
        val manager = readyManager()
        installer.permissionGranted = false
        manager.installUpdate()
        assertEquals(UpdatePhase.READY, manager.state.value.phase)
        assertEquals(1, installer.settingsOpened)
        assertEquals(0, installer.launches)

        installer.permissionGranted = true
        checker.result = { null }
        now += 60_000L
        manager.onForeground()
        assertEquals(UpdatePhase.INSTALLING_EXTERNAL, manager.state.value.phase)
        assertEquals(1, installer.launches)

        manager.onForeground()
        assertEquals(UpdatePhase.UP_TO_DATE, manager.state.value.phase)
        assertEquals(1, installer.launches)
    }

    @Test
    fun install_detects_tampered_file_before_launch_and_retry_redownloads() {
        val manager = readyManager()
        storage.apkFile.appendBytes(byteArrayOf(9))

        manager.installUpdate()
        assertEquals(UpdatePhase.ERROR, manager.state.value.phase)
        assertEquals(UpdateErrorKind.VERIFY_FAILED, manager.state.value.errorKind)
        assertEquals(0, installer.launches)
        assertFalse(storage.apkFile.exists())
        assertNull(storage.readVerification())

        manager.retry()
        assertEquals(UpdatePhase.READY, manager.state.value.phase)
        assertEquals(2, downloader.calls)
    }

    @Test
    fun install_failure_can_be_retried() {
        val manager = readyManager()
        installer.launchFailure = UpdateException(UpdateErrorKind.INSTALL_FAILED, "无法拉起")
        manager.installUpdate()
        assertEquals(UpdatePhase.ERROR, manager.state.value.phase)
        assertEquals(UpdateErrorKind.INSTALL_FAILED, manager.state.value.errorKind)

        installer.launchFailure = null
        manager.retry()
        assertEquals(UpdatePhase.INSTALLING_EXTERNAL, manager.state.value.phase)
        assertEquals(1, installer.launches)
    }

    @Test
    fun reopen_installer_revalidates_and_relaunches() {
        val manager = readyManager()
        manager.installUpdate()
        assertEquals(1, installer.launches)
        assertEquals(2, verifier.calls)

        manager.reopenInstaller()
        assertEquals(UpdatePhase.INSTALLING_EXTERNAL, manager.state.value.phase)
        assertEquals(2, installer.launches)
        assertEquals(3, verifier.calls)
    }

    private data class ProgressStep(val downloaded: Long, val total: Long, val elapsedMillis: Long = 0)

    private class FakeChecker : UpdateChecker {
        var calls = 0
        var result: () -> ReleaseInfo? = { null }

        override suspend fun check(): ReleaseInfo? {
            calls += 1
            return result()
        }
    }

    private class FakeDownloader(
        private val storage: UpdateStorage,
        private val advanceClock: (Long) -> Unit,
    ) : UpdateDownloader {
        var calls = 0
        var steps: List<ProgressStep> = listOf(ProgressStep(0, 100), ProgressStep(50, 100), ProgressStep(100, 100))
        var payload: ByteArray = byteArrayOf(1, 2, 3)
        var failure: UpdateException? = null
        var gate: CompletableDeferred<Unit>? = null
        var progressReader: () -> Float? = { null }
        val observedProgress = mutableListOf<Float?>()

        override suspend fun download(
            release: ReleaseInfo,
            onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        ): File {
            calls += 1
            steps.forEach { step ->
                advanceClock(step.elapsedMillis)
                onProgress(step.downloaded, step.total)
                observedProgress.add(progressReader())
            }
            gate?.let { pending ->
                storage.tempFile.writeBytes(byteArrayOf(1))
                pending.await()
            }
            failure?.let { exception ->
                storage.tempFile.writeBytes(byteArrayOf(1))
                throw exception
            }
            storage.tempFile.writeBytes(payload)
            return storage.tempFile
        }
    }

    private class FakeVerifier : UpdateApkVerifier {
        var calls = 0
        var failure: UpdateException? = null
        val validated = mutableListOf<Pair<File, String>>()

        override fun validate(file: File, expectedVersionName: String) {
            calls += 1
            validated.add(file to expectedVersionName)
            failure?.let { throw it }
        }
    }

    private class FakeInstaller : InstallLauncher {
        var permissionGranted = true
        var settingsOpened = 0
        var launches = 0
        var launchFailure: UpdateException? = null

        override fun canRequestPackageInstalls(): Boolean = permissionGranted

        override fun openUnknownSourcesSettings() {
            settingsOpened += 1
        }

        override fun launchInstall(apkFile: File) {
            launchFailure?.let { throw it }
            launches += 1
        }

        override fun resetLaunchGuard() = Unit
    }

    private class FakeSkippedStore : SkippedVersionStore {
        var value: String? = null
        override fun load(): String? = value
        override fun save(versionName: String?) {
            value = versionName
        }
    }
}
