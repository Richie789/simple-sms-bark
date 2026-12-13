package com.simplesms.bark

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * 手机重启或应用更新后，如果用户开启了转发开关，自动恢复前台监听服务。
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        if (Prefs.isEnabled(context) && Prefs.getBarkUrl(context).isNotBlank()) {
            try {
                ForwardService.start(context)
            } catch (_: Exception) {
                // 部分 Android 12+ 机型后台启动受限时，短信到达仍会唤醒 SmsReceiver
            }
        }
    }
}
