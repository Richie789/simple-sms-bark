package com.simplesms.bark

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsCodeDetectorTest {

    @Test
    fun detectChineseVerificationSms() {
        val res = SmsCodeDetector.analyze("【微信】您的登录验证码是 849201，5分钟内有效，请勿泄露。")
        assertTrue(res.isVerificationSms)
        assertEquals("849201", res.code)
        assertEquals("微信", res.brand)
    }

    @Test
    fun detectCodeBeforeKeyword() {
        val res = SmsCodeDetector.analyze("492018 是您的支付宝安全校验码，请勿告诉他人。【支付宝】")
        assertTrue(res.isVerificationSms)
        assertEquals("492018", res.code)
        assertEquals("支付宝", res.brand)
    }

    @Test
    fun detectEnglishOtpSms() {
        val res = SmsCodeDetector.analyze("[GitHub] Your verification code is 530912. It expires in 10 minutes.")
        assertTrue(res.isVerificationSms)
        assertEquals("530912", res.code)
        assertEquals("GitHub", res.brand)
    }

    @Test
    fun ignoreNormalMarketingSms() {
        val res = SmsCodeDetector.analyze("【某电商】双十二大促来袭，全场满300减50，点击链接立享优惠，回TD退订。")
        assertFalse(res.isVerificationSms)
        assertNull(res.code)
        assertEquals("某电商", res.brand)
    }
}
