package com.myai.uvs.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import java.time.Instant

/** 导出文件的格式版本。将来 UVS 结构变了，靠它做迁移。 */
const val EXPORT_SCHEMA = 1

@Serializable
data class ExportInput(
    val idea: String? = null,
    val durationSec: Int? = null,
    val aspectRatio: String? = null,
    val platform: String? = null,
)

@Serializable
data class ExportBundle(
    val app: String = "uvs-studio",
    val schemaVersion: Int = EXPORT_SCHEMA,
    val exportedAt: String,
    val input: ExportInput? = null,
    val uvs: Uvs,
)

sealed interface ImportResult {
    data class Success(val uvs: Uvs, val input: ExportInput?, val warning: String?) : ImportResult
    data class Failure(val message: String, val issues: List<Issue> = emptyList()) : ImportResult
}

object Transfer {

    fun buildExport(uvs: Uvs, input: ExportInput? = null): String {
        val bundle = ExportBundle(
            exportedAt = Instant.now().toString(),
            input = input,
            uvs = uvs,
        )
        return AppJson.encodeToString(ExportBundle.serializer(), bundle)
    }

    /** 把任意 JSON 文本读成 UVS；错误信息要说人话，不能只抛栈 */
    fun importUVS(text: String): ImportResult {
        val raw: JsonElement = try {
            AppJson.parseToJsonElement(text)
        } catch (e: Exception) {
            return ImportResult.Failure("不是合法 JSON：${e.message ?: "解析失败"}")
        }

        val obj = raw as? JsonObject
            ?: return ImportResult.Failure("文件内容不像 UVS：顶层应该是一个对象")

        val versionEl = obj["schemaVersion"] as? JsonPrimitive
        val fileVersion = versionEl?.takeIf { !it.isString }?.intOrNull
        val warning = if (fileVersion != null && fileVersion > EXPORT_SCHEMA) {
            "文件版本 $fileVersion 比当前程序（$EXPORT_SCHEMA）新，可能有字段读不出来"
        } else {
            null
        }

        // 兼容三种来源：完整导出包 / 只有 uvs 字段 / 裸 UVS
        val candidate = obj["uvs"]?.takeIf { it !is JsonNull } ?: raw
        val result = UvsValidator.validate(candidate)
        val data = result.data
        if (data != null) {
            val input = obj["input"]?.let { parseInput(it) }
            return ImportResult.Success(data, input, warning)
        }

        val head = result.issues.take(4).map { "${it.path.ifEmpty { "根节点" }}：${it.message}" }
        return ImportResult.Failure(
            "UVS 校验没过（${result.issues.size} 处）\n" + head.joinToString("\n"),
            result.issues,
        )
    }

    private fun parseInput(el: JsonElement): ExportInput? {
        val o = el as? JsonObject ?: return null
        fun s(key: String): String? = (o[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
        fun i(key: String): Int? = (o[key] as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull
        return ExportInput(
            idea = s("idea"),
            durationSec = i("durationSec"),
            aspectRatio = s("aspectRatio"),
            platform = s("platform"),
        )
    }

    private fun csvCell(value: String?): String {
        val s = value ?: ""
        return if (s.contains('"') || s.contains(',') || s.contains('\n')) {
            "\"" + s.replace("\"", "\"\"") + "\""
        } else {
            s
        }
    }

    /** 分镜转 CSV。带 BOM，Excel 打开中文不乱码 */
    fun storyboardCSV(rows: List<StoryboardRow>): String {
        val header = listOf("镜号", "时间", "画面", "动作", "镜头", "声音")
        val lines = mutableListOf(header.joinToString(",") { csvCell(it) })
        for (r in rows) {
            lines += listOf(
                r.index.toString(),
                r.range,
                r.shot,
                r.action,
                r.camera,
                r.audio,
            ).joinToString(",") { csvCell(it) }
        }
        return "\uFEFF" + lines.joinToString("\r\n")
    }

    /** 导出文件名：去掉非法字符，与 Web 版一致 */
    fun exportFileName(uvs: Uvs): String {
        val base = uvs.meta.title?.takeIf { it.isNotBlank() } ?: "uvs"
        val safe = base.replace(Regex("[\\\\/:*?\"<>|\\s]+"), "-").take(40)
        return "uvs-$safe.json"
    }
}

object StoryboardCsv {
    fun of(rows: List<StoryboardRow>): String = Transfer.storyboardCSV(rows)
}
