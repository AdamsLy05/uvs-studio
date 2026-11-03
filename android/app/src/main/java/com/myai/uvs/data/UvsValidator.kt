package com.myai.uvs.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.abs
import kotlin.math.floor

@kotlinx.serialization.Serializable
data class Issue(val code: String, val path: String, val message: String)

data class ValidationResult(val data: Uvs?, val issues: List<Issue>)

/**
 * 与 Web 版 `lib/uvs.ts` 的 `validateUVS` 对齐：
 * 先做结构校验（对应 zod），再跑 R2–R7 跨字段规则。规则文本一字不差，
 * 因为这段文字会原样回到修复提示词里。
 */
object UvsValidator {

    private val FIELD_ROOTS = listOf(
        "meta", "subject", "environment", "action", "camera",
        "lighting", "visualStyle", "audio", "timeline", "constraints", "references",
    )

    fun validate(text: String): ValidationResult {
        val element = try {
            AppJson.parseToJsonElement(text)
        } catch (e: Exception) {
            return ValidationResult(null, listOf(Issue("schema", "", "不是合法 JSON：${e.message ?: "解析失败"}")))
        }
        return validate(element)
    }

    fun validate(element: JsonElement?): ValidationResult {
        if (element == null || element is JsonNull) {
            return ValidationResult(null, listOf(Issue("schema", "", "内容为空")))
        }
        val reader = Reader()
        val uvs = reader.readUvs(element)
        val issues = reader.issues.toMutableList()
        if (uvs != null && issues.isEmpty()) crossCheck(uvs, issues)
        return if (issues.isEmpty() && uvs != null) {
            ValidationResult(uvs, emptyList())
        } else {
            ValidationResult(null, issues)
        }
    }

    /** R2–R7：JSON Schema 表达跨字段约束很别扭，用代码更清楚 */
    private fun crossCheck(uvs: Uvs, issues: MutableList<Issue>) {
        val total = uvs.meta.durationSec
        val timeline = uvs.timeline

        if (timeline.first().startSec != 0.0) {
            issues += Issue("R2", "timeline.0.startSec", "第一段必须从 0 开始")
        }

        for (i in timeline.indices) {
            val seg = timeline[i]
            if (seg.endSec <= seg.startSec) {
                issues += Issue("R4", "timeline.$i", "第 ${i + 1} 段结束时间必须晚于开始时间")
            } else if (seg.endSec - seg.startSec < 1) {
                issues += Issue("R4", "timeline.$i", "第 ${i + 1} 段时长不足 1 秒")
            }
            val next = timeline.getOrNull(i + 1)
            if (next != null && abs(next.startSec - seg.endSec) > 1e-6) {
                issues += Issue("R3", "timeline.$i", "第 ${i + 1} 段与第 ${i + 2} 段没有首尾相接")
            }
        }

        val last = timeline.last()
        if (abs(last.endSec - total) > 1e-6) {
            issues += Issue("R5", "timeline", "最后一段结束于 ${JsNum.format(last.endSec)}s，与总时长 ${total}s 不一致")
        }

        val ids = mutableSetOf<String>()
        for (s in uvs.subject) {
            if (ids.contains(s.id)) {
                issues += Issue("R6", "subject", "主体 id 重复：${s.id}")
            }
            ids += s.id
        }
        uvs.action.forEachIndexed { i, a ->
            if (!ids.contains(a.subjectId)) {
                issues += Issue("R6", "action.$i.subjectId", "引用了不存在的主体：${a.subjectId}")
            }
        }

        uvs.unknowns.forEachIndexed { i, u ->
            val root = u.field.split(".").first()
            val ok = FIELD_ROOTS.contains(root) && (u.field == root || u.field.startsWith("$root."))
            if (!ok) {
                issues += Issue("R7", "unknowns.$i.field", "未知项路径不在规范内：${u.field}")
            }
        }
    }

    private class Reader {
        val issues = mutableListOf<Issue>()

        fun fail(path: String, message: String) {
            issues += Issue("schema", path, message)
        }

        private fun child(path: String, key: String) = if (path.isEmpty()) key else "$path.$key"

        private fun asObject(el: JsonElement?, path: String, required: Boolean): JsonObject? {
            if (el == null || el is JsonNull) {
                if (required) fail(path, "缺少必填对象")
                return null
            }
            return el as? JsonObject ?: run {
                fail(path, "需要是对象")
                null
            }
        }

        private fun asArray(el: JsonElement?, path: String, max: Int, required: Boolean): JsonArray? {
            if (el == null || el is JsonNull) {
                if (required) fail(path, "缺少必填数组")
                return null
            }
            val arr = el as? JsonArray ?: run {
                fail(path, "需要是数组")
                return null
            }
            if (arr.size > max) fail(path, "最多 $max 项")
            return arr
        }

        private fun asString(el: JsonElement?, path: String, max: Int, min: Int = 1, required: Boolean): String? {
            if (el == null || el is JsonNull) {
                if (required) fail(path, "必填")
                return null
            }
            val prim = el as? JsonPrimitive ?: run {
                fail(path, "需要是字符串")
                return null
            }
            if (!prim.isString) {
                fail(path, "需要是字符串")
                return null
            }
            val v = prim.content.trim()
            if (v.length < min) {
                fail(path, if (min <= 1) "不能为空" else "至少 $min 字")
                return null
            }
            if (v.length > max) {
                fail(path, "最多 $max 字")
                return null
            }
            return v
        }

        private fun asEnum(el: JsonElement?, path: String, options: List<String>, required: Boolean): String? {
            val v = asString(el, path, max = 120, min = 1, required = required) ?: return null
            if (!options.contains(v)) {
                fail(path, "只能是 ${options.joinToString(" / ")}")
                return null
            }
            return v
        }

        private fun asInt(el: JsonElement?, path: String, min: Int, max: Int, required: Boolean): Int? {
            if (el == null || el is JsonNull) {
                if (required) fail(path, "必填")
                return null
            }
            val prim = el as? JsonPrimitive ?: run {
                fail(path, "需要是数字")
                return null
            }
            if (prim.isString) {
                fail(path, "需要是数字")
                return null
            }
            val d = prim.doubleOrNull ?: run {
                fail(path, "需要是数字")
                return null
            }
            if (d != floor(d)) {
                fail(path, "需要是整数")
                return null
            }
            val i = d.toInt()
            if (i < min || i > max) {
                fail(path, "需要在 $min–$max 之间")
                return null
            }
            return i
        }

        private fun asNumber(el: JsonElement?, path: String, min: Double, required: Boolean): Double? {
            if (el == null || el is JsonNull) {
                if (required) fail(path, "必填")
                return null
            }
            val prim = el as? JsonPrimitive ?: run {
                fail(path, "需要是数字")
                return null
            }
            if (prim.isString || prim.booleanOrNull != null) {
                fail(path, "需要是数字")
                return null
            }
            val d = prim.doubleOrNull ?: run {
                fail(path, "需要是数字")
                return null
            }
            if (d < min) {
                fail(path, "不能小于 $min")
                return null
            }
            return d
        }

        private fun stringArray(el: JsonElement?, path: String, max: Int, maxLen: Int): List<String>? {
            val arr = asArray(el, path, max, required = false) ?: return null
            val out = mutableListOf<String>()
            arr.forEachIndexed { i, item ->
                asString(item, "$path.$i", maxLen, 1, required = true)?.let { out += it }
            }
            return out
        }

        fun readUvs(el: JsonElement): Uvs? {
            val o = el as? JsonObject ?: run {
                fail("", "顶层必须是一个对象")
                return null
            }
            val version = asString(o["version"], "version", max = 8, min = 1, required = true)
            if (version != null && version != "1.0") fail("version", "只支持 1.0")

            val meta = readMeta(o["meta"])
            val subjects = readSubjects(o["subject"])
            val environment = readEnvironment(o["environment"])
            val actions = readActions(o["action"])
            val camera = readCamera(o["camera"])
            val lighting = readLighting(o["lighting"])
            val style = readStyle(o["visualStyle"])
            val audio = readAudio(o["audio"])
            val timeline = readTimeline(o["timeline"])
            val constraints = stringArray(o["constraints"], "constraints", max = 10, maxLen = 80)
            val references = readReferences(o["references"])
            val unknowns = readUnknowns(o["unknowns"])

            if (issues.isNotEmpty() || meta == null || subjects == null || environment == null ||
                actions == null || timeline == null || references == null || unknowns == null
            ) {
                return null
            }

            return Uvs(
                version = version ?: "1.0",
                meta = meta,
                subject = subjects,
                environment = environment,
                action = actions,
                camera = camera,
                lighting = lighting,
                visualStyle = style,
                audio = audio,
                timeline = timeline,
                constraints = constraints ?: emptyList(),
                references = references,
                unknowns = unknowns,
            )
        }

        private fun readMeta(el: JsonElement?): Meta? {
            val o = asObject(el, "meta", required = true) ?: return null
            val title = asString(o["title"], "meta.title", max = 40, min = 0, required = false)
            val logline = asString(o["logline"], "meta.logline", max = 120, min = 0, required = false)
            val duration = asInt(o["durationSec"], "meta.durationSec", 1, 120, required = true)
            val aspect = asEnum(o["aspectRatio"], "meta.aspectRatio", ASPECT_RATIOS, required = true)
            val platform = asEnum(o["platform"], "meta.platform", PLATFORM_KEYS, required = true)
            val language = asEnum(o["language"], "meta.language", listOf("zh", "en"), required = false) ?: "zh"
            if (duration == null || aspect == null || platform == null) return null
            return Meta(title, logline, duration, aspect, platform, language)
        }

        private fun readSubjects(el: JsonElement?): List<Subject>? {
            val arr = asArray(el, "subject", max = 8, required = true) ?: return null
            if (arr.isEmpty()) {
                fail("subject", "至少需要 1 项")
                return null
            }
            val out = mutableListOf<Subject>()
            arr.forEachIndexed { i, item ->
                val path = "subject.$i"
                val o = asObject(item, path, required = true) ?: return@forEachIndexed
                val id = asString(o["id"], "$path.id", max = 20, min = 1, required = true)
                if (id != null && !Regex("^[a-zA-Z][a-zA-Z0-9_-]*$").matches(id)) {
                    fail("$path.id", "id 需以字母开头")
                }
                val kind = asEnum(o["kind"], "$path.kind", SUBJECT_KINDS, required = true)
                val description = asString(o["description"], "$path.description", max = 300, min = 1, required = true)
                val count = asInt(o["count"], "$path.count", 1, 50, required = false) ?: 1
                if (id != null && kind != null && description != null) {
                    out += Subject(id, kind, description, count)
                }
            }
            return if (issues.isEmpty()) out else null
        }

        private fun readEnvironment(el: JsonElement?): Environment? {
            val o = asObject(el, "environment", required = true) ?: return null
            val place = asString(o["place"], "environment.place", max = 100, min = 1, required = true)
            val timeOfDay = asEnum(o["timeOfDay"], "environment.timeOfDay", TIMES_OF_DAY, required = false)
            val weather = asString(o["weather"], "environment.weather", max = 60, min = 0, required = false)
            val details = stringArray(o["details"], "environment.details", max = 10, maxLen = 60)
            if (place == null) return null
            return Environment(place, timeOfDay, weather, details)
        }

        private fun readActions(el: JsonElement?): List<ActionBeat>? {
            val arr = asArray(el, "action", max = 20, required = true) ?: return null
            if (arr.isEmpty()) {
                fail("action", "至少需要 1 项")
                return null
            }
            val out = mutableListOf<ActionBeat>()
            arr.forEachIndexed { i, item ->
                val path = "action.$i"
                val o = asObject(item, path, required = true) ?: return@forEachIndexed
                val subjectId = asString(o["subjectId"], "$path.subjectId", max = 20, min = 1, required = true)
                val beat = asString(o["beat"], "$path.beat", max = 120, min = 1, required = true)
                val order = asInt(o["order"], "$path.order", 1, Int.MAX_VALUE, required = true)
                if (subjectId != null && beat != null && order != null) {
                    out += ActionBeat(subjectId, beat, order)
                }
            }
            return if (issues.isEmpty()) out else null
        }

        private fun readCamera(el: JsonElement?): CameraSpec? {
            val o = asObject(el, "camera", required = false) ?: return null
            val shot = asEnum(o["shot"], "camera.shot", SHOTS, required = false)
            val movement = asEnum(o["movement"], "camera.movement", MOVEMENTS, required = false)
            val note = asString(o["note"], "camera.note", max = 120, min = 0, required = false)
            return CameraSpec(shot, movement, note)
        }

        private fun readLighting(el: JsonElement?): LightingSpec? {
            val o = asObject(el, "lighting", required = false) ?: return null
            val quality = asEnum(o["quality"], "lighting.quality", LIGHT_QUALITIES, required = false)
            val direction = asEnum(o["direction"], "lighting.direction", LIGHT_DIRECTIONS, required = false)
            val colorTemp = asEnum(o["colorTemp"], "lighting.colorTemp", COLOR_TEMPS, required = false)
            val note = asString(o["note"], "lighting.note", max = 120, min = 0, required = false)
            return LightingSpec(quality, direction, colorTemp, note)
        }

        private fun readStyle(el: JsonElement?): VisualStyle? {
            val o = asObject(el, "visualStyle", required = false) ?: return null
            val look = asString(o["look"], "visualStyle.look", max = 60, min = 0, required = false)
            val palette = asString(o["palette"], "visualStyle.palette", max = 60, min = 0, required = false)
            val texture = asString(o["texture"], "visualStyle.texture", max = 60, min = 0, required = false)
            return VisualStyle(look, palette, texture)
        }

        private fun readAudio(el: JsonElement?): List<AudioSpec>? {
            val arr = asArray(el, "audio", max = 10, required = false) ?: return null
            val out = mutableListOf<AudioSpec>()
            arr.forEachIndexed { i, item ->
                val path = "audio.$i"
                val o = asObject(item, path, required = true) ?: return@forEachIndexed
                val kind = asEnum(o["kind"], "$path.kind", AUDIO_KINDS, required = true)
                val description = asString(o["description"], "$path.description", max = 120, min = 1, required = true)
                if (kind != null && description != null) out += AudioSpec(kind, description)
            }
            return if (issues.isEmpty()) out else null
        }

        private fun readTimeline(el: JsonElement?): List<TimelineSegment>? {
            val arr = asArray(el, "timeline", max = 12, required = true) ?: return null
            if (arr.isEmpty()) {
                fail("timeline", "至少需要 1 项")
                return null
            }
            val out = mutableListOf<TimelineSegment>()
            arr.forEachIndexed { i, item ->
                val path = "timeline.$i"
                val o = asObject(item, path, required = true) ?: return@forEachIndexed
                val start = asNumber(o["startSec"], "$path.startSec", 0.0, required = true)
                val end = asNumber(o["endSec"], "$path.endSec", 0.0, required = true)
                val shot = asString(o["shot"], "$path.shot", max = 120, min = 1, required = true)
                val action = asString(o["action"], "$path.action", max = 120, min = 0, required = false)
                val camera = asString(o["camera"], "$path.camera", max = 120, min = 0, required = false)
                val audio = asString(o["audio"], "$path.audio", max = 120, min = 0, required = false)
                if (start != null && end != null && shot != null) {
                    out += TimelineSegment(start, end, shot, action, camera, audio)
                }
            }
            return if (issues.isEmpty()) out else null
        }

        private fun readReferences(el: JsonElement?): List<ReferenceItem>? {
            if (el == null || el is JsonNull) return emptyList()
            val arr = asArray(el, "references", max = 5, required = false) ?: return null
            val out = mutableListOf<ReferenceItem>()
            arr.forEachIndexed { i, item ->
                val path = "references.$i"
                val o = asObject(item, path, required = true) ?: return@forEachIndexed
                val type = asEnum(o["type"], "$path.type", REFERENCE_TYPES, required = true)
                val value = asString(o["value"], "$path.value", max = 500, min = 1, required = true)
                val note = asString(o["note"], "$path.note", max = 120, min = 0, required = false)
                if (type != null && value != null) out += ReferenceItem(type, value, note)
            }
            return if (issues.isEmpty()) out else null
        }

        private fun readUnknowns(el: JsonElement?): List<UnknownItem>? {
            if (el == null || el is JsonNull) return emptyList()
            val arr = asArray(el, "unknowns", max = 20, required = false) ?: return null
            val out = mutableListOf<UnknownItem>()
            arr.forEachIndexed { i, item ->
                val path = "unknowns.$i"
                val o = asObject(item, path, required = true) ?: return@forEachIndexed
                val field = asString(o["field"], "$path.field", max = 80, min = 1, required = true)
                val reason = asString(o["reason"], "$path.reason", max = 120, min = 1, required = true)
                val level = asEnum(o["level"], "$path.level", UNKNOWN_LEVELS, required = true)
                if (field != null && reason != null && level != null) out += UnknownItem(field, reason, level)
            }
            return if (issues.isEmpty()) out else null
        }
    }
}
