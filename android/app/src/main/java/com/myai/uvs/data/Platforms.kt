package com.myai.uvs.data

data class PlatformNote(val label: String, val value: String, val known: Boolean = true)

data class PlatformLimits(
    val maxDurationSec: Int,
    val aspectRatios: List<String>,
    val maxSegments: Int,
    val negativeStyle: String,
)

data class PlatformInfo(
    val name: String,
    val updatedAt: String? = null,
    val limits: PlatformLimits? = null,
    val notes: List<PlatformNote>,
)

/**
 * 平台能力表。
 * Muse 一栏依据《Muse 视频生成适配说明（实测验证版）2026-11-02》，
 * 全部为真实调用 + ffprobe 核验的结果；未验证项明确标"未验证"。
 */
object Platforms {

    val ALL: Map<String, PlatformInfo> = mapOf(
        "muse" to PlatformInfo(
            name = "Muse",
            updatedAt = "2026-11-02",
            limits = PlatformLimits(
                maxDurationSec = 10,
                aspectRatios = listOf("9:16", "16:9", "4:3"),
                maxSegments = 6,
                negativeStyle = "merge",
            ),
            notes = listOf(
                PlatformNote("生成方式", "在对话里用自然语言描述，提示词会原样传给视频子代理再扩展成分镜"),
                PlatformNote("语言", "中英文提示词都可以"),
                PlatformNote("单次时长", "上限 10 秒（要 20 秒也只给 10 秒）；提示词写多少给多少"),
                PlatformNote("画幅", "9:16 / 16:9 / 4:3 已验证；1:1 及特殊比例未验证"),
                PlatformNote("负面提示词", "没有独立字段，排除性要求要写进正向提示词末尾"),
                PlatformNote("参考图 / 首帧", "支持，首图作为人物或场景锚点，可维持跨片段一致性"),
                PlatformNote("真人照片动起来", "受内容审核限制，大动作（后空翻、跳舞）可能被直接拒绝，换说法也绕不过"),
                PlatformNote("单次段数", "同一条消息最多 6 段，超长内容靠多段拼接"),
                PlatformNote("声音", "在提示词里写即可，例如「只要现场环境音，不要配乐」"),
                PlatformNote("输出", "mp4（H.264 + AAC），可直接发布"),
            ),
        ),
        "generic" to PlatformInfo(
            name = "通用",
            notes = listOf(
                PlatformNote("说明", "不绑定具体平台，只输出结构化描述与提示词"),
                PlatformNote("时长", "按 UVS 规范 1–120 秒"),
                PlatformNote("适配", "把提示词按目标平台习惯自行调整"),
            ),
        ),
    )

    fun info(platform: String): PlatformInfo = ALL[platform] ?: ALL.getValue("generic")

    fun limitsOf(platform: String): PlatformLimits? = ALL[platform]?.limits

    fun displayName(platform: String): String = ALL[platform]?.name ?: platform

    fun aspectOptions(platform: String): List<String> =
        limitsOf(platform)?.aspectRatios ?: ASPECT_RATIOS

    fun maxDuration(platform: String): Int = limitsOf(platform)?.maxDurationSec ?: 120

    fun maxSegments(platform: String): Int = limitsOf(platform)?.maxSegments ?: 12
}
