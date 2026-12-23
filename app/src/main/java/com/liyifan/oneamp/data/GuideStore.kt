// [INPUT]: 依赖 SharedPreferences
// [OUTPUT]: 提供 GuideStore：isBatteryGuideShown 读取「首次成功开启自动弹后台与权限」标记，markBatteryGuideShown 置位
// [POS]: app 引导持久化边界（05-E4）。只存单个布尔标记，独立于 BoostSettings 设置编码。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.data

import android.content.Context

class GuideStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun isBatteryGuideShown(): Boolean = preferences.getBoolean(KEY_BATTERY_GUIDE_SHOWN, false)

    fun markBatteryGuideShown() {
        preferences.edit().putBoolean(KEY_BATTERY_GUIDE_SHOWN, true).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "oneamp_guide"
        const val KEY_BATTERY_GUIDE_SHOWN = "battery_guide_shown"
    }
}
