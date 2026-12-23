#!/usr/bin/env bash
# OneAmp 发布脚本（03-自动更新规格.md §1）：
#   检查参数/工作区干净/在 main → 递增 versionCode、写 appVersionName → 跑 scripts/gate.sh
#   → assembleRelease → apksigner verify → commit chore(release): v<x.y.z> + tag → gh release create → push main 与 tag
# 用法: scripts/release.sh <x.y.z> "<发布说明>"
set -euo pipefail

usage() {
    echo "用法: scripts/release.sh <x.y.z> \"<发布说明>\"" >&2
    exit 1
}

[ "$#" -eq 2 ] || usage
version="$1"
notes="$2"

if ! printf '%s' "$version" | grep -Eq '^[0-9]+\.[0-9]+\.[0-9]+$'; then
    echo "release: 版本号必须形如 x.y.z（例如 0.2.0）" >&2
    exit 1
fi
if [ -z "${notes//[[:space:]]/}" ]; then
    echo "release: 发布说明不能为空" >&2
    exit 1
fi

cd "$(dirname "$0")/.."

export JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home}"
export PATH="$JAVA_HOME/bin:$PATH"

if [ -n "$(git status --porcelain)" ]; then
    echo "release: 工作区不干净，请先提交或清理" >&2
    exit 1
fi

branch="$(git rev-parse --abbrev-ref HEAD)"
if [ "$branch" != "main" ]; then
    echo "release: 必须在 main 分支发布（当前 $branch）" >&2
    exit 1
fi

if ! command -v gh >/dev/null 2>&1; then
    echo "release: 未安装 gh CLI" >&2
    exit 1
fi

version_code_file="app/build.gradle.kts"
toml_file="gradle/libs.versions.toml"

current_code="$(sed -nE 's/^val appVersionCode = ([0-9]+)$/\1/p' "$version_code_file")"
if [ -z "$current_code" ]; then
    echo "release: 在 $version_code_file 中未找到 val appVersionCode = <n>" >&2
    exit 1
fi
next_code=$((current_code + 1))
sed -i '' -E "s/^val appVersionCode = [0-9]+$/val appVersionCode = ${next_code}/" "$version_code_file"

sed -i '' -E "s/^appVersionName = \"[^\"]*\"$/appVersionName = \"${version}\"/" "$toml_file"
if ! grep -q "^appVersionName = \"${version}\"$" "$toml_file"; then
    echo "release: 写入 appVersionName 失败" >&2
    exit 1
fi
echo "release: versionCode ${current_code} -> ${next_code}，appVersionName -> ${version}"

./scripts/gate.sh

./gradlew --console=plain :app:assembleRelease

apk="app/build/outputs/apk/release/app-release.apk"
if [ ! -f "$apk" ]; then
    echo "release: 未找到 $apk" >&2
    exit 1
fi

sdk_dir="$(sed -nE 's/^sdk\.dir=(.*)$/\1/p' local.properties)"
apksigner="$(ls -d "$sdk_dir"/build-tools/* 2>/dev/null | sort -V | tail -1)/apksigner"
if [ ! -x "$apksigner" ]; then
    echo "release: 未找到 apksigner" >&2
    exit 1
fi
"$apksigner" verify --print-certs "$apk"

tag="v${version}"
git add "$version_code_file" "$toml_file"
git commit -m "chore(release): ${tag}"
git tag -a "$tag" -m "OneAmp ${tag}"

git push origin main
git push origin "$tag"

gh release create "$tag" "$apk" --title "OneAmp ${tag}" --notes "$notes"

echo "release: 已发布 ${tag}（资产 app-release.apk）"
