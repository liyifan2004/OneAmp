#!/usr/bin/env bash
# OneAmp 门禁：按 02-MVP规格.md §7 顺序执行全部检查，任一步失败即退出非 0。
set -euo pipefail

cd "$(dirname "$0")/.."

export JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home}"
export PATH="$JAVA_HOME/bin:$PATH"

step() {
    echo ""
    echo "==> $1"
    shift
    "$@"
}

step "1/6 :core 单元测试" ./gradlew --console=plain :core:test
step "2/6 :app 单元测试" ./gradlew --console=plain :app:testDebugUnitTest
step "3/6 detekt + ktlintCheck" ./gradlew --console=plain detekt ktlintCheck
step "4/6 :app:assembleDebug" ./gradlew --console=plain :app:assembleDebug
step "5/6 依赖方向与禁网检查" ./scripts/check-deps.sh
step "6/6 第零原则设计门禁" ./scripts/check-design.sh

apk="$(pwd)/app/build/outputs/apk/debug/app-debug.apk"
echo ""
echo "==> 门禁全部通过"
echo "APK: $apk"
