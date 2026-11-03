package com.myai.uvs.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * R2–R7 每条规则都要有反例。
 * 规则文本与 Web 版一致，改一个字都算破坏——这些 message 会进修复提示词。
 */
class UvsValidatorTest {

    private val base = """
        {"version":"1.0","meta":{"durationSec":5,"aspectRatio":"9:16","platform":"muse"},
        "subject":[{"id":"s1","kind":"animal","description":"一只橘猫","count":1}],
        "environment":{"place":"便利店"},
        "action":[{"subjectId":"s1","beat":"打瞌睡","order":1}],
        "timeline":[{"startSec":0,"endSec":2,"shot":"全景"},{"startSec":2,"endSec":5,"shot":"特写"}],
        "constraints":[],"references":[],"unknowns":[]}
    """.trimIndent()

    private fun codes(json: String): List<String> = UvsValidator.validate(json).issues.map { it.code }

    @Test
    fun `合法样例通过`() {
        val result = UvsValidator.validate(base)
        assertNotNull("应该解析出结构", result.data)
        assertTrue(result.issues.isEmpty())
    }

    @Test
    fun `R2 第一段必须从 0 开始`() {
        val json = base.replace("\"startSec\":0", "\"startSec\":1")
        val result = UvsValidator.validate(json)
        assertNull(result.data)
        assertEquals(listOf("R2"), result.issues.map { it.code })
        assertEquals("第一段必须从 0 开始", result.issues.first().message)
        assertEquals("timeline.0.startSec", result.issues.first().path)
    }

    @Test
    fun `R3 相邻段必须首尾相接`() {
        val json = base.replace("\"startSec\":2,\"endSec\":5", "\"startSec\":2.5,\"endSec\":5")
        val result = UvsValidator.validate(json)
        assertEquals(listOf("R3"), result.issues.map { it.code })
        assertEquals("第 1 段与第 2 段没有首尾相接", result.issues.first().message)
    }

    @Test
    fun `R4 每段至少 1 秒`() {
        val json = base.replace("\"startSec\":2,\"endSec\":5", "\"startSec\":4.5,\"endSec\":5")
        val result = UvsValidator.validate(json)
        assertTrue(result.issues.any { it.code == "R4" && it.message == "第 2 段时长不足 1 秒" })
    }

    @Test
    fun `R4 结束时间必须晚于开始时间`() {
        val json = base.replace("\"startSec\":2,\"endSec\":5", "\"startSec\":2,\"endSec\":2")
        val result = UvsValidator.validate(json)
        assertTrue(result.issues.any { it.code == "R4" && it.message == "第 2 段结束时间必须晚于开始时间" })
    }

    @Test
    fun `R5 末段必须等于总时长`() {
        val json = base.replace("\"endSec\":5", "\"endSec\":6")
        val result = UvsValidator.validate(json)
        assertTrue(result.issues.any { it.code == "R5" && it.message.contains("与总时长 5s 不一致") })
    }

    @Test
    fun `R6 主体 id 不能重复`() {
        val json = base.replace(
            "\"subject\":[{\"id\":\"s1\",\"kind\":\"animal\",\"description\":\"一只橘猫\",\"count\":1}]",
            "\"subject\":[{\"id\":\"s1\",\"kind\":\"animal\",\"description\":\"一只橘猫\",\"count\":1}," +
                "{\"id\":\"s1\",\"kind\":\"object\",\"description\":\"一个杯子\",\"count\":1}]",
        )
        val result = UvsValidator.validate(json)
        assertTrue(result.issues.any { it.code == "R6" && it.message == "主体 id 重复：s1" })
    }

    @Test
    fun `R6 动作必须引用存在的主体`() {
        val json = base.replace("\"subjectId\":\"s1\"", "\"subjectId\":\"s9\"")
        val result = UvsValidator.validate(json)
        assertEquals(listOf("R6"), result.issues.map { it.code })
        assertEquals("引用了不存在的主体：s9", result.issues.first().message)
        assertEquals("action.0.subjectId", result.issues.first().path)
    }

    @Test
    fun `R7 未知项路径必须在规范内`() {
        val json = base.replace(
            "\"unknowns\":[]",
            "\"unknowns\":[{\"field\":\"software.camera.movement\",\"reason\":\"用户未指定\",\"level\":\"B\"}]",
        )
        val result = UvsValidator.validate(json)
        assertEquals(listOf("R7"), result.issues.map { it.code })
        assertEquals("未知项路径不在规范内：software.camera.movement", result.issues.first().message)
    }

    @Test
    fun `R7 顶层维度名本身是合法路径`() {
        val json = base.replace(
            "\"unknowns\":[]",
            "\"unknowns\":[{\"field\":\"camera\",\"reason\":\"用户未指定\",\"level\":\"B\"}]",
        )
        assertTrue(UvsValidator.validate(json).issues.isEmpty())
    }

    @Test
    fun `schema 时长越界`() {
        assertTrue(codes(base.replace("\"durationSec\":5", "\"durationSec\":0")).contains("schema"))
        assertTrue(codes(base.replace("\"durationSec\":5", "\"durationSec\":121")).contains("schema"))
        assertTrue(codes(base.replace("\"durationSec\":5", "\"durationSec\":5.5")).contains("schema"))
    }

    @Test
    fun `schema 枚举写错`() {
        val result = UvsValidator.validate(base.replace("\"platform\":\"muse\"", "\"platform\":\"Muse\""))
        assertNull(result.data)
        assertEquals("schema", result.issues.first().code)
        assertEquals("meta.platform", result.issues.first().path)
    }

    @Test
    fun `schema 主体 id 必须以字母开头`() {
        val result = UvsValidator.validate(base.replace("\"id\":\"s1\"", "\"id\":\"1s\""))
        assertTrue(result.issues.any { it.message == "id 需以字母开头" })
    }

    @Test
    fun `schema 主体数组不能为空`() {
        val json = base.replace(
            "\"subject\":[{\"id\":\"s1\",\"kind\":\"animal\",\"description\":\"一只橘猫\",\"count\":1}]",
            "\"subject\":[]",
        )
        val result = UvsValidator.validate(json)
        assertEquals("schema", result.issues.first().code)
        assertEquals("subject", result.issues.first().path)
    }

    @Test
    fun `schema 缺必填字段时给出路径`() {
        val json = base.replace("\"environment\":{\"place\":\"便利店\"},", "")
        val result = UvsValidator.validate(json)
        assertTrue(result.issues.any { it.path == "environment" })
    }

    @Test
    fun `schema 非法 JSON 不抛异常`() {
        val result = UvsValidator.validate("{oops")
        assertEquals("schema", result.issues.first().code)
        assertTrue(result.issues.first().message.startsWith("不是合法 JSON"))
    }

    @Test
    fun `主体数量大于 1 时合法`() {
        val json = base.replace("\"count\":1", "\"count\":3")
        val data = UvsValidator.validate(json).data
        assertEquals(3, data?.subject?.first()?.count)
    }

    @Test
    fun `时间线浮点秒数按容差比较`() {
        val json = """
            {"version":"1.0","meta":{"durationSec":6,"aspectRatio":"16:9","platform":"generic"},
            "subject":[{"id":"a","kind":"scenery","description":"雪原"}],
            "environment":{"place":"雪原"},
            "action":[{"subjectId":"a","beat":"风吹过","order":1}],
            "timeline":[{"startSec":0,"endSec":2.5,"shot":"远景"},{"startSec":2.5,"endSec":6,"shot":"特写"}]}
        """.trimIndent()
        assertTrue(UvsValidator.validate(json).issues.isEmpty())
    }
}
