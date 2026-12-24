// [INPUT]: 依赖 SharedPreferences、:core 的 BoostSettings / BoostSettingsCodec 与 EnginePreference
// [OUTPUT]: 提供 SettingsStore：load 读取持久化 BoostSettings（缺失或损坏回退默认），save 以 BoostSettingsCodec 固定文本写入；loadEnginePreference / saveEnginePreference 读写引擎偏好（缺失或非法回退 AUTO）
// [POS]: app 持久化边界。BoostSettings 只存编码后的单个字符串，格式归 :core 的 BoostSettingsCodec；引擎偏好只存枚举名，解析归 :core 的 EnginePreference。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.data

import android.content.Context
import com.liyifan.oneamp.core.BoostSettings
import com.liyifan.oneamp.core.BoostSettingsCodec
import com.liyifan.oneamp.core.EnginePreference

class SettingsStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun load(): BoostSettings = BoostSettingsCodec.decode(preferences.getString(KEY_SETTINGS, null))

    fun save(settings: BoostSettings) {
        preferences.edit().putString(KEY_SETTINGS, BoostSettingsCodec.encode(settings)).apply()
    }

    fun loadEnginePreference(): EnginePreference = EnginePreference.parse(preferences.getString(KEY_ENGINE_PREFERENCE, null))

    fun saveEnginePreference(preference: EnginePreference) {
        preferences.edit().putString(KEY_ENGINE_PREFERENCE, preference.name).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "oneamp_settings"
        const val KEY_SETTINGS = "boost_settings"
        const val KEY_ENGINE_PREFERENCE = "engine_preference"
    }
}
