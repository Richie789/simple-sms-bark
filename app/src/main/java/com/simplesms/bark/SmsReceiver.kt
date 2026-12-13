package com.simplesms.bark

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import java.util.concurrent.Executors

/**
 * 接收系统短信广播，拼接长短信并在后台推送至 Bark。
 */
class SmsReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_LOG_UPDATED = "com.simplesms.bark.ACTION_LOG_UPDATED"
        private val executor = Executors.newSingleThreadExecutor()
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        if (!Prefs.isEnabled(context)) return

        val barkUrl = Prefs.getBarkUrl(context)
        if (barkUrl.isBlank()) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        // 将同一发件人的多段长短信合并为一条完整内容
        val grouped = LinkedHashMap<String, StringBuilder>()
        for (sms in messages) {
            val sender = sms.displayOriginatingAddress ?: sms.originatingAddress ?: "未知号码"
            val body = sms.displayMessageBody ?: sms.messageBody ?: ""
            grouped.getOrPut(sender) { StringBuilder() }.append(body)
        }

        val onlyCode = Prefs.isOnlyVerificationCode(context)
        val appContext = context.applicationContext
        val pendingResult = goAsync()

        executor.execute {
            try {
                for ((sender, bodyBuilder) in grouped) {
                    val fullBody = bodyBuilder.toString().trim()
                    if (fullBody.isEmpty()) continue

                    val detection = SmsCodeDetector.analyze(fullBody)
                    if (onlyCode && !detection.isVerificationSms) {
                        continue
                    }

                    val result = BarkSender.sendSms(
                        rawBarkUrl = barkUrl,
                        sender = sender,
                        body = fullBody,
                        detection = detection
                    )

                    val status = if (result.success) {
                        if (detection.code != null) "已转发（验证码 ${detection.code}）" else "已转发"
                    } else {
                        "失败：${result.message}"
                    }

                    Prefs.addLog(
                        context = appContext,
                        sender = detection.brand ?: sender,
                        body = fullBody,
                        success = result.success,
                        statusText = status
                    )
                    appContext.sendBroadcast(
                        Intent(ACTION_LOG_UPDATED).setPackage(appContext.packageName)
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
