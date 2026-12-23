module: core/
level: L2
parent: ../CLAUDE.md

members:
  build.gradle.kts: 纯 Kotlin JVM 模块构建，仅测试依赖 JUnit，无 Android 依赖
  src/main/kotlin/com/liyifan/oneamp/core/GainPolicy.kt: 增益纯规则：百分比夹取与 5% 步进、百分比与 mB 互转、关键档磁吸、百分比与 dB 文案格式化
  src/main/kotlin/com/liyifan/oneamp/core/TilePresentation.kt: 磁贴展示映射：TileEffectState 枚举与 TilePresentation（label 固定 OneAmp，active 与 subtitle 按 RUNNING/ERROR/OFF 三分支）
  src/main/kotlin/com/liyifan/oneamp/core/BoostSettings.kt: 持久化设置模型 BoostSettings（enabled 开关与 percent 百分比，默认关闭 200%）
  src/main/kotlin/com/liyifan/oneamp/core/BoostSettingsCodec.kt: 设置编解码器，固定文本 enabled=<bool>;percent=<int>，非法输入回退默认、越界 percent 夹取
  src/main/kotlin/com/liyifan/oneamp/core/VersionNames.kt: 版本名纯规则：normalize 去 v/V 前缀与 -/+ 后缀；compare 按 3 段数字逐位比较，解析失败返回 0
  src/main/kotlin/com/liyifan/oneamp/core/ReleaseLocation.kt: 从 302 Location 解析 /releases/tag/<tag>，去 query/fragment、支持绝对 URL 与相对路径、纯 Kotlin 百分号解码
  src/main/kotlin/com/liyifan/oneamp/core/ResumeDecision.kt: ResumeAction 枚举与 classify：206 追加、200/412 重写、416 有字节时校验，其余失败
  src/main/kotlin/com/liyifan/oneamp/core/UpdateErrorKind.kt: 更新错误分类枚举与 retryable 扩展属性（仅 NETWORK / DOWNLOAD_FAILED 可重试）
  src/test/kotlin/com/liyifan/oneamp/core/GainPolicyTest.kt: GainPolicy 全函数与边界值测试
  src/test/kotlin/com/liyifan/oneamp/core/TilePresentationTest.kt: TilePresentation 的 label、active 与 subtitle 三分支测试
  src/test/kotlin/com/liyifan/oneamp/core/BoostSettingsCodecTest.kt: BoostSettingsCodec 编解码、回退与夹取测试
  src/test/kotlin/com/liyifan/oneamp/core/VersionNamesTest.kt: VersionNames 归一化、比较与非法输入测试
  src/test/kotlin/com/liyifan/oneamp/core/ReleaseLocationTest.kt: ReleaseLocation 绝对/相对 Location、查询片段剥离、解码与失败测试
  src/test/kotlin/com/liyifan/oneamp/core/ResumeDecisionTest.kt: ResumeDecision 全部响应分类与边界测试
  src/test/kotlin/com/liyifan/oneamp/core/UpdateErrorKindTest.kt: retryable 各枚举值测试

protocol: 变更时更新此头部，然后检查 CLAUDE.md
