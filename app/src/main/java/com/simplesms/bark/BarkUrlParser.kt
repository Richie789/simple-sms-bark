package com.simplesms.bark

import java.net.URI

/**
 * 容错解析用户粘贴的单个或多个 Bark 推送地址。
 *
 * 支持每行一个 Bark 地址（也兼容逗号/分号分隔），支持以下粘贴形式：
 * 1. Bark App 直接复制的示例链接：https://api.day.app/YOUR_KEY/这里改成你自己的推送内容
 * 2. 标准带 Key 链接：https://api.day.app/YOUR_KEY/
 * 3. 自建服务器链接：https://bark.example.com:8080/YOUR_KEY/测试
 * 4. 仅粘贴 Device Key：YOUR_KEY
 */
object BarkUrlParser {

    const val DEFAULT_HOST = "https://api.day.app"

    data class ParseResult(
        val postUrl: String,
        val deviceKey: String,
        val baseUrl: String
    )

    data class InvalidEntry(
        val lineNumber: Int,
        val raw: String,
        val reason: String
    )

    data class MultiParseResult(
        val validTargets: List<ParseResult>,
        val invalidEntries: List<InvalidEntry>
    )

    fun parseMultiple(rawInput: String): MultiParseResult {
        val valid = LinkedHashMap<String, ParseResult>()
        val invalid = ArrayList<InvalidEntry>()

        val lines = rawInput.split(Regex("[\\r\\n,;，；]+"))
        lines.forEachIndexed { index, raw ->
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return@forEachIndexed
            val res = parse(trimmed)
            if (res.isSuccess) {
                val parsed = res.getOrThrow()
                valid[parsed.postUrl] = parsed
            } else {
                invalid.add(
                    InvalidEntry(
                        lineNumber = index + 1,
                        raw = trimmed,
                        reason = res.exceptionOrNull()?.message ?: "地址格式有误"
                    )
                )
            }
        }
        return MultiParseResult(
            validTargets = valid.values.toList(),
            invalidEntries = invalid
        )
    }

    fun parse(rawInput: String): Result<ParseResult> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("请先填写 Bark 推送地址"))
        }

        // 如果用户只粘贴了纯 Device Key（不含 :// 和 /）
        if (!trimmed.contains("://") && !trimmed.contains("/")) {
            if (trimmed.length < 6 || trimmed.any { it.isWhitespace() }) {
                return Result.failure(IllegalArgumentException("Bark Key 格式不正确"))
            }
            val base = "$DEFAULT_HOST/$trimmed"
            return Result.success(ParseResult(postUrl = base, deviceKey = trimmed, baseUrl = base))
        }

        val normalized = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }

        return try {
            val uri = URI(normalized)
            val scheme = uri.scheme?.lowercase()
            if (scheme != "http" && scheme != "https") {
                return Result.failure(IllegalArgumentException("仅支持 http 或 https 链接"))
            }
            val host = uri.host
            if (host.isNullOrBlank()) {
                return Result.failure(IllegalArgumentException("链接缺少服务器域名"))
            }
            val portPart = if (uri.port != -1) ":${uri.port}" else ""
            val segments = (uri.rawPath ?: "")
                .split("/")
                .filter { it.isNotBlank() }

            if (segments.isEmpty()) {
                return Result.failure(IllegalArgumentException("链接缺少 Bark Key，请从 Bark App 复制完整地址"))
            }

            val deviceKey = segments[0]
            if (deviceKey.equals("push", ignoreCase = true)) {
                return Result.failure(IllegalArgumentException("请粘贴包含您专属 Key 的 Bark 链接"))
            }

            val base = "$scheme://$host$portPart/$deviceKey"
            Result.success(ParseResult(postUrl = base, deviceKey = deviceKey, baseUrl = base))
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("链接格式有误，请重新从 Bark App 复制"))
        }
    }
}
