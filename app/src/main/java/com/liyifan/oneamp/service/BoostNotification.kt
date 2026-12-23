// [INPUT]: 依赖 android.app.Notification/NotificationChannel/NotificationManager/PendingIntent、androidx.core.app.NotificationCompat 与 ContextCompat、MainActivity、R.string 与 :core 的 GainPolicy
// [OUTPUT]: 提供 BoostNotification：创建 IMPORTANCE_LOW 静音渠道、构建常驻通知（显示当前百分比与 dB，带「关闭」动作）与更新/取消通知
// [POS]: app 通知唯一封装（R7）。BoostService 持有它并负责前台登记；「关闭」动作以 PendingIntent 回到 BoostService 的 DISABLE 动作。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.liyifan.oneamp.MainActivity
import com.liyifan.oneamp.R
import com.liyifan.oneamp.core.GainPolicy

class BoostNotification(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun ensureChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.notification_channel_description)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    fun build(percent: Int): Notification {
        val percentText = GainPolicy.formatPercent(percent)
        val dbText = GainPolicy.formatDb(GainPolicy.mbFromPercent(percent))
        val openIntent = PendingIntent.getActivity(
            context,
            REQUEST_OPEN,
            Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val disableIntent = PendingIntent.getService(
            context,
            REQUEST_DISABLE,
            Intent(context, BoostService::class.java).setAction(BoostService.ACTION_DISABLE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(context.getString(R.string.notification_text, percentText, dbText))
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(0, context.getString(R.string.action_disable), disableIntent)
            .build()
    }

    fun update(percent: Int) {
        manager.notify(BoostService.NOTIFICATION_ID, build(percent))
    }

    fun cancel() {
        manager.cancel(BoostService.NOTIFICATION_ID)
    }

    private companion object {
        const val CHANNEL_ID = "oneamp_boost"
        const val REQUEST_OPEN = 0
        const val REQUEST_DISABLE = 1
    }
}
