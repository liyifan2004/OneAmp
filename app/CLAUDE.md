module: app/
level: L2
parent: ../CLAUDE.md

members:
  build.gradle.kts: Android 应用模块构建（applicationId com.liyifan.oneamp，compileSdk 36，minSdk 26，targetSdk 36），versionCode 取 appVersionCode（起始 1，由 release.sh 递增），versionName 取 libs.versions.appVersionName，release 签名读 keystore.properties 缺失回退 debug，开启 BuildConfig，依赖 :core 与 Compose，启用 Roborazzi，截图输出到 src/test/screenshots
  src/main/AndroidManifest.xml: 应用清单，声明 8 项权限（含 INTERNET、REQUEST_INSTALL_PACKAGES、REQUEST_IGNORE_BATTERY_OPTIMIZATIONS）、application 类 OneAmpApplication、MainActivity（含 QS_TILE_PREFERENCES 入口）、无界面透明跳板 BoostToggleActivity（exported=false、excludeFromRecents、noHistory、Theme.Transparent）、specialUse 前台服务 BoostService、快捷设置磁贴服务 BoostTileService（BIND_QUICK_SETTINGS_TILE）、BootReceiver 与 FileProvider（只暴露 filesDir/updates/）
  src/main/res/values/strings.xml: 应用名、磁贴标签、添加到控制中心、通知与主界面（含 Hero 状态标签、切换引擎按钮、效果器空值占位与 100% 无放大文案）、切换 Toast、更多设置底部弹层（后台与权限 + 排查引擎偏好）、软件更新卡全部中文文案
  src/main/res/values/themes.xml: Theme.Transparent 透明无动画窗口主题，只服务 BoostToggleActivity 无界面跳板
  src/main/res/drawable/ic_tile_boost.xml: 24dp volume_up 矢量磁贴图标，tint 取 ?android:attr/colorControlNormal
  src/main/res/xml/update_file_paths.xml: FileProvider 路径白名单，只暴露 files-path updates/
  src/main/java/com/liyifan/oneamp/OneAmpApplication.kt: 进程入口，onCreate 调用 TileRefresh.install 挂载磁贴刷新
  src/main/java/com/liyifan/oneamp/MainActivity.kt: 入口 Activity，收集 BoostState 与 UpdateManager.state 渲染 MainScreen，接线滑杆/开关（实际切换弹 Toast）、添加到控制中心（API 33+ requestAddTileService，低版本或异常静默）、更多设置弹层（电池优化/应用信息/通知权限 + 引擎偏好循环切换并立即重应用）与更新卡回调，引导弹层可见态用 rememberGuideSheetVisible 在旋转后保留，首次成功开启且未允许电池优化时自动弹一次（E4），onResume 刷新安装权限、权限状态与输出设备名
  src/main/java/com/liyifan/oneamp/BoostToggleActivity.kt: 无界面透明跳板，以 BoostState.enabled 与持久化 percent 经 TileToggle.resolve 推导目标并执行命令后 finish，失败回滚 BoostState（enabled=false、IDLE、基线 effectiveMb）并请求磁贴刷新后弹不支持 Toast，不绘制 UI
  src/main/java/com/liyifan/oneamp/data/SettingsStore.kt: SharedPreferences 持久化 BoostSettings（读写经 BoostSettingsCodec）与 EnginePreference（缺失或非法回退 AUTO）
  src/main/java/com/liyifan/oneamp/data/GuideStore.kt: SharedPreferences 持久化 batteryGuideShown 引导标记
  src/main/java/com/liyifan/oneamp/state/BoostState.kt: EffectStatus 枚举、BoostUiState 状态模型（engineName 默认空串）与进程内单例状态源（update/reset 后触发 onChanged 钩子），磁贴展示与点击目标的唯一依据
  src/main/java/com/liyifan/oneamp/tile/BoostTileService.kt: 快捷设置磁贴服务，onStartListening 以 BoostState 经 TilePresentation.from 现算；onClick 以 BoostState.enabled 定方向、SettingsStore.load().percent 定开启目标并立即乐观更新，直接下发命令，后台启动被拒时用 startActivityAndCollapse 拉起 BoostToggleActivity，失败按 BoostState 回滚并提示不支持
  src/main/java/com/liyifan/oneamp/tile/TileRefresh.kt: 磁贴刷新挂点，install 挂到 BoostState.onChanged，requestListeningStateSilently 静默请求系统刷新
  src/main/java/com/liyifan/oneamp/effect/BoostEngine.kt: 效果引擎契约 BoostEngine/EngineFactory、EngineState 与引擎名常量
  src/main/java/com/liyifan/oneamp/effect/EffectController.kt: 效果器唯一封装，按 EngineCandidate 列表与 EnginePreference 排序探测（非 AUTO 先试选定引擎，失败回退 AUTO 顺序），第一个成功者生效并返回 EngineState，updateGain/release 管理当前引擎，失败抛 EffectException
  src/main/java/com/liyifan/oneamp/effect/DynamicsProcessingEngine.kt: 首选引擎，session 0 的 DynamicsProcessing 按输出声道数（回退 2）构建 Config 并 setPreferredFrameDuration(10f)，设 inputGain=dbFromPercent 并启用 limiter（-1 dB / 1 ms / 60 ms / ratio 10），关 preEq/mbc/postEq，apply 失败释放已创建 effect
  src/main/java/com/liyifan/oneamp/effect/EqualizerEngine.kt: 次选引擎，session 0 的 Equalizer 全频段提升到 equalizerBandTargetMillibels 目标，无正增益能力时抛异常回退下一引擎
  src/main/java/com/liyifan/oneamp/effect/LoudnessEnhancerEngine.kt: 兜底引擎，session 0 的 LoudnessEnhancer 设 targetGain=mbFromPercent 并回读
  src/main/java/com/liyifan/oneamp/effect/OutputChannelCount.kt: 输出设备声道数纯规则与当前查询，取最大正声道数，否则回退 2
  src/main/java/com/liyifan/oneamp/effect/OutputDeviceName.kt: 输出设备名纯规则与当前查询，按蓝牙 A2DP/SCO、有线耳机/耳麦、USB 耳麦优先级回退内置扬声器
  src/main/java/com/liyifan/oneamp/service/BoostService.kt: specialUse 前台服务，持有唯一 EffectController（注入输出声道数查询），处理启动/增益更新/关闭动作、按持久化引擎偏好应用引擎并成功回写 engineName、常驻通知、设备变化重建、失败 300ms 重试、START_STICKY 自恢复与用户切换 / 不支持 Toast
  src/main/java/com/liyifan/oneamp/service/BoostNotification.kt: IMPORTANCE_LOW 静音渠道与常驻通知（显示百分比与 dB，带「关闭」动作）
  src/main/java/com/liyifan/oneamp/service/BoostCommands.kt: 界面到持久化与服务的命令入口（syncState/refreshOutputDevice/previewPercent/commitPercent/setEnabled/disableViaService/reapplyEngine），开启失败不留脏持久化
  src/main/java/com/liyifan/oneamp/service/BoostToast.kt: 切换 Toast 文案映射与展示（ToastMessage → strings.xml）
  src/main/java/com/liyifan/oneamp/service/BootReceiver.kt: 开机与应用更新广播入口，enabled=true 时启动 BoostService
  src/main/java/com/liyifan/oneamp/ui/MainScreen.kt: 单页无状态 M3 界面：Hero（titleLarge 标题 + 状态标签 + 同基线主数字与 dB）、放大倍数卡（100–500 滑杆含 stateDescription 与跨关键档 CLOCK_TICK 触觉、100/200/300/400/500 FilterChip 快捷档位、开关与状态文案、ERROR 时「去更多设置切换引擎」）、设备信息卡（效果器显示 engineName，空值显示「—」，底部「添加到控制中心」「后台与权限」两个 TextButton）、按 visible 渲染的「更多设置」ModalBottomSheet（后台与权限 + 排查两组，已达成项按钮禁用，效果器引擎切换）、软件更新卡（按 UpdatePhase 渲染），页面底部 24dp 留白
  src/main/java/com/liyifan/oneamp/ui/BackgroundGuideState.kt: 更多设置弹层状态 BackgroundGuideState（含 enginePreference）、回调集合 BackgroundGuideActions（含 onCycleEnginePreference）与 rememberGuideSheetVisible 可保存可见态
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
  src/test/java/com/liyifan/oneamp/effect/OutputChannelCountTest.kt: 输出声道数解析与回退 2 测试
  src/test/java/com/liyifan/oneamp/effect/DynamicsProcessingEngineTest.kt: DynamicsProcessing 按注入声道数构建与非法声道数回退 2 测试
  src/test/java/com/liyifan/oneamp/effect/EqualizerEngineTest.kt: Equalizer 频段目标毫贝与无正增益能力抛异常测试
  src/test/java/com/liyifan/oneamp/data/SettingsStoreTest.kt: 设置与引擎偏好持久化、默认值、往返与损坏回退测试
  src/test/java/com/liyifan/oneamp/service/BootReceiverTest.kt: 恢复广播白名单与 enabled 判定测试
  src/test/java/com/liyifan/oneamp/service/BoostServiceTest.kt: 服务启动、粘性重启、增益更新与关闭流程测试
  src/test/java/com/liyifan/oneamp/service/BoostToastTest.kt: 切换 Toast 文案映射测试
  src/test/java/com/liyifan/oneamp/data/GuideStoreTest.kt: batteryGuideShown 标记默认值与持久化测试
  src/test/java/com/liyifan/oneamp/BoostToggleActivityTest.kt: 透明跳板按持久化设置开启（带用户标记）或关闭、失败回滚基线测试
  src/test/java/com/liyifan/oneamp/effect/EffectControllerTest.kt: 引擎探测顺序、引擎偏好优先与回退、连续 apply 释放旧引擎、全失败抛错、updateGain 委托与 release 测试
  src/test/java/com/liyifan/oneamp/service/BoostNotificationTest.kt: 常驻通知内容、渠道重要度与关闭动作测试
  src/test/java/com/liyifan/oneamp/service/BoostCommandsTest.kt: 命令入口的预览、落点持久化、开关、DISABLE 动作、reapplyEngine 与服务启动测试
  src/test/java/com/liyifan/oneamp/tile/BoostTileServiceTest.kt: 磁贴 onClick 以 BoostState 定方向（冷进程按持久化 percent 开启）、乐观展示、onStartListening 按 enabled/error 映射测试
  src/test/java/com/liyifan/oneamp/ui/MainScreenTest.kt: 主界面 Hero 状态标签与主数字、滑杆 stateDescription、快捷档位 FilterChip 选中与回调、跨关键档触觉判定、放大状态文案（含 100% 无放大）、ERROR 出路按钮、engineName 空值占位、设备卡按钮回调、更多设置弹层分组/已达成项禁用/引擎偏好切换与更新卡各 phase 文案/按钮测试
  src/test/java/com/liyifan/oneamp/ui/GuideSheetVisibilityTest.kt: 引导弹层可见态状态保存与恢复测试
  src/test/java/com/liyifan/oneamp/update/UrlPolicyTest.kt: URL 白名单、重定向解析与可重试状态码测试
  src/test/java/com/liyifan/oneamp/update/ProgressThrottleTest.kt: 进度节流规则测试
  src/test/java/com/liyifan/oneamp/update/UpdateStorageTest.kt: 临时包提升、标记读写与失配、校验器元数据测试
  src/test/java/com/liyifan/oneamp/update/ApkValidationRulesTest.kt: APK 校验规则与 SHA-256 指纹测试
  src/test/java/com/liyifan/oneamp/update/AndroidUpdateApkVerifierTest.kt: Android 校验器缺失/空/不可解析文件测试
  src/test/java/com/liyifan/oneamp/update/InstallPathPolicyTest.kt: 安装文件 canonical 路径断言测试
  src/test/java/com/liyifan/oneamp/update/UpdateInstallerTest.kt: 安装器目录外/缺失文件拒启测试
  src/test/java/com/liyifan/oneamp/update/UpdateManagerTest.kt: 状态机测试（节流、忽略/稍后、进度、取消、校验、安装引导与重试）
  src/test/java/com/liyifan/oneamp/ui/screenshots/ScreenshotTest.kt: Roborazzi 截图测试，记录浅色 8 张 + 深色 3 张共 11 张：浅/深 × 开启 200% / 关闭 100%、开启 500%、ERROR 态、更新卡 IDLE/AVAILABLE/DOWNLOADING/READY/ERROR 浅色与更多设置弹层浅色
  src/test/screenshots/: Roborazzi 截图基线 11 张（boost_on_200_light、boost_on_200_dark、boost_off_100_light、boost_off_100_dark、boost_on_500_light、boost_error_light、update_idle_light、update_available_light、update_downloading_light、update_ready_light、update_error_light、background_guide_light）

protocol: 变更时更新此头部，然后检查 CLAUDE.md
