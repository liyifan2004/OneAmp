#!/usr/bin/env bash
# 依赖方向与网络边界检查（2026-12-23 起允许自动更新使用的 INTERNET）：
#   1. :core 不得出现 android.* 依赖；:app -> :core 单向依赖。
#   2. 不引入第三方网络库；源码中的网络调用只允许出现在 app 的 update 包内。
#   3. :core 不得出现网络调用。
set -euo pipefail

cd "$(dirname "$0")/.."

export JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home}"
export PATH="$JAVA_HOME/bin:$PATH"

failed=0

fail() {
    echo "check-deps: FAIL - $1" >&2
    failed=1
}

# --- 1. 依赖方向 ---
core_deps="$(./gradlew --console=plain -q :core:dependencies --configuration runtimeClasspath)"
if printf '%s\n' "$core_deps" | grep -Eiq '(com\.android|androidx\.|android\.arch|org\.jetbrains\.android)'; then
    fail ":core 的 runtimeClasspath 出现了 Android 依赖"
    printf '%s\n' "$core_deps" | grep -Ei '(com\.android|androidx\.|android\.arch|org\.jetbrains\.android)' >&2
fi

if grep -rnE '^[[:space:]]*import[[:space:]]+android\.' core/src; then
    fail ":core 源码导入了 android.*"
fi

if ! grep -q 'project(":core")' app/build.gradle.kts; then
    fail ":app 未依赖 :core"
fi
if grep -q 'project(":app")' core/build.gradle.kts; then
    fail ":core 不得依赖 :app"
fi

# --- 2. 禁第三方网络库 ---
if grep -rniE '(okhttp|retrofit|ktor|volley)' \
    --include='*.kts' --include='*.toml' \
    --exclude-dir=build --exclude-dir=.gradle --exclude-dir=.git .; then
    fail "构建配置引入了第三方网络库"
fi

# --- 3. 网络调用只能出现在 app/update 包 ---
net_pattern='(java\.net\.|HttpURLConnection|URLConnection|HttpsURLConnection|new[[:space:]]+Socket\(|Socket\()'

if grep -rnE "$net_pattern" \
    --include='*.kt' --include='*.java' \
    --exclude-dir=build --exclude-dir=.gradle --exclude-dir=.git core/src; then
    fail ":core 出现了网络调用"
fi

if [ -d app/src ]; then
    if grep -rnE "$net_pattern" \
        --include='*.kt' --include='*.java' \
        --exclude-dir=build --exclude-dir=.gradle --exclude-dir=.git app/src \
        | grep -v 'app/src/main/java/com/liyifan/oneamp/update/' | grep -vE ':[[:space:]]*(//|\*)'; then
        fail "网络调用出现在 app/update 包之外"
    fi
fi

if [ "$failed" -ne 0 ]; then
    echo "check-deps: 未通过" >&2
    exit 1
fi

echo "check-deps: 通过（:app -> :core，:core 无 Android 依赖，无第三方网络库，网络调用限于 app/update 包）"
