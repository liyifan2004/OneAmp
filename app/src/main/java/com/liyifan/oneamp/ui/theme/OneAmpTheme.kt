// [INPUT]: 依赖 androidx.compose.material3.MaterialTheme/lightColorScheme/darkColorScheme/dynamicLightColorScheme/dynamicDarkColorScheme、android.os.Build、androidx.compose.runtime.Composable、isSystemInDarkTheme 与 LocalContext
// [OUTPUT]: 提供 OneAmpTheme：Android 12+ 跟随系统深浅色使用 Material 3 动态取色，低版本回退官方 M3 默认配色
// [POS]: ui/theme 的唯一主题文件。全部界面在 OneAmpTheme 内渲染；不定义任何自定义颜色、字号或形状。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

@Composable
fun OneAmpTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val ctx = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
