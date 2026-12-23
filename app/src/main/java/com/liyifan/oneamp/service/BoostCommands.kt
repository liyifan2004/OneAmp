// [INPUT]: 依赖 Context/Intent/AudioManager、:core 的 GainPolicy、SettingsStore、BoostState、EffectStatus、OutputDeviceName 与 BoostService
// [OUTPUT]: 提供 BoostCommands：syncState 从持久化与输出设备同步界面状态，previewPercent 仅更新预览，commitPercent 落点持久化并按需下发增益更新，setEnabled 执行开关（R1/R2），disableViaService 走 DISABLE 动作停用（T1）与 refreshOutputDevice
// [POS]: app 界面与持久化、服务之间的唯一命令入口。MainActivity 只调用它；服务写入的状态由 BoostState 回读。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
package com.liyifan.oneamp.service

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import com.liyifan.oneamp.core.GainPolicy
import com.liyifan.oneamp.data.SettingsStore
import com.liyifan.oneamp.effect.OutputDeviceName
import com.liyifan.oneamp.state.BoostState
import com.liyifan.oneamp.state.EffectStatus

object BoostCommands {
    fun syncState(context: Context) {
        val settings = SettingsStore(context).load()
        val deviceName = currentOutputDeviceName(context)
        BoostState.update { state ->
            if (state.status == EffectStatus.RUNNING) {
                state.copy(outputDeviceName = deviceName)
            } else {
                state.copy(
                    enabled = settings.enabled,
                    percent = settings.percent,
                    effectiveMb = GainPolicy.mbFromPercent(settings.percent),
                    outputDeviceName = deviceName,
                )
            }
        }
    }

    fun refreshOutputDevice(context: Context) {
        val deviceName = currentOutputDeviceName(context)
        BoostState.update { it.copy(outputDeviceName = deviceName) }
    }

    fun previewPercent(percent: Int) {
        val clamped = GainPolicy.clampPercent(percent)
        BoostState.update { it.copy(percent = clamped) }
    }

    fun commitPercent(context: Context, percent: Int) {
        val snapped = GainPolicy.snapToKeyLevel(GainPolicy.clampPercent(percent))
        val store = SettingsStore(context)
        val settings = store.load().copy(percent = snapped)
        store.save(settings)
        BoostState.update { state ->
            state.copy(
                percent = snapped,
                effectiveMb = if (state.status == EffectStatus.RUNNING) {
                    state.effectiveMb
                } else {
                    GainPolicy.mbFromPercent(snapped)
                },
            )
        }
        if (settings.enabled) {
            BoostService.requestGainUpdate(context)
        }
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        val store = SettingsStore(context)
        val settings = store.load().copy(enabled = enabled)
        store.save(settings)
        if (enabled) {
            if (BoostState.current().status == EffectStatus.RUNNING) {
                BoostState.update { it.copy(enabled = true, percent = settings.percent) }
            } else {
                BoostState.update {
                    it.copy(
                        enabled = true,
                        percent = settings.percent,
                        effectiveMb = GainPolicy.mbFromPercent(settings.percent),
                        status = EffectStatus.IDLE,
                        outputDeviceName = currentOutputDeviceName(context),
                    )
                }
                BoostService.start(context)
            }
        } else {
            BoostState.update {
                it.copy(
                    enabled = false,
                    status = EffectStatus.IDLE,
                    effectiveMb = GainPolicy.mbFromPercent(it.percent),
                )
            }
            BoostService.stop(context)
        }
    }

    // T1：停用与通知「关闭」动作同一路径，发给 BoostService 的 DISABLE。
    fun disableViaService(context: Context) {
        val store = SettingsStore(context)
        store.save(store.load().copy(enabled = false))
        BoostState.update {
            it.copy(
                enabled = false,
                status = EffectStatus.IDLE,
                effectiveMb = GainPolicy.mbFromPercent(it.percent),
            )
        }
        val intent = Intent(context, BoostService::class.java).setAction(BoostService.ACTION_DISABLE)
        context.startService(intent)
    }

    private fun currentOutputDeviceName(context: Context): String {
        val audioManager = context.getSystemService(AudioManager::class.java)
        return OutputDeviceName.current(audioManager)
    }
}
