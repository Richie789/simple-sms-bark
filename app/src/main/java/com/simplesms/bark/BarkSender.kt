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

    /**
     * 向 Bark 发送推送，自动携带验证码复制字段与时效性提醒。
     * 网络波动时自动重试最多 3 次。
     */
    fun sendSms(
        rawBarkUrl: String,
        sender: String,
        body: String,
        detection: SmsCodeDetector.DetectionResult,
        maxRetries: Int = 3
    ): SendResult {
        val parsed = BarkUrlParser.parse(rawBarkUrl).getOrElse { err ->
            return SendResult(false, err.message ?: "Bark 地址无效")
        }

        val title = buildTitle(sender, detection)
        val payload = JSONObject().apply {
            put("title", title)
            put("body", body)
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

            val result = postJson(parsed.postUrl, payload.toString())
            if (result.success) {
                return result
            }
            lastError = result.message
        }

        return SendResult(false, lastError)
    }

    private fun buildTitle(sender: String, detection: SmsCodeDetector.DetectionResult): String {
        val source = detection.brand ?: sender.ifBlank { "短信" }
        return if (!detection.code.isNullOrBlank()) {
            "验证码 ${detection.code} · $source"
        } else {
            "来自 $source 的短信"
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
                // Bark 返回 JSON 如 {"code":200,"message":"success"}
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
