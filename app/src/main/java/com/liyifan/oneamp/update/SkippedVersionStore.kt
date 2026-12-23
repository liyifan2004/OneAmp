// [INPUT]: 依赖 Android 的 Context/SharedPreferences
// [OUTPUT]: 提供 SkippedVersionStore 接口与 SharedPreferencesSkippedVersionStore（oneamp_update 偏好文件中持久化 skippedVersion）
// [POS]: app/update 「忽略此版本」的唯一持久化入口。UpdateManager 仅通过接口读写，测试用内存实现替换。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.update

import android.content.Context

interface SkippedVersionStore {
    fun load(): String?
    fun save(versionName: String?)
}

class SharedPreferencesSkippedVersionStore(context: Context) : SkippedVersionStore {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun load(): String? = preferences.getString(KEY_SKIPPED_VERSION, null)

    override fun save(versionName: String?) {
        val editor = preferences.edit()
        if (versionName == null) {
            editor.remove(KEY_SKIPPED_VERSION)
        } else {
            editor.putString(KEY_SKIPPED_VERSION, versionName)
        }
        editor.apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "oneamp_update"
        const val KEY_SKIPPED_VERSION = "skipped_version"
    }
}
