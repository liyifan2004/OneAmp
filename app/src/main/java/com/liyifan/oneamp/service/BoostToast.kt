// [INPUT]: 依赖 android.widget.Toast、Context、R.string 与 :core 的 ToastMessage、GainPolicy.formatPercent
// [OUTPUT]: 提供 BoostToast：text 把 ToastMessage 映射到 strings.xml 文案，show 以 applicationContext 弹短 Toast
// [POS]: app 切换反馈唯一出口（05-M4规格 D）。BoostService、BoostToggleActivity 与 MainActivity 只调用它，不自行拼文案。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.service

import android.content.Context
import android.widget.Toast
import com.liyifan.oneamp.R
import com.liyifan.oneamp.core.GainPolicy
import com.liyifan.oneamp.core.ToastMessage

object BoostToast {
    private const val NO_PERCENT = 0

    fun text(context: Context, message: ToastMessage, percent: Int = NO_PERCENT): String = when (message) {
        ToastMessage.ENABLED -> context.getString(R.string.toast_enabled, GainPolicy.formatPercent(percent))
        ToastMessage.DISABLED -> context.getString(R.string.toast_disabled)
        ToastMessage.UNSUPPORTED -> context.getString(R.string.toast_unsupported)
    }

    fun show(context: Context, message: ToastMessage, percent: Int = NO_PERCENT) {
        val appContext = context.applicationContext
        Toast.makeText(appContext, text(appContext, message, percent), Toast.LENGTH_SHORT).show()
    }
}
