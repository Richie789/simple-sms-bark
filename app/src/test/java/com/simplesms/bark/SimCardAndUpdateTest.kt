package com.simplesms.bark

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimCardAndUpdateTest {

    @Test
    fun simDisplayTagPriority() {
        val detected = SimCardHelper.SimSlotInfo(
            slotNumber = 1,
            subscriptionId = 10,
            carrierName = "中国移动",
            phoneNumber = "13800138000"
        )
        assertEquals("卡1 · 工作号", SimCardHelper.buildSimDisplayTag(1, "工作号", detected))
        assertEquals("卡1 · 13800138000", SimCardHelper.buildSimDisplayTag(1, "", detected))
        assertEquals(
            "卡2 · 中国联通",
            SimCardHelper.buildSimDisplayTag(
                2,
                "",
                SimCardHelper.SimSlotInfo(2, 11, "中国联通", "")
            )
        )
        assertEquals("卡2", SimCardHelper.buildSimDisplayTag(2, "", null))
    }

    @Test
    fun barkTitleIncludesSimTag() {
        val detection = SmsCodeDetector.analyze("【微信】您的验证码是 849201")
        val title = BarkSender.buildTitle("10690000", detection, "卡1 · 13800138000")
        assertEquals("验证码 849201 · 微信 [卡1 · 13800138000]", title)
    }

    @Test
    fun barkBodyIncludesSimAndSenderNumber() {
        val body = BarkSender.buildBody(
            sender = "106901234567",
            body = "【微信】您的验证码是 849201",
            simTag = "卡1 · 13800138000"
        )
        assertTrue(body.contains("接收卡：卡1 · 13800138000"))
        assertTrue(body.contains("发件号码：106901234567"))
        assertTrue(body.contains("【微信】您的验证码是 849201"))
    }

    @Test
    fun semanticVersionComparison() {
        assertTrue(UpdateChecker.isNewerVersion("1.1.0", "1.2.0"))
        assertTrue(UpdateChecker.isNewerVersion("1.1.0", "v1.1.1"))
        assertTrue(UpdateChecker.isNewerVersion("1.1.0", "2.0"))
        assertFalse(UpdateChecker.isNewerVersion("1.1.0", "1.1.0"))
        assertFalse(UpdateChecker.isNewerVersion("1.1.0", "v1.1.0"))
        assertFalse(UpdateChecker.isNewerVersion("1.1.0", "1.0.9"))
    }
}
