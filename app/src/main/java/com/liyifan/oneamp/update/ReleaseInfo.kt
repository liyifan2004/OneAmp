// [INPUT]: 无外部依赖（仅 Kotlin 标准库）
// [OUTPUT]: 提供 ReleaseInfo（tag 与去 v 的 versionName）与 ReleaseEndpoints（最新发布地址、APK 下载地址模板）
// [POS]: app/update 的发布端地址契约。UpdateChecker 返回 ReleaseInfo，HttpUpdateDownloader 用 versionName 拼下载地址。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.update

data class ReleaseInfo(
    val tag: String,
    val versionName: String,
)

object ReleaseEndpoints {
    const val REPOSITORY = "liyifan2004/OneAmp"
    const val GITHUB_ORIGIN = "https://github.com"
    const val LATEST_RELEASE_URL = "$GITHUB_ORIGIN/$REPOSITORY/releases/latest"
    const val APK_ASSET_NAME = "app-release.apk"

    fun apkDownloadUrl(versionName: String): String = "$GITHUB_ORIGIN/$REPOSITORY/releases/download/v$versionName/$APK_ASSET_NAME"
}
