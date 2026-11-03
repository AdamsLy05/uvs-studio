package com.myai.uvs.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray

@kotlinx.serialization.Serializable
data class Question(val field: String?, val question: String?)

@kotlinx.serialization.Serializable
data class ParseOutcome(
    /** 模型原始结构（哪怕校验没过也保留，界面要拿它显示 A 级缺口） */
    val rawUvs: JsonElement?,
    val uvs: Uvs?,
    val valid: Boolean,
    val issues: List<Issue>,
    val questions: List<Question>,
    val repaired: Boolean,
    val model: String,
)

sealed interface ParseResult {
    data class Ok(val outcome: ParseOutcome) : ParseResult
    data class Error(val message: String, val detail: String? = null) : ParseResult
}

/** 输入侧的硬校验，与 Web 版 route.ts 的前置判断一致 */
object ParseRules {
    fun checkInput(idea: String, durationSec: Int, aspectRatio: String, platform: String): String? {
        if (idea.trim().length < 4) return "创意太短了，再多写一点"
        if (durationSec < 1 || durationSec > 120) return "时长需要在 1–120 秒之间"

        val limits = Platforms.limitsOf(platform) ?: return null
        if (durationSec > limits.maxDurationSec) {
            val name = if (platform == "muse") "Muse" else "该平台"
            return "${name}单次上限 ${limits.maxDurationSec} 秒，请把时长调到 ${limits.maxDurationSec} 以内"
        }
        if (!limits.aspectRatios.contains(aspectRatio)) {
            return "目标平台只支持 ${limits.aspectRatios.joinToString(" / ")} 三种画幅"
        }
        return null
    }
}

/**
 * 解析链路：调用 → 校验 → 带着错误修一次 → A 级不定稿。
 * 步骤顺序与 Web 版 `/api/parse` 一致，坏 JSON 只自修一次，不无限重试。
 */
class ParseUseCase(private val client: DeepSeekClient) {

    suspend fun run(
        idea: String,
        durationSec: Int,
        aspectRatio: String,
        platform: String,
        qa: List<Pair<String, String>> = emptyList(),
        model: String = DeepSeekClient.DEFAULT_MODEL,
    ): ParseResult = withContext(Dispatchers.IO) {
        ParseRules.checkInput(idea, durationSec, aspectRatio, platform)?.let { return@withContext ParseResult.Error(it) }

        val system = PromptBuilder.systemPrompt()
        val user = PromptBuilder.userPrompt(idea.trim(), durationSec, aspectRatio, platform, qa)

        val first = try {
            client.chatJson(system, user, model)
        } catch (e: ApiException) {
            return@withContext ParseResult.Error(e.message ?: "调用模型失败", e.detail)
        }

        val firstObj = try {
            AppJson.parseToJsonElement(first) as JsonObject
        } catch (e: Exception) {
            return@withContext ParseResult.Error("模型返回的不是合法 JSON，可以重试一次", first.take(500))
        }

        var check = UvsValidator.validate(firstObj["uvs"])
        var finalObj: JsonObject = firstObj
        var repaired = false

        // 校验没过就带着错误回模型修一次，只改错不重写
        if (check.data == null && check.issues.isNotEmpty()) {
            val fix = runCatching {
                client.chatJson(
                    system,
                    PromptBuilder.repairPrompt(first, check.issues.map { it.path to it.message }),
                    model,
                )
            }.getOrNull()
            if (fix != null) {
                val secondObj = runCatching { AppJson.parseToJsonElement(fix) as JsonObject }.getOrNull()
                if (secondObj != null) {
                    val recheck = UvsValidator.validate(secondObj["uvs"])
                    if (recheck.data != null) {
                        check = recheck
                        finalObj = secondObj
                        repaired = true
                    } else if (recheck.issues.size < check.issues.size) {
                        check = recheck
                        finalObj = secondObj
                        repaired = true
                    }
                }
            }
        }

        val questions = dedupeQuestions(finalObj["questions"] as? JsonArray)

        val issues = check.issues.toMutableList()
        val rawUvs = finalObj["uvs"]
        val segments = ((rawUvs as? JsonObject)?.get("timeline") as? JsonArray)?.size ?: 0
        val segmentLimit = Platforms.limitsOf(platform)?.maxSegments ?: 12
        if (segments > segmentLimit) {
            issues += Issue(
                "R9",
                "timeline",
                "当前平台单条消息最多 $segmentLimit 段，这里是 $segments 段，需要拆成多条",
            )
        }

        val aLevelCount = (rawUvs as? JsonObject)?.get("unknowns")
            ?.let { it as? JsonArray }
            ?.count { (it as? JsonObject)?.get("level")?.let { l -> (l as? JsonPrimitive)?.content } == "A" }
            ?: 0
        val finalized = check.data != null && aLevelCount == 0

        ParseResult.Ok(
            ParseOutcome(
                rawUvs = rawUvs,
                uvs = check.data,
                valid = finalized,
                issues = issues,
                questions = questions,
                repaired = repaired,
                model = model,
            ),
        )
    }

    /** 同一维度的问题只保留一个，避免换着说法重复问 */
    private fun dedupeQuestions(list: JsonArray?): List<Question> {
        if (list == null) return emptyList()
        val seen = mutableSetOf<String>()
        val seenRoot = mutableMapOf<String, Int>()
        val out = mutableListOf<Question>()
        for (raw in list) {
            val o = raw as? JsonObject ?: continue
            val field = (o["field"] as? JsonPrimitive)?.takeIf { it.isString }?.content
            val question = (o["question"] as? JsonPrimitive)?.takeIf { it.isString }?.content
            val text = (question ?: "").replace(Regex("[\\s，。？！、,.?!]"), "")
            if (text.isNotEmpty() && seen.contains(text)) continue
            if (text.isNotEmpty()) seen.add(text)
            val root = (field ?: "").split(".").first()
            if (root.isNotEmpty()) {
                val n = seenRoot[root] ?: 0
                if (n >= 1) continue
                seenRoot[root] = n + 1
            }
            out += Question(field, question)
        }
        return out
    }
}
