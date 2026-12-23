#!/usr/bin/env bash
# 依赖方向与禁网检查：
#   1. :core 不得出现 android.* 依赖；:app -> :core 单向依赖。
#   2. 仓库源码、清单与合并清单不得出现 INTERNET 权限或联网调用。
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

# --- 2. 禁网 ---
if grep -rn 'android.permission.INTERNET' \
    --include='*.xml' --include='*.kt' --include='*.java' --include='*.kts' --include='*.gradle' \
    --exclude-dir=build --exclude-dir=.gradle --exclude-dir=.git .; then
    fail "发现 INTERNET 权限声明"
fi

if [ -d app/build/intermediates ]; then
    while IFS= read -r manifest; do
        if grep -q 'android.permission.INTERNET' "$manifest"; then
            fail "合并清单含 INTERNET 权限：$manifest"
        fi
    done < <(find app/build/intermediates -name 'AndroidManifest.xml' 2>/dev/null)
fi

if grep -rnE '(java\.net\.|HttpURLConnection|okhttp|retrofit|ktor|HttpClient|URLConnection|new[[:space:]]+Socket\(|Socket\()' \
    --include='*.kt' --include='*.java' --include='*.kts' \
    --exclude-dir=build --exclude-dir=.gradle --exclude-dir=.git core/src app/src; then
    fail "发现联网调用"
fi

if grep -rniE '(okhttp|retrofit|ktor|volley)' \
    --include='*.kts' --include='*.toml' \
    --exclude-dir=build --exclude-dir=.gradle --exclude-dir=.git .; then
    fail "构建配置引入了联网库"
fi

if [ "$failed" -ne 0 ]; then
    echo "check-deps: 未通过" >&2
    exit 1
fi

echo "check-deps: 通过（:app -> :core，:core 无 Android 依赖，无 INTERNET 权限与联网调用）"
