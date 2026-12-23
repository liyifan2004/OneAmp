module: app/
level: L2
parent: ../CLAUDE.md

members:
  build.gradle.kts: Android 应用模块构建（applicationId com.liyifan.oneamp，compileSdk 36，minSdk 26，targetSdk 36），依赖 :core 与 Compose，启用 Roborazzi，截图输出到 src/test/screenshots
  src/main/AndroidManifest.xml: 应用清单，声明 5 项权限（含 FOREGROUND_SERVICE_SPECIAL_USE，无联网权限）、MainActivity、specialUse 前台服务 BoostService 与 BootReceiver（BOOT_COMPLETED / MY_PACKAGE_REPLACED）
  src/main/res/values/strings.xml: 应用名、通知与主界面全部中文文案
  src/main/java/com/liyifan/oneamp/MainActivity.kt: 入口 Activity，收集 BoostState 渲染 MainScreen，接线滑杆与开关，首次开启前请求 POST_NOTIFICATIONS
  src/main/java/com/liyifan/oneamp/data/SettingsStore.kt: SharedPreferences 持久化 BoostSettings，读写均经 BoostSettingsCodec
  src/main/java/com/liyifan/oneamp/state/BoostState.kt: EffectStatus 枚举、BoostUiState 状态模型与进程内单例状态源
  src/main/java/com/liyifan/oneamp/effect/EffectController.kt: LoudnessEnhancer(0) 封装，提供 apply/updateGain/release 并以 EffectException 上报失败
  src/main/java/com/liyifan/oneamp/effect/OutputDeviceName.kt: 输出设备名纯规则与当前查询，按蓝牙 A2DP/SCO、有线耳机/耳麦、USB 耳麦优先级回退内置扬声器
  src/main/java/com/liyifan/oneamp/service/BoostService.kt: specialUse 前台服务，持有唯一 EffectController，处理启动/增益更新/关闭动作、常驻通知、设备变化重建、失败 300ms 重试与 START_STICKY 自恢复
  src/main/java/com/liyifan/oneamp/service/BoostNotification.kt: IMPORTANCE_LOW 静音渠道与常驻通知（显示百分比与 dB，带「关闭」动作）
  src/main/java/com/liyifan/oneamp/service/BoostCommands.kt: 界面到持久化与服务的命令入口（syncState/refreshOutputDevice/previewPercent/commitPercent/setEnabled）
  src/main/java/com/liyifan/oneamp/service/BootReceiver.kt: 开机与应用更新广播入口，enabled=true 时启动 BoostService
  src/main/java/com/liyifan/oneamp/ui/MainScreen.kt: 单页无状态 M3 界面：主数字与 dB、放大倍数卡、设备信息卡
  src/main/java/com/liyifan/oneamp/ui/theme/OneAmpTheme.kt: Material 3 动态取色主题，跟随系统深浅色
  src/test/java/com/liyifan/oneamp/effect/OutputDeviceNameTest.kt: 输出设备名解析规则测试
  src/test/java/com/liyifan/oneamp/data/SettingsStoreTest.kt: 设置持久化与损坏回退测试
  src/test/java/com/liyifan/oneamp/service/BootReceiverTest.kt: 恢复广播白名单与 enabled 判定测试
  src/test/java/com/liyifan/oneamp/service/BoostServiceTest.kt: 服务启动、粘性重启、增益更新与关闭流程测试
  src/test/java/com/liyifan/oneamp/service/BoostNotificationTest.kt: 常驻通知内容、渠道重要度与关闭动作测试
  src/test/java/com/liyifan/oneamp/service/BoostCommandsTest.kt: 命令入口的预览、落点持久化、开关与服务启动测试
  src/test/java/com/liyifan/oneamp/ui/MainScreenTest.kt: 主界面开启/关闭/错误状态文案测试
  src/test/java/com/liyifan/oneamp/ui/screenshots/ScreenshotTest.kt: Roborazzi 截图测试，记录浅/深 × 开启 200%/关闭 100% 共 4 张
  src/test/screenshots/: Roborazzi 截图基线（boost_on_200_light、boost_on_200_dark、boost_off_100_light、boost_off_100_dark）

protocol: 变更时更新此头部，然后检查 CLAUDE.md
