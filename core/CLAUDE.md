module: core/
level: L2
parent: ../CLAUDE.md

members:
  build.gradle.kts: 纯 Kotlin JVM 模块构建，仅测试依赖 JUnit，无 Android 依赖
  src/main/kotlin/com/liyifan/oneamp/core/GainPolicy.kt: 增益纯规则（100–500%）：百分比夹取与 5% 步进、百分比与 mB / dB 互转、关键档 100/150/200/250/300/400/500 磁吸、百分比与 dB 文案格式化
  src/main/kotlin/com/liyifan/oneamp/core/TilePresentation.kt: 磁贴展示映射：TileEffectState 枚举与 TilePresentation（label 固定 OneAmp，active 与 subtitle 按 RUNNING/ERROR/OFF 三分支，from(enabled, error, percent) 按开启态现算，forTarget 给出点击后的乐观展示）
  src/main/kotlin/com/liyifan/oneamp/core/TileToggle.kt: 切换目标纯规则：ToggleTarget（Enable(percent) / Disable）与 TileToggle.resolve(enabled, persisted) 以进程内 enabled 定方向、持久化 percent 定开启目标
  src/main/kotlin/com/liyifan/oneamp/core/EnginePreference.kt: 引擎偏好枚举 EnginePreference（AUTO / DYNAMICS_PROCESSING / EQUALIZER / LOUDNESS_ENHANCER），next 循环切换与 parse 解析回退 AUTO
  src/main/kotlin/com/liyifan/oneamp/core/ToggleToast.kt: 切换反馈映射：ToastMessage 枚举与 ToggleToast（目标态与失败到文案种类）
  src/main/kotlin/com/liyifan/oneamp/core/BoostSettings.kt: 持久化设置模型 BoostSettings（enabled 开关与 percent 百分比，默认关闭 200%）
  src/main/kotlin/com/liyifan/oneamp/core/BoostSettingsCodec.kt: 设置编解码器，固定文本 enabled=<bool>;percent=<int>，非法输入回退默认、越界 percent 夹取
  src/main/kotlin/com/liyifan/oneamp/core/VersionNames.kt: 版本名纯规则：normalize 去 v/V 前缀与 -/+ 后缀；compare 按 3 段数字逐位比较，解析失败返回 0
  src/main/kotlin/com/liyifan/oneamp/core/ReleaseLocation.kt: 从 302 Location 解析 /releases/tag/<tag>，去 query/fragment、支持绝对 URL 与相对路径、纯 Kotlin 百分号解码
  src/main/kotlin/com/liyifan/oneamp/core/ResumeDecision.kt: ResumeAction 枚举与 classify：206 追加、200/412 重写、416 有字节时校验，其余失败
  src/main/kotlin/com/liyifan/oneamp/core/UpdateErrorKind.kt: 更新错误分类枚举与 retryable 扩展属性（仅 NETWORK / DOWNLOAD_FAILED 可重试）
  src/test/kotlin/com/liyifan/oneamp/core/GainPolicyTest.kt: GainPolicy 全函数与边界值测试
  src/test/kotlin/com/liyifan/oneamp/core/TilePresentationTest.kt: TilePresentation 的 label、active 与 subtitle 三分支测试（含 500%），以及 from(enabled, error, percent) 开启含 IDLE、错误、关闭规则测试
  src/test/kotlin/com/liyifan/oneamp/core/TileToggleTest.kt: TileToggle.resolve（进程内 enabled 定方向、冷进程按持久化 percent 开启）、乐观磁贴展示与 Toast 文案种类映射测试
  src/test/kotlin/com/liyifan/oneamp/core/EnginePreferenceTest.kt: EnginePreference 循环顺序与解析回退测试
  src/test/kotlin/com/liyifan/oneamp/core/BoostSettingsCodecTest.kt: BoostSettingsCodec 编解码、回退与夹取测试
  src/test/kotlin/com/liyifan/oneamp/core/VersionNamesTest.kt: VersionNames 归一化、比较与非法输入测试
  src/test/kotlin/com/liyifan/oneamp/core/ReleaseLocationTest.kt: ReleaseLocation 绝对/相对 Location、查询片段剥离、解码与失败测试
  src/test/kotlin/com/liyifan/oneamp/core/ResumeDecisionTest.kt: ResumeDecision 全部响应分类与边界测试
  src/test/kotlin/com/liyifan/oneamp/core/UpdateErrorKindTest.kt: retryable 各枚举值测试

protocol: 变更时更新此头部，然后检查 CLAUDE.md
