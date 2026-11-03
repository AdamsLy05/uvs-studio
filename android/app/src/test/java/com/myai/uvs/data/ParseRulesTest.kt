package com.myai.uvs.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ParseRulesTest {

    @Test
    fun `创意太短`() {
        assertEquals("创意太短了，再多写一点", ParseRules.checkInput("猫", 5, "9:16", "muse"))
    }

    @Test
    fun `时长越界`() {
        assertEquals("时长需要在 1–120 秒之间", ParseRules.checkInput("一只橘猫打瞌睡", 0, "9:16", "muse"))
        assertEquals("时长需要在 1–120 秒之间", ParseRules.checkInput("一只橘猫打瞌睡", 121, "9:16", "generic"))
    }

    @Test
    fun `Muse 单次上限 10 秒`() {
        assertEquals(
            "Muse单次上限 10 秒，请把时长调到 10 以内",
            ParseRules.checkInput("一只橘猫打瞌睡", 20, "9:16", "muse"),
        )
    }

    @Test
    fun `Muse 画幅只支持三档`() {
        assertEquals(
            "目标平台只支持 9:16 / 16:9 / 4:3 三种画幅",
            ParseRules.checkInput("一只橘猫打瞌睡", 5, "1:1", "muse"),
        )
    }

    @Test
    fun `通用平台不设上限`() {
        assertNull(ParseRules.checkInput("一只橘猫打瞌睡", 60, "21:9", "generic"))
    }

    @Test
    fun `合法输入放行`() {
        assertNull(ParseRules.checkInput("雨夜，一只橘猫在便利店窗后打瞌睡", 5, "9:16", "muse"))
    }
}
