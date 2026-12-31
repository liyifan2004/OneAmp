# OneAmp —— 执行会话操作手册

**一句话**：系统级音量放大器——非 root，把整机输出声音放大到最高 500%，后台常驻无感。

## 仓库地图

| 路径 | 内容 |
|---|---|
| `01-设计原则.md` | **第零原则**：审美优先，采用 Material 3 + 动态取色；禁止清单与看图验收 |
| `02-MVP规格.md` | **MVP 唯一事实源**：范围、模型、规则 R1–R12、UI、门禁、任务卡 |
| `03-自动更新规格.md` | **自动更新唯一事实源**：版本契约、检查 / 下载 / 校验 / 安装、更新卡 UI、发布脚本 |
| `04-快捷设置磁贴规格.md` | **控制中心磁贴唯一事实源**：`BoostTileService`、磁贴展示映射、长按进 App、添加到控制中心 |
| `05-M4-体验修复.md` | **M4 修复唯一事实源**：增益引擎（DynamicsProcessing → Equalizer → LoudnessEnhancer）、磁贴即时反馈与冷启动、Toast、后台与权限引导 |
| `08-UIUX改版与500.md` | **M7 唯一事实源**：500% 倍率上限 + 首页 UI/UX 改版 + 11 张截图清单 |
| `core/` | 纯 Kotlin JVM：`GainPolicy`、`BoostSettings` + `BoostSettingsCodec`、`TilePresentation`、`TileToggle`、`ToggleToast`、`EnginePreference`、`VersionNames`、`ReleaseLocation`、`ResumeDecision`、`UpdateErrorKind` + `retryable` |
| `app/` | Android：`OneAmpApplication`、`MainActivity`、`BoostToggleActivity`（磁贴透明跳板）、`EffectController` + 三个增益引擎（DynamicsProcessing / Equalizer / LoudnessEnhancer）+ `OutputChannelCount`、`BoostService`、`BoostCommands`、`BoostToast`、`BootReceiver`、`SettingsStore`、`GuideStore`、Compose UI（含软件更新卡、「添加到控制中心」「后台与权限」及「更多设置」bottom sheet：后台与权限 + 排查引擎偏好）、主题、`tile/` 包（`BoostTileService` / `TileRefresh`）、`update/` 包（检查 / 下载 / 校验 / 安装 / 状态机） |
| `scripts/gate.sh` | 一条命令跑完门禁 |
| `scripts/check-deps.sh` | 依赖方向 + 网络边界（只允许 `app/update/` 内调网络；禁第三方网络库） |
| `scripts/check-design.sh` | 第零原则自动门禁（禁自定义颜色/字号/形状/渐变） |
| `scripts/release.sh` | 发布脚本：递增 `appVersionCode`、写 `appVersionName`、门禁、assembleRelease、apksigner、tag、gh release、push（主控执行） |

**签名**：`keystore.properties` + `keystore/oneamp-release.jks` 已在本地（gitignore，不入库）；`signingConfigs.release` 从它读取，缺失回退 debug 签名。**执行会话不要碰 keystore 文件、不要生成密钥。**

## 环境

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
export PATH="$JAVA_HOME/bin:$PATH"
# local.properties 已含：sdk.dir=/Users/liyifan/Library/Android/sdk
```

Gradle wrapper / AGP 8.13.2 / Kotlin 2.4.21 / Compose BOM 2026.06.00；`compileSdk 36`、`minSdk 26`、`targetSdk 36`。
参考工程：`~/Projects/OneWake`（app/build.gradle.kts、主题、截图测试写法均可参照；**只读，不改动**）。

## 常用命令

```bash
./scripts/gate.sh                    # 门禁：core 测试 → app 单测 → detekt/ktlint → assembleDebug → check-deps → check-design
./gradlew :core:test                 # 只跑 core 单测
./gradlew :app:assembleDebug         # 出 debug APK
./gradlew recordRoborazziDebug       # 生成截图（app/src/test/screenshots/）
```

## 硬规则

1. **不改规格**。`01-设计原则.md` 与 `02-MVP规格.md` 只读；有疑问就在汇报里提问，最多 3 个问题，问完停下等回复。
2. **第零原则优先**：审美 > 功能。界面只用 Material 3 官方组件 / 颜色 / 字体 / 形状令牌；不写颜色字面量、不自定义字号、不用渐变和手绘。
3. **不越范围**。规格 §1「不做」里的东西一律不碰。
4. **网络边界**：仅自动更新使用网络——`INTERNET` 权限只服务 GitHub Releases；`java.net` / 网络调用只能在 `app/src/main/java/com/liyifan/oneamp/update/` 内出现；不引入第三方网络库。
5. **不碰别人的东西**：不动 `~/Projects` 下其他项目；**不动正在运行的模拟器**（不要 `adb install` / `adb shell` / kill emulator）。
6. **不新增第三方依赖**，除非规格里写了。
7. **不生成签名密钥**、不发版、不推送远端。
8. 红灯先行：先写失败的测试，再写实现。
9. **门禁必须证明能失败**：故意写坏一处（例如加一行 `Color(0xFF000000)`）确认 `check-design.sh` 变红，再恢复。

## 汇报格式（每卡结束）

```
A 做了什么（关键文件）
B 门禁输出（最后 20 行）+ APK 路径
C 疑问 / 未决（最多 3 条）
D 截图路径（改了 UI 必须给，4 张）
```
