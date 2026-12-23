module: core/
level: L2
parent: ../CLAUDE.md

members:
  build.gradle.kts: 纯 Kotlin JVM 模块构建，仅测试依赖 JUnit，无 Android 依赖
  src/main/kotlin/com/liyifan/oneamp/core/GainPolicy.kt: 增益纯规则：百分比夹取与 5% 步进、百分比与 mB 互转、关键档磁吸、百分比与 dB 文案格式化
  src/main/kotlin/com/liyifan/oneamp/core/BoostSettings.kt: 持久化设置模型 BoostSettings（enabled 开关与 percent 百分比，默认关闭 200%）
  src/main/kotlin/com/liyifan/oneamp/core/BoostSettingsCodec.kt: 设置编解码器，固定文本 enabled=<bool>;percent=<int>，非法输入回退默认、越界 percent 夹取
  src/test/kotlin/com/liyifan/oneamp/core/GainPolicyTest.kt: GainPolicy 全函数与边界值测试
  src/test/kotlin/com/liyifan/oneamp/core/BoostSettingsCodecTest.kt: BoostSettingsCodec 编解码、回退与夹取测试

protocol: 变更时更新此头部，然后检查 CLAUDE.md
