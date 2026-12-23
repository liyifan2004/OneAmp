#!/usr/bin/env bash
# 第零原则设计门禁（01-设计原则.md §2/§5）：
#   1. 界面代码不得出现自定义颜色 / 字号 / 字体样式 / 形状 / 渐变 / 手绘。
#   2. 主题文件必须使用 Material 3 动态取色并跟随系统深浅色。
set -euo pipefail

cd "$(dirname "$0")/.."

failed=0

fail() {
    echo "check-design: FAIL - $1" >&2
    failed=1
}

src_dir="app/src/main/java"
if [ ! -d "$src_dir" ]; then
    fail "找不到 app/src/main/java"
    echo "check-design: 未通过" >&2
    exit 1
fi

scan() {
    local pattern="$1"
    local label="$2"
    local hits
    hits="$(grep -rnE "$pattern" "$src_dir" --include='*.kt' || true)"
    if [ -n "$hits" ]; then
        fail "出现$label（01-设计原则.md §2 禁止）："
        printf '%s\n' "$hits" >&2
    fi
}

scan 'Color\(0x' '颜色字面量 Color(0x…)'
scan 'Color\.[A-Z][A-Za-z]*' '颜色常量 Color.Xxx'
scan 'fontSize[[:space:]]*=' '自定义 fontSize'
scan 'TextStyle\(' '自定义 TextStyle'
scan 'FontWeight\.' '自定义 FontWeight'
scan 'RoundedCornerShape\(' '自定义圆角形状'
scan 'CutCornerShape\(' '自定义切角形状'
scan 'Brush\.' '渐变 Brush'
scan 'Canvas\(' '手绘 Canvas'

theme_file="$src_dir/com/liyifan/oneamp/ui/theme/OneAmpTheme.kt"
if [ ! -f "$theme_file" ]; then
    fail "缺少主题文件 $theme_file"
else
    grep -q 'dynamicLightColorScheme' "$theme_file" || fail "主题未使用 dynamicLightColorScheme"
    grep -q 'dynamicDarkColorScheme' "$theme_file" || fail "主题未使用 dynamicDarkColorScheme"
    grep -q 'isSystemInDarkTheme' "$theme_file" || fail "主题未跟随系统深浅色"
fi

if [ "$failed" -ne 0 ]; then
    echo "check-design: 未通过" >&2
    exit 1
fi

echo "check-design: 通过（无自定义颜色/字号/形状/渐变，主题使用 Material 3 动态取色）"
