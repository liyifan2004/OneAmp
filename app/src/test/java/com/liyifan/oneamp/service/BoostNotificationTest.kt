// [INPUT]: 依赖 JUnit、Robolectric（AndroidJUnit4/ApplicationProvider）、BoostNotification 与 android.app.Notification 常量
// [OUTPUT]: 提供通知测试：常驻标志、低重要度静音渠道、标题与「已放大 200%（+6.0 dB）」正文、单个「关闭」动作
// [POS]: app 通知单元测试。覆盖 02-MVP规格.md R7。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.service

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class BoostNotificationTest {
    private val application: Application = ApplicationProvider.getApplicationContext()

    @Test
    fun build_shows_ongoing_low_importance_notification_with_close_action() {
        val helper = BoostNotification(application)
        helper.ensureChannel()

        val notification = helper.build(200)
        assertEquals("OneAmp", notification.extras.getString(Notification.EXTRA_TITLE))
        assertEquals("已放大 200%（+6.0 dB）", notification.extras.getString(Notification.EXTRA_TEXT))
        assertTrue(notification.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertEquals(1, notification.actions.size)
        assertEquals("关闭", notification.actions[0].title)

        val channel = application.getSystemService(NotificationManager::class.java)
            .getNotificationChannel("oneamp_boost")
        assertNotNull(channel)
        assertEquals(NotificationManager.IMPORTANCE_LOW, channel.importance)
    }

    @Test
    fun build_formats_percent_and_db_from_requested_level() {
        val notification = BoostNotification(application).build(300)
        assertEquals("已放大 300%（+9.5 dB）", notification.extras.getString(Notification.EXTRA_TEXT))
    }

    @Test
    fun build_formats_500_percent_from_logarithm() {
        val notification = BoostNotification(application).build(500)
        assertEquals("已放大 500%（+14.0 dB）", notification.extras.getString(Notification.EXTRA_TEXT))
    }
}
