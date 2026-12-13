package com.simplesms.bark

import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object BarkSender {

    data class SendResult(
        val success: Boolean,
        val message: String
    )

    data class BatchSendResult(
        val total: Int,
        val successCount: Int,
        val lastError: String?
    ) {
        val allSuccess: Boolean get() = total > 0 && successCount == total
        val anySuccess: Boolean get() = successCount > 0
    }

    /**
     * 批量推送至同一张 SIM 卡对应的 N 个 Bark 目标。
     */
    fun sendSmsToMultiple(
        targets: List<BarkUrlParser.ParseResult>,
        sender: String,
        body: String,
        detection: SmsCodeDetector.DetectionResult,
        simTag: String,
        maxRetries: Int = 3
    ): BatchSendResult {
        if (targets.isEmpty()) {
            return BatchSendResult(0, 0, "未配置 Bark 地址")
        }

        var successCount = 0
        var lastError: String? = null

        for (target in targets) {
            val res = sendToTarget(
                postUrl = target.postUrl,
                sender = sender,
                body = body,
                detection = detection,
                simTag = simTag,
                maxRetries = maxRetries
            )
            if (res.success) {
                successCount++
            } else {
                lastError = res.message
            }
        }

        return BatchSendResult(
            total = targets.size,
            successCount = successCount,
            lastError = lastError
        )
    }

    fun sendToSingle(
        target: BarkUrlParser.ParseResult,
        sender: String,
        body: String,
        detection: SmsCodeDetector.DetectionResult,
        simTag: String,
        maxRetries: Int = 1
    ): SendResult = sendToTarget(target.postUrl, sender, body, detection, simTag, maxRetries)

    private fun sendToTarget(
        postUrl: String,
        sender: String,
        body: String,
        detection: SmsCodeDetector.DetectionResult,
        simTag: String,
        maxRetries: Int
    ): SendResult {
        val title = buildTitle(sender, detection, simTag)
        val fullBody = buildBody(sender, body, simTag)

        val payload = JSONObject().apply {
            put("title", title)
            put("body", fullBody)
            put("group", if (detection.isVerificationSms) "短信验证码" else "短信转发")
            put("level", "timeSensitive")
            put("isArchive", 1)
            if (!detection.code.isNullOrBlank()) {
                put("copy", detection.code)
                put("autoCopy", 1)
            }
        }

        val retryDelaysMs = longArrayOf(0L, 2000L, 5000L)
        var lastError = "发送失败"

        for (attempt in 0 until maxRetries.coerceAtLeast(1)) {
            if (attempt > 0) {
                val delay = retryDelaysMs.getOrElse(attempt) { 5000L }
                try {
                    Thread.sleep(delay)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    return SendResult(false, "发送被中断")
                }
            }

            val result = postJson(postUrl, payload.toString())
            if (result.success) {
                return result
            }
            lastError = result.message
        }

        return SendResult(false, lastError)
    }

    internal fun buildTitle(
        sender: String,
        detection: SmsCodeDetector.DetectionResult,
        simTag: String
    ): String {
        val source = detection.brand ?: sender.ifBlank { "短信" }
        val suffix = if (simTag.isNotBlank()) " [$simTag]" else ""
        return if (!detection.code.isNullOrBlank()) {
            "验证码 ${detection.code} · $source$suffix"
        } else {
            "来自 $source 的短信$suffix"
        }
    }

    internal fun buildBody(sender: String, body: String, simTag: String): String {
        val headerLines = ArrayList<String>(2)
        if (simTag.isNotBlank()) {
            headerLines.add("接收卡：$simTag")
        }
        val cleanSender = sender.trim()
        if (cleanSender.isNotBlank()) {
            headerLines.add("发件号码：$cleanSender")
        }
        return if (headerLines.isEmpty()) {
            body
        } else {
            "${headerLines.joinToString("\n")}\n────────\n$body"
        }
    }

    private fun postJson(urlStr: String, jsonBody: String): SendResult {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(urlStr)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 10_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(jsonBody)
                writer.flush()
            }

            val httpCode = conn.responseCode
            val stream = if (httpCode in 200..299) conn.inputStream else conn.errorStream
            val respBody = stream?.let {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { br -> br.readText() }
            }.orEmpty()

            if (httpCode in 200..299) {
                val barkCode = try {
                    JSONObject(respBody).optInt("code", 200)
                } catch (_: Exception) {
                    200
                }
                if (barkCode == 200) {
                    SendResult(true, "已推送到 iPhone")
                } else {
                    val barkMsg = try {
                        JSONObject(respBody).optString("message", "Bark 返回错误 $barkCode")
                    } catch (_: Exception) {
                        "Bark 返回错误 $barkCode"
                    }
                    SendResult(false, barkMsg)
                }
            } else {
                SendResult(false, "HTTP $httpCode：请检查 Bark 链接是否正确")
            }
        } catch (e: Exception) {
            SendResult(false, "网络错误：${e.localizedMessage ?: e.javaClass.simpleName}")
        } finally {
            conn?.disconnect()
        }
    }
}
