package com.myai.uvs.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** 把 UVS 的英文字段路径和原始值翻成人能看懂的中文，供界面展示。 */
object Labels {

    val FIELD_LABELS: Map<String, String> = mapOf(
        "meta" to "基本信息",
        "meta.title" to "标题",
        "meta.logline" to "一句话概括",
        "meta.language" to "语言",
        "subject" to "主体",
        "subject.description" to "主体外观",
        "subject.kind" to "主体类型",
        "environment" to "场景",
        "environment.place" to "地点",
        "environment.timeOfDay" to "时间",
        "environment.weather" to "天气",
        "environment.details" to "场景细节",
        "action" to "动作与事件",
        "camera" to "镜头",
        "camera.shot" to "景别",
        "camera.movement" to "运镜",
        "lighting" to "光线",
        "lighting.quality" to "光质",
        "lighting.direction" to "光位",
        "lighting.colorTemp" to "色温",
        "visualStyle" to "视觉风格",
        "visualStyle.look" to "风格",
        "visualStyle.palette" to "配色",
        "visualStyle.texture" to "质感",
        "audio" to "声音",
        "timeline" to "时间线",
        "constraints" to "硬性要求",
        "references" to "参考素材",
    )

    private val SHOT = mapOf(
        "extreme-wide" to "大远景", "wide" to "远景", "full" to "全景", "medium" to "中景",
        "close-up" to "特写", "extreme-close-up" to "大特写",
    )
    private val MOVE = mapOf(
        "static" to "固定机位", "pan" to "横向摇镜", "tilt" to "纵向摇镜", "dolly" to "推轨",
        "zoom" to "变焦推进", "handheld" to "手持跟随", "orbit" to "环绕",
    )
    private val LIGHT = mapOf("hard" to "硬光", "soft" to "柔光", "diffuse" to "漫射光")
    private val DIR = mapOf(
        "front" to "正面光", "side" to "侧光", "back" to "逆光", "top" to "顶光", "bottom" to "底光",
    )
    private val TEMP = mapOf("warm" to "暖调", "neutral" to "中性色温", "cool" to "冷调")
    private val TOD = mapOf(
        "dawn" to "黎明", "morning" to "清晨", "noon" to "正午",
        "afternoon" to "午后", "dusk" to "傍晚", "night" to "夜晚",
    )
    private val AUDIO = mapOf(
        "ambience" to "环境声", "music" to "配乐", "sfx" to "音效", "voice" to "人声",
    )

    private fun pick(map: Map<String, String>, v: String?): String =
        if (v == null) "" else map[v] ?: v

    private fun str(el: JsonElement?): String? =
        (el as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun compact(el: JsonElement): String =
        CompactJson.encodeToString(JsonElement.serializer(), el)

    /** 把一个字段的原始值渲染成中文摘要；改的时候也照这个格式写回去。 */
    fun formatFieldValue(field: String, value: JsonElement?): String {
        if (value == null || value is JsonNull) return ""
        val root = field.split(".").first()
        val obj = value as? JsonObject

        if (root == "camera" && obj != null) {
            return listOf(pick(SHOT, str(obj["shot"])), pick(MOVE, str(obj["movement"])), str(obj["note"]).orEmpty())
                .filter { it.isNotEmpty() }.joinToString("，")
        }
        if (root == "lighting" && obj != null) {
            return listOf(
                pick(LIGHT, str(obj["quality"])),
                pick(DIR, str(obj["direction"])),
                pick(TEMP, str(obj["colorTemp"])),
                str(obj["note"]).orEmpty(),
            ).filter { it.isNotEmpty() }.joinToString("，")
        }
        if (root == "visualStyle" && obj != null) {
            return listOf(obj["look"], obj["palette"], obj["texture"])
                .mapNotNull { str(it) }.filter { it.isNotEmpty() }.joinToString("，")
        }
        if (root == "audio" && value is JsonArray) {
            return value.joinToString("；") { a ->
                val it = a as? JsonObject
                "${pick(AUDIO, str(it?.get("kind")))}：${str(it?.get("description")).orEmpty()}"
            }
        }
        if (field == "environment.timeOfDay") return pick(TOD, str(value))
        if (field.startsWith("subject") && obj != null && obj.containsKey("description")) {
            return str(obj["description"]).orEmpty()
        }
        if (value is JsonArray) {
            return value.joinToString("；") { v ->
                str(v) ?: compact(v)
            }
        }
        if (obj != null) return compact(obj)
        return str(value) ?: compact(value)
    }

    fun labelOf(field: String): String =
        FIELD_LABELS[field] ?: FIELD_LABELS[field.split(".").first()] ?: field

    /** 与 Web 版 `getByPath` 等价：支持对象键和数组下标 */
    fun getByPath(root: JsonElement?, path: String): JsonElement? {
        var acc: JsonElement = root ?: return null
        for (key in path.split(".")) {
            acc = when (val cur = acc) {
                is JsonObject -> cur[key] ?: return null
                is JsonArray -> {
                    val idx = key.toIntOrNull() ?: return null
                    cur.getOrNull(idx) ?: return null
                }
                else -> return null
            }
        }
        return acc
    }
}
