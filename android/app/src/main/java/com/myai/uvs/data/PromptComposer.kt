package com.myai.uvs.data

/**
 * 从同一份 UVS 拼出中文提示词。纯模板，不调用模型，保证与 JSON 不矛盾。
 * 与 Web 版 `lib/compose.ts` 逐字对齐：分隔符、全角标点、连接顺序都不能改。
 */
object PromptComposer {

    private val SHOT_CN = mapOf(
        "extreme-wide" to "大远景",
        "wide" to "远景",
        "full" to "全景",
        "medium" to "中景",
        "close-up" to "特写",
        "extreme-close-up" to "大特写",
    )

    private val MOVE_CN = mapOf(
        "static" to "固定机位",
        "pan" to "横向摇镜",
        "tilt" to "纵向摇镜",
        "dolly" to "推轨",
        "zoom" to "变焦推进",
        "handheld" to "手持跟随",
        "orbit" to "环绕",
    )

    private val LIGHT_CN = mapOf("hard" to "硬光", "soft" to "柔光", "diffuse" to "漫射光")
    private val DIR_CN = mapOf(
        "front" to "正面光",
        "side" to "侧光",
        "back" to "逆光",
        "top" to "顶光",
        "bottom" to "底光",
    )
    private val TEMP_CN = mapOf("warm" to "暖调", "neutral" to "中性色温", "cool" to "冷调")
    private val TOD_CN = mapOf(
        "dawn" to "黎明",
        "morning" to "清晨",
        "noon" to "正午",
        "afternoon" to "午后",
        "dusk" to "傍晚",
        "night" to "夜晚",
    )
    private val AUDIO_CN = mapOf(
        "ambience" to "环境声",
        "music" to "配乐",
        "sfx" to "音效",
        "voice" to "人声",
    )

    fun compose(uvs: Uvs, includeTimeline: Boolean = true): String {
        val parts = mutableListOf<String>()
        val m = uvs.meta
        val ratio = when (m.aspectRatio) {
            "9:16" -> "竖屏"
            "16:9" -> "横屏"
            else -> m.aspectRatio
        }

        parts += "${m.durationSec} 秒$ratio（${m.aspectRatio}）。"

        val env = uvs.environment
        val envBits = listOfNotNull(
            env.timeOfDay?.let { TOD_CN[it] ?: it }.orEmpty(),
            env.weather.orEmpty(),
            env.place,
        ).filter { it.isNotEmpty() }
        if (envBits.isNotEmpty()) parts += "场景：${envBits.joinToString("，")}。"

        val subjects = uvs.subject.joinToString("；") { s ->
            s.description + if (s.count > 1) "（${s.count} 个）" else ""
        }
        parts += "主体：$subjects。"

        val beats = uvs.action.sortedBy { it.order }.joinToString("，然后") { it.beat }
        if (beats.isNotEmpty()) parts += "动作与事件：$beats。"

        uvs.camera?.let { cam ->
            val camBits = listOf(
                cam.shot?.let { SHOT_CN[it] ?: it }.orEmpty(),
                cam.movement?.let { MOVE_CN[it] ?: it }.orEmpty(),
            ).filter { it.isNotEmpty() }.joinToString("，")
            if (camBits.isNotEmpty()) {
                parts += "镜头：$camBits" + (if (!cam.note.isNullOrEmpty()) "，${cam.note}" else "") + "。"
            }
        }

        uvs.lighting?.let { light ->
            val lightBits = listOf(
                light.quality?.let { LIGHT_CN[it] ?: it }.orEmpty(),
                light.direction?.let { DIR_CN[it] ?: it }.orEmpty(),
                light.colorTemp?.let { TEMP_CN[it] ?: it }.orEmpty(),
            ).filter { it.isNotEmpty() }.joinToString("、")
            if (lightBits.isNotEmpty()) {
                parts += "光线：$lightBits" + (if (!light.note.isNullOrEmpty()) "，${light.note}" else "") + "。"
            }
        }

        uvs.visualStyle?.let { style ->
            val styleBits = listOf(style.look, style.palette, style.texture)
                .filter { !it.isNullOrEmpty() }
                .joinToString("，")
            if (styleBits.isNotEmpty()) parts += "风格：$styleBits。"
        }

        val audio = uvs.audio
        if (!audio.isNullOrEmpty()) {
            val text = audio.joinToString("；") { a -> "${AUDIO_CN[a.kind] ?: a.kind}：${a.description}" }
            parts += "声音：$text。"
        }

        if (includeTimeline && uvs.timeline.size > 1) {
            val segs = uvs.timeline.mapIndexed { i, s ->
                val extra = listOfNotNull(s.camera, s.audio).filter { it.isNotEmpty() }.joinToString("，")
                buildString {
                    append("${i + 1}. ${JsNum.format(s.startSec)}–${JsNum.format(s.endSec)} 秒：${s.shot}")
                    if (!s.action.isNullOrEmpty()) append("，${s.action}")
                    if (extra.isNotEmpty()) append("，$extra")
                }
            }.joinToString("；")
            parts += "分镜顺序：$segs。"
        }

        if (uvs.constraints.isNotEmpty()) {
            parts += "要求：${uvs.constraints.joinToString("；")}。"
        }

        return parts.joinToString("")
    }
}
