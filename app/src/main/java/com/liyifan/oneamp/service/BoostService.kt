// [INPUT]: 依赖 Android 的 Service/Handler/AudioManager/AudioDeviceCallback/ServiceInfo、ContextCompat、:core 的 GainPolicy、EffectController、OutputChannelCount、OutputDeviceName、BoostNotification、SettingsStore 与 BoostState
// [OUTPUT]: 提供前台服务 BoostService（specialUse）：START/UPDATE_GAIN/DISABLE 动作处理、按持久化引擎偏好排序候选应用引擎并成功回写 engineName、常驻通知、输出设备变化重建（R4）、失败延迟 300ms 重试 1 次（R12）、START_STICKY 自恢复（R5）与用户切换 Toast（D）
// [POS]: app 效果器与全局通道的唯一持有者（R1/R4/R5/R7/R11/R12）。onDestroy 先释放效果器并撤销通知；进程死亡后由系统以空 Intent 重启并读取设置恢复。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import com.liyifan.oneamp.core.GainPolicy
import com.liyifan.oneamp.core.ToastMessage
import com.liyifan.oneamp.data.SettingsStore
import com.liyifan.oneamp.effect.EffectController
import com.liyifan.oneamp.effect.EffectException
import com.liyifan.oneamp.effect.OutputChannelCount
import com.liyifan.oneamp.effect.OutputDeviceName
import com.liyifan.oneamp.state.BoostState
import com.liyifan.oneamp.state.EffectStatus

class BoostService : Service() {
    private lateinit var effectController: EffectController
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var audioManager: AudioManager
    private lateinit var settingsStore: SettingsStore
    private lateinit var notification: BoostNotification
    private var deviceCallbackRegistered = false
    private var userInitiated = false

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            onOutputDevicesChanged()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            onOutputDevicesChanged()
        }
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(AudioManager::class.java)
        effectController = EffectController(
            EffectController.defaultCandidates { OutputChannelCount.current(audioManager) },
        )
        settingsStore = SettingsStore(this)
        notification = BoostNotification(this)
        notification.ensureChannel()
        audioManager.registerAudioDeviceCallback(deviceCallback, handler)
        deviceCallbackRegistered = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = when (intent?.action) {
        ACTION_DISABLE -> {
            userInitiated = false
            handleDisable()
            START_NOT_STICKY
        }
        ACTION_SET_GAIN -> {
            userInitiated = false
            if (!handleSetGain()) {
                stopSelf()
                START_NOT_STICKY
            } else {
                START_STICKY
            }
        }
        else -> {
            userInitiated = intent?.getBooleanExtra(EXTRA_USER_INITIATED, false) == true
            handleStartFromSettings()
            START_STICKY
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (deviceCallbackRegistered) {
            audioManager.unregisterAudioDeviceCallback(deviceCallback)
            deviceCallbackRegistered = false
        }
        effectController.release()
        BoostState.update { state ->
            if (state.status == EffectStatus.ERROR) {
                state
            } else {
                state.copy(
                    enabled = false,
                    status = EffectStatus.IDLE,
                    effectiveMb = GainPolicy.mbFromPercent(state.percent),
                )
            }
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        notification.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun handleStartFromSettings() {
        val settings = settingsStore.load()
        val deviceName = currentOutputDeviceName()
        BoostState.update {
            it.copy(enabled = settings.enabled, percent = settings.percent, outputDeviceName = deviceName)
        }
        if (!settings.enabled) {
            stopSelf()
            return
        }
        startForegroundNotification(settings.percent)
        applyEffect(settings.percent, allowRetry = true)
    }

    private fun handleSetGain(): Boolean {
        val state = BoostState.current()
        if (state.status != EffectStatus.RUNNING) {
            return false
        }
        val mb = GainPolicy.mbFromPercent(state.percent)
        try {
            val effectiveMb = effectController.updateGain(state.percent)
            BoostState.update { it.copy(effectiveMb = effectiveMb) }
            notification.update(state.percent)
        } catch (error: EffectException) {
            Log.w(TAG, "更新全局增益失败", error)
            enterError(state.percent, mb)
        }
        return true
    }

    private fun handleDisable() {
        settingsStore.save(settingsStore.load().copy(enabled = false))
        effectController.release()
        BoostState.update {
            it.copy(
                enabled = false,
                status = EffectStatus.IDLE,
                effectiveMb = GainPolicy.mbFromPercent(it.percent),
            )
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        notification.cancel()
        stopSelf()
        BoostToast.show(this, ToastMessage.DISABLED)
    }

    private fun onOutputDevicesChanged() {
        val deviceName = currentOutputDeviceName()
        val state = BoostState.current()
        BoostState.update { it.copy(outputDeviceName = deviceName) }
        if (!state.enabled || state.status != EffectStatus.RUNNING) {
            return
        }
        // R4：输出设备变化后释放并重建效果器，重新应用当前百分比。
        effectController.release()
        applyEffect(state.percent, allowRetry = true)
    }

    private fun applyEffect(percent: Int, allowRetry: Boolean) {
        handler.removeCallbacksAndMessages(null)
        val mb = GainPolicy.mbFromPercent(percent)
        try {
            val applied = effectController.apply(percent, settingsStore.loadEnginePreference())
            BoostState.update {
                it.copy(
                    enabled = true,
                    percent = percent,
                    effectiveMb = applied.effectiveMb,
                    status = EffectStatus.RUNNING,
                    outputDeviceName = currentOutputDeviceName(),
                    engineName = applied.engineName,
                )
            }
            notification.update(percent)
            notifyEnabledOnce(percent)
        } catch (error: EffectException) {
            Log.w(TAG, "应用全局响度增强失败", error)
            effectController.release()
            if (allowRetry) {
                handler.postDelayed({ applyEffect(percent, allowRetry = false) }, RETRY_DELAY_MS)
            } else {
                enterError(percent, mb)
            }
        }
    }

    private fun enterError(percent: Int, requestedMb: Int) {
        effectController.release()
        if (userInitiated) {
            userInitiated = false
            BoostToast.show(this, ToastMessage.UNSUPPORTED)
        }
        settingsStore.save(settingsStore.load().copy(enabled = false))
        BoostState.update {
            it.copy(
                enabled = false,
                percent = percent,
                effectiveMb = requestedMb,
                status = EffectStatus.ERROR,
                outputDeviceName = currentOutputDeviceName(),
            )
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        notification.cancel()
        stopSelf()
    }

    private fun startForegroundNotification(percent: Int) {
        val built = notification.build(percent)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, built, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, built)
        }
    }

    private fun notifyEnabledOnce(percent: Int) {
        if (!userInitiated) {
            return
        }
        userInitiated = false
        BoostToast.show(this, ToastMessage.ENABLED, percent)
    }

    private fun currentOutputDeviceName(): String = OutputDeviceName.current(audioManager)

    companion object {
        const val ACTION_START = "com.liyifan.oneamp.action.START"
        const val ACTION_SET_GAIN = "com.liyifan.oneamp.action.SET_GAIN"
        const val ACTION_DISABLE = "com.liyifan.oneamp.action.DISABLE"
        const val NOTIFICATION_ID = 2001
        const val EXTRA_USER_INITIATED = "com.liyifan.oneamp.extra.USER_INITIATED"

        const val RETRY_DELAY_MS = 300L
        private const val TAG = "BoostService"

        fun start(context: Context, userInitiated: Boolean = false) {
            val intent = Intent(context, BoostService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_USER_INITIATED, userInitiated)
            ContextCompat.startForegroundService(context, intent)
        }

        fun requestGainUpdate(context: Context) {
            val intent = Intent(context, BoostService::class.java).setAction(ACTION_SET_GAIN)
            context.startService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, BoostService::class.java))
        }
    }
}
