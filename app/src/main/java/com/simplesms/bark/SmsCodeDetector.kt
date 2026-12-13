package com.simplesms.bark

/**
 * 验证码短信识别与提取器。
 */
object SmsCodeDetector {

    data class DetectionResult(
        val isVerificationSms: Boolean,
        val code: String?,
        val brand: String?
    )

    private val cnKeywords = listOf(
        "验证码", "校验码", "动态码", "动态密码", "确认码", "安全码",
        "短信码", "认证码", "登录码", "激活码", "随机码", "一次性密码",
        "验证代码", "口令", "交易码", "取件码"
    )

    private val enKeywords = listOf(
        "verification code", "verify code", "security code", "login code",
        "auth code", "passcode", "one-time password", "one time password",
        "otp", "pin code", "2fa", "mfa", "confirmation code",
        "code is", "code:", "your code"
    )

    // 短信开头的品牌签名，如【微信】、[Alipay]
    private val brandRegex = Regex("^\\s*[【\\[]([^】\\]]{1,16})[】\\]]")
    private val trailingBrandRegex = Regex("[【\\[]([^】\\]]{1,16})[】\\]]\\s*$")

    // 紧跟在关键词后的 4-8 位验证码（数字优先）
    private val codeAfterKeywordRegex = Regex(
        "(?:验证码|校验码|动态码|动态密码|确认码|安全码|短信码|认证码|登录码|激活码|口令|verification\\s+code|verify\\s+code|security\\s+code|passcode|otp|code)" +
            "\\s*(?:为|是|为：|是：|:|：|is)?\\s*[:：]?\\s*([0-9]{4,8})(?![0-9])",
        RegexOption.IGNORE_CASE
    )

    // 关键词之前的 4-8 位数字，如 "849201 是您的验证码"
    private val codeBeforeKeywordRegex = Regex(
        "(?<![0-9])([0-9]{4,8})\\s*(?:是您的|为您的|是|为|is\\s+your)\\s*(?:登录|注册|安全|动态|短信)?(?:验证码|校验码|动态码|verification\\s+code|passcode|code)",
        RegexOption.IGNORE_CASE
    )

    // 兜底：匹配独立的 4-8 位数字（前后不能是数字、小数点或横杠）
    private val standaloneDigitsRegex = Regex("(?<![0-9.\\-])([0-9]{4,8})(?![0-9.\\-])")

    fun analyze(body: String): DetectionResult {
        val brand = extractBrand(body)
        val lower = body.lowercase()

        val hasKeyword = cnKeywords.any { body.contains(it) } ||
            enKeywords.any { lower.contains(it) }

        val code = extractCode(body, hasKeyword)
        val isVerification = hasKeyword || (code != null && lower.contains("verify"))

        return DetectionResult(
            isVerificationSms = isVerification,
            code = code,
            brand = brand
        )
    }

    fun extractBrand(body: String): String? {
        val leading = brandRegex.find(body)?.groupValues?.getOrNull(1)?.trim()
        if (!leading.isNullOrBlank()) return leading
        val trailing = trailingBrandRegex.find(body)?.groupValues?.getOrNull(1)?.trim()
        if (!trailing.isNullOrBlank()) return trailing
        return null
    }

    private fun extractCode(body: String, hasKeyword: Boolean): String? {
        codeAfterKeywordRegex.find(body)?.groupValues?.getOrNull(1)?.let { return it }
        codeBeforeKeywordRegex.find(body)?.groupValues?.getOrNull(1)?.let { return it }

        if (!hasKeyword) return null

        // 在所有独立 4-8 位数字中挑选最像验证码的（优先 6 位，其次 4 位，排除 20xx 年份）
        val candidates = standaloneDigitsRegex.findAll(body)
            .map { it.groupValues[1] }
            .filter { candidate ->
                // 排除常见年份（如 2024、2025、2026）
                !(candidate.length == 4 && candidate.startsWith("20"))
            }
            .toList()

        return candidates.firstOrNull { it.length == 6 }
            ?: candidates.firstOrNull { it.length == 4 }
            ?: candidates.firstOrNull()
    }
}
