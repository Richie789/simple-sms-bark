package com.simplesms.bark

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import java.util.concurrent.Executors

/**
 * 接收系统短信广播：识别卡 1 / 卡 2，拼接长短信并推送到该卡对应的 N 个 Bark 目标。
 */
class SmsReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_LOG_UPDATED = "com.simplesms.bark.ACTION_LOG_UPDATED"
        private val executor = Executors.newSingleThreadExecutor()
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        if (!Prefs.isEnabled(context)) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        // 识别该短信来自卡 1 还是卡 2
        val resolvedSim = SimCardHelper.resolveSimFromIntent(context, intent)
        val slotNumber = resolvedSim.slotNumber
        val rawBarkUrls = Prefs.getSimBarkUrls(context, slotNumber)
        val targets = BarkUrlParser.parseMultiple(rawBarkUrls).validTargets
        if (targets.isEmpty()) {
            // 该卡未配置 Bark 地址，按用户意图不转发
            return
        }

        val simTag = SimCardHelper.buildSimDisplayTag(
            slotNumber = slotNumber,
            customLabel = Prefs.getSimLabel(context, slotNumber),
            detectedInfo = resolvedSim.detectedInfo
        )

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

                    val batchResult = BarkSender.sendSmsToMultiple(
                        targets = targets,
                        sender = sender,
                        body = fullBody,
                        detection = detection,
                        simTag = simTag
                    )

                    val codePart = if (detection.code != null) "验证码 ${detection.code} · " else ""
                    val status = when {
                        batchResult.allSuccess ->
                            if (batchResult.total == 1) {
                                "${codePart}已转发"
                            } else {
                                "${codePart}已转发至 ${batchResult.successCount}/${batchResult.total} 个 Bark"
                            }
                        batchResult.anySuccess ->
                            "${codePart}部分成功 (${batchResult.successCount}/${batchResult.total})：${batchResult.lastError}"
                        else ->
                            "失败：${batchResult.lastError ?: "未知错误"}"
                    }

                    val logSender = "[卡$slotNumber] ${detection.brand ?: sender}"
                    Prefs.addLog(
                        context = appContext,
                        sender = logSender,
                        body = fullBody,
                        success = batchResult.allSuccess,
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
