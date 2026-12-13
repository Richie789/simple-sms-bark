package com.simplesms.bark

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BarkUrlParserTest {

    @Test
    fun parseOfficialUrlWithTrailingExampleText() {
        val result = BarkUrlParser.parse("https://api.day.app/AbCdEf123456/这里改成你自己的推送内容")
        assertTrue(result.isSuccess)
        assertEquals("https://api.day.app/AbCdEf123456", result.getOrThrow().postUrl)
        assertEquals("AbCdEf123456", result.getOrThrow().deviceKey)
    }

    @Test
    fun parseOfficialUrlWithTrailingSlash() {
        val result = BarkUrlParser.parse("https://api.day.app/MyKey987654/")
        assertTrue(result.isSuccess)
        assertEquals("https://api.day.app/MyKey987654", result.getOrThrow().postUrl)
    }

    @Test
    fun parseBareDeviceKey() {
        val result = BarkUrlParser.parse("MyDeviceKey12345")
        assertTrue(result.isSuccess)
        assertEquals("https://api.day.app/MyDeviceKey12345", result.getOrThrow().postUrl)
    }

    @Test
    fun parseSelfHostedBarkWithPort() {
        val result = BarkUrlParser.parse("https://bark.example.com:8080/CustomKey/标题/内容")
        assertTrue(result.isSuccess)
        assertEquals("https://bark.example.com:8080/CustomKey", result.getOrThrow().postUrl)
    }

    @Test
    fun rejectEmptyAndPushEndpoint() {
        assertTrue(BarkUrlParser.parse("").isFailure)
        assertTrue(BarkUrlParser.parse("https://api.day.app/push").isFailure)
    }

    @Test
    fun parseMultipleLinesWithDedupAndInvalidReporting() {
        val input = """
            https://api.day.app/KeyOne111/示例文本
            https://api.day.app/KeyTwo222/
            https://api.day.app/KeyOne111
            https://api.day.app/push
            MyKeyThree333
        """.trimIndent()

        val result = BarkUrlParser.parseMultiple(input)
        assertEquals(3, result.validTargets.size)
        assertEquals("https://api.day.app/KeyOne111", result.validTargets[0].postUrl)
        assertEquals("https://api.day.app/KeyTwo222", result.validTargets[1].postUrl)
        assertEquals("https://api.day.app/MyKeyThree333", result.validTargets[2].postUrl)
        assertEquals(1, result.invalidEntries.size)
        assertEquals(4, result.invalidEntries[0].lineNumber)
    }
}
