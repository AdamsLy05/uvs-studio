package com.myai.uvs.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransferTest {

    private val sample = """
        {"version":"1.0","meta":{"title":"雨夜便利店","durationSec":5,"aspectRatio":"9:16","platform":"muse"},
        "subject":[{"id":"cat","kind":"animal","description":"橘色短毛猫"}],
        "environment":{"place":"便利店窗边","timeOfDay":"night"},
        "action":[{"subjectId":"cat","beat":"打瞌睡","order":1}],
        "camera":{"shot":"close-up","movement":"dolly"},
        "timeline":[{"startSec":0,"endSec":2,"shot":"全景：街边"},{"startSec":2,"endSec":5,"shot":"特写：猫脸"}],
        "constraints":["不要真人"],"unknowns":[]}
    """.trimIndent()

    private fun uvs(): Uvs = UvsValidator.validate(sample).data!!

    @Test
    fun `导出再导入，提示词一致`() {
        val uvs = uvs()
        val bundle = Transfer.buildExport(uvs, ExportInput("雨夜便利店", 5, "9:16", "muse"))
        val imported = Transfer.importUVS(bundle)
        assertTrue(imported is ImportResult.Success)
        val back = (imported as ImportResult.Success).uvs
        assertEquals(PromptComposer.compose(uvs), PromptComposer.compose(back))
        assertEquals("雨夜便利店", imported.input?.idea)
    }

    @Test
    fun `裸 UVS 也能导入`() {
        val result = Transfer.importUVS(sample)
        assertTrue(result is ImportResult.Success)
        assertNotNull((result as ImportResult.Success).uvs)
    }

    @Test
    fun `只有 uvs 字段的包也能导入`() {
        val wrapped = """{"uvs":$sample}"""
        assertTrue(Transfer.importUVS(wrapped) is ImportResult.Success)
    }

    @Test
    fun `版本更新的文件给出提示但能读`() {
        val bundle = Transfer.buildExport(uvs()) .replace("\"schemaVersion\": 1", "\"schemaVersion\": 3")
        val result = Transfer.importUVS(bundle)
        assertTrue(result is ImportResult.Success)
        assertTrue((result as ImportResult.Success).warning?.contains("比当前程序") == true)
    }

    @Test
    fun `坏 JSON 给中文提示`() {
        val result = Transfer.importUVS("{oops")
        assertTrue(result is ImportResult.Failure)
        assertTrue((result as ImportResult.Failure).message.startsWith("不是合法 JSON"))
    }

    @Test
    fun `校验不过时列出前几条`() {
        val bad = sample.replace("\"startSec\":0", "\"startSec\":1")
        val result = Transfer.importUVS(bad)
        assertTrue(result is ImportResult.Failure)
        assertTrue((result as ImportResult.Failure).message.contains("UVS 校验没过"))
        assertTrue(result.message.contains("第一段必须从 0 开始"))
    }

    @Test
    fun `CSV 带 BOM 与 CRLF，特殊字符转义`() {
        val rows = listOf(
            StoryboardRow(1, "0–2s", "全景：街边", "他笑了", null, null),
            StoryboardRow(2, "2–5s", "特写：\"猫脸\", 玻璃后", "尾巴摆动", "缓推", "雨声"),
        )
        val csv = Transfer.storyboardCSV(rows)
        assertTrue(csv.startsWith("\uFEFF镜号,时间,画面,动作,镜头,声音"))
        assertTrue(csv.contains("\r\n"))
        assertTrue(csv.contains("\"特写：\"\"猫脸\"\", 玻璃后\""))
        assertTrue(csv.endsWith("2,2–5s,\"特写：\"\"猫脸\"\", 玻璃后\",尾巴摆动,缓推,雨声"))
    }

    @Test
    fun `导出文件名去掉非法字符`() {
        val uvs = uvs()
        assertEquals("uvs-雨夜便利店.json", Transfer.exportFileName(uvs))
    }

    @Test
    fun `导出 JSON 里的秒数是整数写法`() {
        val bundle = Transfer.buildExport(uvs())
        assertTrue("不该出现 2.0 这种写法", !bundle.contains("2.0"))
        assertTrue(bundle.contains("\"startSec\": 2"))
    }
}
