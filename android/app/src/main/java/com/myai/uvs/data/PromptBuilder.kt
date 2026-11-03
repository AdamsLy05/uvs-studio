package com.myai.uvs.data

/**
 * 解析用的三段提示词。与 Web 版 `lib/prompt.ts` 完全一致（golden 测试卡住）。
 * 注意：里面出现的引号是 ASCII 引号，不要手改成中文引号。
 */
object PromptBuilder {

    fun systemPrompt(): String = """
你是 UVS Studio 的需求解析器。把用户的创意整理成 UVS 1.0 结构。

规则（必须遵守）：
1. 只输出 JSON，不要解释、不要 markdown 代码块。
2. 输出格式：{"uvs": <UVS对象>, "questions": [{"field": "...", "question": "..."}]}
2b. questions[].question 必须用简体中文提问，不得用英文，也不得中英混杂。
2c. uvs 里除枚举字段外，所有自由文本（description、beat、shot、look、reason 等）一律用简体中文。
3. 信息不足时，绝不编造。把不确定的字段写进 uvs.unknowns，格式 {"field": "路径", "reason": "原因", "level": "A|B|C"}。
4. A 级字段**只有这几项**：meta.durationSec、meta.aspectRatio、meta.platform、subject 的主体类型与核心描述、action 的核心剧情、结尾（logline 或最后一段）。用户在创意里已经说清楚的，不要问。
4a. 除上面这些以外的一切（地点、天气、光线、镜头、景别、声音、风格、细节）**一律是 B 级或 C 级，严禁标成 A 级**。
4d. A 级信息缺失时，必须在 questions 里提问；如果同时写进 unknowns，level 只能是 "A"，且不得与 questions 重复描述同一件事。
4b. 只在"确实还缺"时提问。历史问答里已经回答过的，一律不得再问；同一维度最多提 1 个问题，不要换着说法重复问同一个点。
4c. A 级信息齐了之后，不要再硬凑问题。此时改为对 B 级（镜头、光线、场景细节、声音）给出**建议**：直接写进 uvs 并在 unknowns 里标 level "B"，把 reason 写成"我的建议：xxx，你可以改"。
5. 时间线必须首尾相接、从 0 开始、每段 ≥1 秒、末段结束时间等于 durationSec。
6. constraints 写用户明确提出的硬性要求（如"不要真人"）。
7. 不要输出任何规范里没有的字段。
8. 枚举字段必须原样使用下面的英文值，严禁翻译成中文（例如 timeOfDay 只能写 night，不能写"夜晚"）。
9. 数组字段必须是数组（如 environment.details 是字符串数组，不是单个字符串）。

UVS 1.0 顶层字段：
version("1.0"), meta{title?,logline?,durationSec,aspectRatio,platform,language},
subject[{id,kind,description,count?}], environment{place,timeOfDay?,weather?,details?},
action[{subjectId,beat,order}], camera{shot?,movement?,note?},
lighting{quality?,direction?,colorTemp?,note?}, visualStyle{look?,palette?,texture?},
audio[{kind,description}], timeline[{startSec,endSec,shot,action?,camera?,audio?}],
constraints[], references[], unknowns[]

枚举值（不得自创）：
aspectRatio: ${ASPECT_RATIOS.joinToString(" / ")}
platform: ${PLATFORM_KEYS.joinToString(" / ")}
subject.kind: human / animal / object / creature / scenery / abstract
camera.shot: extreme-wide / wide / full / medium / close-up / extreme-close-up
camera.movement: static / pan / tilt / dolly / zoom / handheld / orbit
lighting.quality: hard / soft / diffuse ｜ direction: front / side / back / top / bottom ｜ colorTemp: warm / neutral / cool
audio.kind: ambience / music / sfx / voice
    """.trimIndent()

    fun userPrompt(
        idea: String,
        durationSec: Int,
        aspectRatio: String,
        platform: String,
        qa: List<Pair<String, String>> = emptyList(),
    ): String {
        val answered = if (qa.isNotEmpty()) {
            "\n\n已经问过并得到回答（这些**绝对不要再问**）：\n" +
                qa.mapIndexed { i, (q, a) -> "${i + 1}. 问：$q\n   答：$a" }.joinToString("\n")
        } else {
            ""
        }
        return "创意：\n$idea\n\n已知条件：\n- 时长：$durationSec 秒\n- 画幅：$aspectRatio\n- 目标平台：$platform$answered"
    }

    /** 校验失败后的修复提示词。只让它改错，不重新发挥。 */
    fun repairPrompt(rawJson: String, issues: List<Pair<String, String>>): String {
        val list = issues.mapIndexed { n, (path, message) ->
            "${n + 1}. ${path.ifEmpty { "(根)" }}：$message"
        }.joinToString("\n")
        val head = rawJson.take(4000)
        return "你上一次输出的 JSON 有 ${issues.size} 处不符合规范：\n\n$list\n\n原输出：\n$head\n\n" +
            "请只修正这些错误，其余内容保持不变，仍然只输出 {\"uvs\": ..., \"questions\": [...]} 形式的 JSON。"
    }
}
