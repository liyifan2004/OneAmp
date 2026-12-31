# 02 · OneAmp MVP 规格（唯一事实源）

> 读者：主控与执行会话。用途：**MVP 的唯一基准**。执行会话只提问、不改规格。更新日期：2026-12-23。

## 0. 一句话

**系统级音量放大器——非 root，把整机输出声音放大到最高 500%，后台常驻无感。**

已验证的事实（2026-12-23，一加 15T / ColorOS 17 / Android 17）：`LoudnessEnhancer` 挂全局输出混音 **有效**（GOODEV Volume Booster 有效）；`DynamicsProcessing` 挂 session 0 **无效**（Wavelet 无效）。所以 MVP 只用 `LoudnessEnhancer`。

## 1. 范围

### 做（MVP）

1. 总开关 + 增益滑杆 100–500%（步进 5%，接近关键档 100/150/200/250/300/400/500 时磁吸；2026-12-31 由 300 提到 500）
2. 效果器：`LoudnessEnhancer(0)`（session 0 = 全局输出混音），`setTargetGain(mB)`；`mB = round(2000 · log10(percent/100))`（200%→602mB、300%→954mB、500%→1398mB）
3. 前台服务常驻（`specialUse`）+ 常驻通知（显示当前百分比，带「关闭」动作）
4. 持久化 `enabled + percent`；开机自动恢复（`BOOT_COMPLETED`）；应用更新后恢复（`MY_PACKAGE_REPLACED`）；进程被杀后 `START_STICKY` 重启并重新挂效果器
5. 输出设备变化（蓝牙连/断、耳机插拔）→ 重建效果器并重应用当前增益
6. 失败可观测：效果器构造 / 启用失败 → 界面明确显示「本机不支持全局响度增强」，绝不假装生效
7. `POST_NOTIFICATIONS` 运行时请求（Android 13+，首次开启时）
8. 单页 UI，严格遵循 `01-设计原则.md`
9. Roborazzi 截图 4 张：浅 / 深 × 开启 200% / 关闭 100%
10. 全中文文案

### 不做（MVP 之后）

- `DynamicsProcessing` 回退与其他效果器、自适应增益、压缩器、EQ、预设
- 快捷设置磁贴、widget、通知栏内滑杆
- 按 app 排除、按设备 profile、多语言
- 电池优化白名单引导（P1）
- 应用图标（MVP 用系统默认）

## 2. 技术栈与模块

- 复用 OneWake 版本组合：Gradle wrapper（已放好）、AGP 8.13.2、Kotlin 2.4.21、Compose BOM 2026.06.00；`compileSdk 36`、`minSdk 26`、`targetSdk 36`
- **`:core`** —— 纯 Kotlin JVM，禁止 `android.*`：`GainPolicy`、`BoostSettings` + `BoostSettingsCodec`
- **`:app`** —— Android 层：`EffectController`（LoudnessEnhancer 封装）、`BoostService`（前台服务）、`BootReceiver`、`SettingsStore`（SharedPreferences）、`MainActivity` + Compose UI + `ui/theme/OneAmpTheme.kt`
- 依赖方向只有一条：`:app → :core`
- 包名 / applicationId：`com.liyifan.oneamp`
- 依赖仅限 OneWake `app` 的子集：`core-ktx`、`activity-compose`、Compose BOM（`ui`、`ui-graphics`、`ui-tooling-preview`、`material3`、`ui-tooling` debug、`ui-test-manifest` debug）、测试：`junit`、`androidx-test-ext-junit`、`androidx-test-core-ktx`、`androidx-compose-ui-test-junit4`（截图测试的 `createComposeRule` 需要）、`robolectric`、`roborazzi`、`roborazzi-compose`、`roborazzi-junit-rule`。参考 `~/Projects/OneWake/app/build.gradle.kts` 与 `~/Projects/OneWake/gradle/libs.versions.toml`（已复制到本仓库），改 namespace/applicationId 与包名即可。**不引入其他第三方库。**

## 3. core 模型与规则

```kotlin
object GainPolicy {
    const val MIN_PERCENT = 100
    const val MAX_PERCENT = 500
    const val STEP_PERCENT = 5
    val KEY_LEVELS = listOf(100, 150, 200, 250, 300, 400, 500)

    fun clampPercent(p: Int): Int   // 夹到 [100, 500]，并四舍五入到最近的 STEP_PERCENT 倍数
    fun mbFromPercent(p: Int): Int  // round(2000 * log10(p / 100.0))：100→0，150→352，200→602，250→796，300→954，500→1398
    fun percentFromMb(mb: Int): Int // round(100 * 10^(mb / 2000.0)) 后再 clampPercent
    fun snapToKeyLevel(p: Int, threshold: Int = 3): Int  // 距某关键档 ≤ threshold 个百分点则吸附到该档，否则原值
    fun formatPercent(p: Int): String // "200%"
    fun formatDb(mb: Int): String     // "+6.0 dB"（1 位小数）；0 → "+0.0 dB"
}

data class BoostSettings(val enabled: Boolean, val percent: Int)  // 默认 BoostSettings(false, 200)

object BoostSettingsCodec {
    fun encode(s: BoostSettings): String        // 固定格式：enabled=true;percent=200
    fun decode(text: String?): BoostSettings    // null / 非法 → 默认；percent 越界 → clampPercent
}
```

`formatDb` 说明：`mB / 100.0` 保留 1 位小数并带正号（`+6.0 dB`）。`percentFromMb` 与 `mbFromPercent` 互为近似逆（round 误差 ≤1%）。

## 4. 平台层规则

- **R1** 开关开 → 启动前台服务 → 创建 `LoudnessEnhancer(0)` → `setTargetGain(mbFromPercent(percent))` → `setEnabled(true)`；开关关 → `release()` 效果器、停服务、撤通知。
- **R2** 增益变更（滑杆落点）→ 若已开启：立即 `setTargetGain`；无论开关都持久化 `percent`。
- **R3** 效果器构造或 `setEnabled` / `setTargetGain` 抛异常 → 状态 `Error`，UI 显示「本机不支持全局响度增强」，不假装成功。
- **R4** 输出设备变化（`AudioManager.registerAudioDeviceCallback`）→ 若已开启：释放并重建效果器 + 重新应用当前 `percent`。
- **R5** 进程被杀 → `START_STICKY` 重启 → 读设置，若 `enabled = true` 则自动重新开启。
- **R6** `BOOT_COMPLETED` 与 `MY_PACKAGE_REPLACED` → 若 `enabled = true`，启动服务恢复。
- **R7** 通知：常驻、`IMPORTANCE_LOW`（不响不震）、内容「OneAmp · 已放大 200%（+6.0 dB）」；带「关闭」动作（点击 → 停用并写回 `enabled=false`）。
- **R8** 首次开启若未授权 `POST_NOTIFICATIONS` → 由界面先请求；被拒绝不阻塞开启（前台服务照常运行，只是通知栏不显示）。
- **R9** 进程内状态源：单例 `BoostState`（`MutableStateFlow<BoostUiState>`），服务写、界面读。
  ```kotlin
  enum class EffectStatus { IDLE, RUNNING, ERROR }
  data class BoostUiState(
      val enabled: Boolean,
      val percent: Int,
      val effectiveMb: Int,          // 成功设置后 getTargetGain() 的回读值；失败用请求值
      val status: EffectStatus,
      val outputDeviceName: String,  // 简化判定：见下
  )
  ```
  `outputDeviceName`：遍历 `AudioManager.getDevices(GET_DEVICES_OUTPUTS)`，优先 `TYPE_BLUETOOTH_A2DP / TYPE_BLUETOOTH_SCO / TYPE_WIRED_HEADPHONES / TYPE_WIRED_HEADSET / TYPE_USB_HEADSET` 取其一并显示其 `productName`，否则「内置扬声器」。
- **R10** 数值显示：主数字 = `formatPercent(percent)`；副行 = `formatDb(mbFromPercent(percent))`；关闭时仍显示预选档位与 dB。
- **R11** 效果器状态释放顺序：`release()` 必须在切回前完成；`BoostService.onDestroy` 也要 `release()`，避免泄漏全局 effect 导致下一次构造失败（效果器占用冲突）。
- **R12** 立即重建效果器（R4 / R5）失败时最多重试 1 次（延迟 300ms）；再失败进 `Error`。

## 5. 权限与清单

- `MODIFY_AUDIO_SETTINGS`、`POST_NOTIFICATIONS`、`FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_SPECIAL_USE`、`RECEIVE_BOOT_COMPLETED`
- service 声明：`android:foregroundServiceType="specialUse"` 且内嵌
  `<property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" android:value="system wide audio loudness enhancement"/>`
- **禁止 `INTERNET`**（门禁检查）
- 不申请蓝牙权限（`registerAudioDeviceCallback` 不需要）

## 6. UI（遵循 `01-设计原则.md`，文案待用户审）

> 2026-12-31 起，UI 版式以 `08-UIUX改版与500.md` §B 为准（本节保留为初版记录）。

```
Scaffold(containerColor = colorScheme.background)
 └ Column(fillMaxSize, padding(horizontal = 24.dp))
     Spacer(32.dp)
     Text("OneAmp", style = titleSmall, color = onSurfaceVariant)
     Spacer(12.dp)
     Text("200%", style = displayLarge, color = primary if enabled else onSurface)   // 主数字
     Text("+6.0 dB", style = titleMedium, color = onSurfaceVariant)
     Spacer(24.dp)
     Card {
        Column(padding 20.dp) {
           Text("放大倍数", style = titleMedium)
           Slider(value = percent, range = 100f..500f, onValueChange, onValueChangeFinished = snapToKeyLevel)
           Row(SpaceBetween) { Text("100%", labelSmall, onSurfaceVariant); Text("500%", …) }
           HorizontalDivider()
           Row(SpaceBetween, CenterVertically) {
              Column { Text("启用放大", titleMedium); Text(状态文案, bodySmall, onSurfaceVariant) }
              Switch(checked = enabled)
           }
        }
     }
     Spacer(16.dp)
     Card {
        Column(padding 20.dp) {
           Row: Text("效果器", bodyMedium, onSurfaceVariant) — Text("LoudnessEnhancer", bodyMedium)
           Row: Text("输出设备", bodyMedium, onSurfaceVariant) — Text(outputDeviceName, bodyMedium)
        }
     }
```

状态文案：
- `enabled && status == RUNNING` → 「正在放大 · 后台常驻中」
- `status == ERROR` → 「本机不支持全局响度增强」（用 `colorScheme.error`，开关显示关）
- 其他 → 「已暂停」

## 7. 门禁（一条命令）

`./scripts/gate.sh` 依次执行并在任一步失败时退出非 0：

1. `./gradlew :core:test`
2. `./gradlew :app:testDebugUnitTest`
3. `./gradlew detekt ktlintCheck`
4. `./gradlew :app:assembleDebug`
5. `scripts/check-deps.sh`：`:core` 不得出现 `android.*` 依赖；仓库不得出现 `INTERNET` 权限与联网调用
6. `scripts/check-design.sh`：第零原则自动门禁（禁 `Color(0x` / `Color.Xxx` / `fontSize =` / `TextStyle(` / `FontWeight.` / `RoundedCornerShape(` / `Brush.`；主题文件必须含 `dynamicLightColorScheme` 与 `dynamicDarkColorScheme`）

截图命令：`./gradlew recordRoborazziDebug`（输出 `app/src/test/screenshots/`，4 张）。

**门禁必须证明能失败**：先故意写坏一处（如在 UI 里加 `Color(0xFF000000)`）确认 `check-design.sh` 变红，再恢复。

### 7.1 主控决策（2026-12-23，M1 验收后）

- 依赖清单补 `androidx-compose-ui-test-junit4`（截图测试必需，已补入 §2）。
- `ERROR` 时把持久化 `enabled` 置为 `false`，避免重启后反复报错；R6 不变。
- `getTargetGain()` 在 API 35/36 返回 `float`，回读用 `roundToInt()` 得 mB；真机若回读异常再修。
- 截图 4 张主控看图验收通过（`app/src/test/screenshots/`）。

## 8. 任务卡

| 卡 | 内容 | 完成标志 |
|---|---|---|
| M1 | 脚手架（`:core` + `:app` + 主题 + 截图测试）+ 单测 + 门禁脚本（含一次故意变红）+ UI + 服务 + 截图 | `./scripts/gate.sh` 全绿 + APK 路径 + 4 张截图路径 |

## 9. 待真机验证（留给用户）

1. 开启后 YouTube / 本地播放器 / 播客是否变响；切后台、锁屏后是否持续
2. 300% 听感是否失真、是否有价值
3. 蓝牙耳机连 / 断后是否仍生效
4. 重启手机后是否自动恢复
5. 长时间后台是否被 ColorOS 杀掉（被杀 → P1 电池优化白名单引导）
