module: app/
level: L2
parent: ../CLAUDE.md

members:
  build.gradle.kts: Android 应用模块构建（applicationId com.liyifan.oneamp，compileSdk 36，minSdk 26，targetSdk 36），versionCode 取 appVersionCode（起始 1，由 release.sh 递增），versionName 取 libs.versions.appVersionName，release 签名读 keystore.properties 缺失回退 debug，开启 BuildConfig，依赖 :core 与 Compose，启用 Roborazzi，截图输出到 src/test/screenshots
  src/main/AndroidManifest.xml: 应用清单，声明 7 项权限（含 INTERNET 与 REQUEST_INSTALL_PACKAGES）、application 类 OneAmpApplication、MainActivity（含 QS_TILE_PREFERENCES 入口）、specialUse 前台服务 BoostService、快捷设置磁贴服务 BoostTileService（BIND_QUICK_SETTINGS_TILE）、BootReceiver 与 FileProvider（只暴露 filesDir/updates/）
  src/main/res/values/strings.xml: 应用名、磁贴标签、添加到控制中心、通知与主界面、软件更新卡全部中文文案
  src/main/res/drawable/ic_tile_boost.xml: 24dp volume_up 矢量磁贴图标，tint 取 ?android:attr/colorControlNormal
  src/main/res/xml/update_file_paths.xml: FileProvider 路径白名单，只暴露 files-path updates/
  src/main/java/com/liyifan/oneamp/OneAmpApplication.kt: 进程入口，onCreate 调用 TileRefresh.install 挂载磁贴刷新
  src/main/java/com/liyifan/oneamp/MainActivity.kt: 入口 Activity，收集 BoostState 与 UpdateManager.state 渲染 MainScreen，接线滑杆/开关、添加到控制中心（API 33+ requestAddTileService，低版本或异常静默）与更新卡回调，onResume 调用 UpdateManager.onForeground 并刷新安装权限与输出设备名
  src/main/java/com/liyifan/oneamp/data/SettingsStore.kt: SharedPreferences 持久化 BoostSettings，读写均经 BoostSettingsCodec
  src/main/java/com/liyifan/oneamp/state/BoostState.kt: EffectStatus 枚举、BoostUiState 状态模型与进程内单例状态源（update/reset 后触发 onChanged 钩子）
  src/main/java/com/liyifan/oneamp/tile/BoostTileService.kt: 快捷设置磁贴服务，onStartListening/onClick 从 BoostState 现算并经 TilePresentation 映射后 updateTile，onClick 切换开/关（关闭走 disableViaService）
  src/main/java/com/liyifan/oneamp/tile/TileRefresh.kt: 磁贴刷新挂点，install 挂到 BoostState.onChanged，requestListeningStateSilently 静默请求系统刷新
  src/main/java/com/liyifan/oneamp/effect/EffectController.kt: LoudnessEnhancer(0) 封装，提供 apply/updateGain/release 并以 EffectException 上报失败
  src/main/java/com/liyifan/oneamp/effect/OutputDeviceName.kt: 输出设备名纯规则与当前查询，按蓝牙 A2DP/SCO、有线耳机/耳麦、USB 耳麦优先级回退内置扬声器
  src/main/java/com/liyifan/oneamp/service/BoostService.kt: specialUse 前台服务，持有唯一 EffectController，处理启动/增益更新/关闭动作、常驻通知、设备变化重建、失败 300ms 重试与 START_STICKY 自恢复
  src/main/java/com/liyifan/oneamp/service/BoostNotification.kt: IMPORTANCE_LOW 静音渠道与常驻通知（显示百分比与 dB，带「关闭」动作）
  src/main/java/com/liyifan/oneamp/service/BoostCommands.kt: 界面到持久化与服务的命令入口（syncState/refreshOutputDevice/previewPercent/commitPercent/setEnabled/disableViaService）
  src/main/java/com/liyifan/oneamp/service/BootReceiver.kt: 开机与应用更新广播入口，enabled=true 时启动 BoostService
  src/main/java/com/liyifan/oneamp/ui/MainScreen.kt: 单页无状态 M3 界面：主数字与 dB、放大倍数卡、设备信息卡（含「添加到控制中心」TextButton）、软件更新卡（按 UpdatePhase 渲染）
  src/main/java/com/liyifan/oneamp/ui/UpdateActions.kt: 更新卡回调集合（检查/下载/取消/忽略/安装/重新打开安装器/重试）
  src/main/java/com/liyifan/oneamp/ui/theme/OneAmpTheme.kt: Material 3 动态取色主题，跟随系统深浅色
  src/main/java/com/liyifan/oneamp/update/UpdateException.kt: 结构化更新异常（kind + detail），app/update 统一错误类型
  src/main/java/com/liyifan/oneamp/update/ReleaseInfo.kt: ReleaseInfo 与 ReleaseEndpoints（releases/latest 与 v<versionName>/app-release.apk 地址）
  src/main/java/com/liyifan/oneamp/update/UpdateState.kt: UpdatePhase 枚举与 UpdateUiState 状态模型
  src/main/java/com/liyifan/oneamp/update/UrlPolicy.kt: https + 三域名白名单、重定向逐跳校验、重定向状态判定与 HttpRetryPolicy（408/429/5xx）
  src/main/java/com/liyifan/oneamp/update/UpdateChecker.kt: UpdateChecker 接口与 HttpUpdateChecker（不跟随重定向，只读 302 Location，404/无 tag 返回 null）
  src/main/java/com/liyifan/oneamp/update/UpdateStorage.kt: DownloadValidators 与 UpdateStorage（临时包、update.apk、校验器元数据、VERIFIED 标记与失配检测）
  src/main/java/com/liyifan/oneamp/update/UpdateDownloader.kt: UpdateDownloader 接口与 HttpUpdateDownloader（Range/If-Range 续传、412/416/200 处理、最多 4 次重试、30s/60s 超时、取消保留临时文件）
  src/main/java/com/liyifan/oneamp/update/UpdateApkVerifier.kt: UpdateApkVerifier 接口、ApkValidationRules、CertificateFingerprint 与 AndroidUpdateApkVerifier（包名、versionCode、versionName、签名证书 SHA-256 集合）
  src/main/java/com/liyifan/oneamp/update/UpdateInstaller.kt: InstallLauncher 接口、InstallPathPolicy（canonical 路径断言）与 UpdateInstaller（未知来源设置引导、FileProvider URI、ACTION_VIEW、AtomicBoolean 防重入）
  src/main/java/com/liyifan/oneamp/update/SkippedVersionStore.kt: SkippedVersionStore 接口与 SharedPreferences 实现（skippedVersion 持久化）
  src/main/java/com/liyifan/oneamp/update/ProgressThrottle.kt: 进度节流纯规则（≥1% 或 ≥1s 或 force 才 emit）与 percentOf
  src/main/java/com/liyifan/oneamp/update/UpdateManager.kt: 单例与 StateFlow 状态机：自动检查 60s 节流、手动检查清忽略、忽略/稍后、下载进度节流与取消、两次校验、未知来源返回续装、重开安装器、重试
  src/test/java/com/liyifan/oneamp/effect/OutputDeviceNameTest.kt: 输出设备名解析规则测试
  src/test/java/com/liyifan/oneamp/data/SettingsStoreTest.kt: 设置持久化与损坏回退测试
  src/test/java/com/liyifan/oneamp/service/BootReceiverTest.kt: 恢复广播白名单与 enabled 判定测试
  src/test/java/com/liyifan/oneamp/service/BoostServiceTest.kt: 服务启动、粘性重启、增益更新与关闭流程测试
  src/test/java/com/liyifan/oneamp/service/BoostNotificationTest.kt: 常驻通知内容、渠道重要度与关闭动作测试
  src/test/java/com/liyifan/oneamp/service/BoostCommandsTest.kt: 命令入口的预览、落点持久化、开关、DISABLE 动作与服务启动测试
  src/test/java/com/liyifan/oneamp/tile/BoostTileServiceTest.kt: 磁贴 onClick 开关分支、磁贴展示映射与 onStartListening 同步测试
  src/test/java/com/liyifan/oneamp/ui/MainScreenTest.kt: 主界面放大状态文案、添加到控制中心按钮回调与更新卡各 phase 文案/按钮测试
  src/test/java/com/liyifan/oneamp/update/UrlPolicyTest.kt: URL 白名单、重定向解析与可重试状态码测试
  src/test/java/com/liyifan/oneamp/update/ProgressThrottleTest.kt: 进度节流规则测试
  src/test/java/com/liyifan/oneamp/update/UpdateStorageTest.kt: 临时包提升、标记读写与失配、校验器元数据测试
  src/test/java/com/liyifan/oneamp/update/ApkValidationRulesTest.kt: APK 校验规则与 SHA-256 指纹测试
  src/test/java/com/liyifan/oneamp/update/AndroidUpdateApkVerifierTest.kt: Android 校验器缺失/空/不可解析文件测试
  src/test/java/com/liyifan/oneamp/update/InstallPathPolicyTest.kt: 安装文件 canonical 路径断言测试
  src/test/java/com/liyifan/oneamp/update/UpdateInstallerTest.kt: 安装器目录外/缺失文件拒启测试
  src/test/java/com/liyifan/oneamp/update/UpdateManagerTest.kt: 状态机测试（节流、忽略/稍后、进度、取消、校验、安装引导与重试）
  src/test/java/com/liyifan/oneamp/ui/screenshots/ScreenshotTest.kt: Roborazzi 截图测试，记录浅/深 × 开启 200%/关闭 100% 共 4 张，另加更新卡 IDLE/AVAILABLE/DOWNLOADING 浅色 3 张
  src/test/screenshots/: Roborazzi 截图基线（boost_on_200_light、boost_on_200_dark、boost_off_100_light、boost_off_100_dark、update_idle_light、update_available_light、update_downloading_light）

protocol: 变更时更新此头部，然后检查 CLAUDE.md
