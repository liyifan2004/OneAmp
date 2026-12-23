// [INPUT]: 依赖 SharedPreferences、:core 的 BoostSettings 与 BoostSettingsCodec
// [OUTPUT]: 提供 SettingsStore：load 读取持久化 BoostSettings（缺失或损坏回退默认），save 以 BoostSettingsCodec 固定文本写入
// [POS]: app 持久化边界。只存编码后的单个字符串；不解释格式，格式归 :core 的 BoostSettingsCodec。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.data

import android.content.Context
import com.liyifan.oneamp.core.BoostSettings
import com.liyifan.oneamp.core.BoostSettingsCodec

class SettingsStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun load(): BoostSettings = BoostSettingsCodec.decode(preferences.getString(KEY_SETTINGS, null))

    fun save(settings: BoostSettings) {
        preferences.edit().putString(KEY_SETTINGS, BoostSettingsCodec.encode(settings)).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "oneamp_settings"
        const val KEY_SETTINGS = "boost_settings"
    }
}
