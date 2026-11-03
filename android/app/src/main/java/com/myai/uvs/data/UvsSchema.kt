package com.myai.uvs.data

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import java.math.BigDecimal

/**
 * UVS 1.0 数据定义。字段含义见 docs/UVS-1.0.md（Web 版仓库）。
 * 与 Web 版 `lib/uvs.ts` 一一对应；枚举值一律保持英文原样。
 */

val ASPECT_RATIOS = listOf("16:9", "9:16", "1:1", "4:3", "21:9")
val PLATFORM_KEYS = listOf("muse", "generic")
val SUBJECT_KINDS = listOf("human", "animal", "object", "creature", "scenery", "abstract")
val SHOTS = listOf("extreme-wide", "wide", "full", "medium", "close-up", "extreme-close-up")
val MOVEMENTS = listOf("static", "pan", "tilt", "dolly", "zoom", "handheld", "orbit")
val LIGHT_QUALITIES = listOf("hard", "soft", "diffuse")
val LIGHT_DIRECTIONS = listOf("front", "side", "back", "top", "bottom")
val COLOR_TEMPS = listOf("warm", "neutral", "cool")
val TIMES_OF_DAY = listOf("dawn", "morning", "noon", "afternoon", "dusk", "night")
val AUDIO_KINDS = listOf("ambience", "music", "sfx", "voice")
val REFERENCE_TYPES = listOf("image", "video", "text")
val UNKNOWN_LEVELS = listOf("A", "B", "C")

@Serializable
data class Meta(
    val title: String? = null,
    val logline: String? = null,
    val durationSec: Int,
    val aspectRatio: String,
    val platform: String,
    val language: String = "zh",
)

@Serializable
data class Subject(
    val id: String,
    val kind: String,
    val description: String,
    val count: Int = 1,
)

@Serializable
data class Environment(
    val place: String,
    val timeOfDay: String? = null,
    val weather: String? = null,
    val details: List<String>? = null,
)

@Serializable
data class ActionBeat(
    @SerialName("subjectId") val subjectId: String,
    val beat: String,
    val order: Int,
)

@Serializable
data class CameraSpec(
    val shot: String? = null,
    val movement: String? = null,
    val note: String? = null,
)

@Serializable
data class LightingSpec(
    val quality: String? = null,
    val direction: String? = null,
    val colorTemp: String? = null,
    val note: String? = null,
)

@Serializable
data class VisualStyle(
    val look: String? = null,
    val palette: String? = null,
    val texture: String? = null,
)

@Serializable
data class AudioSpec(
    val kind: String,
    val description: String,
)

@Serializable
data class TimelineSegment(
    @Serializable(with = JsDoubleSerializer::class) val startSec: Double,
    @Serializable(with = JsDoubleSerializer::class) val endSec: Double,
    val shot: String,
    val action: String? = null,
    val camera: String? = null,
    val audio: String? = null,
)

@Serializable
data class ReferenceItem(
    val type: String,
    val value: String,
    val note: String? = null,
)

@Serializable
data class UnknownItem(
    val field: String,
    val reason: String,
    val level: String,
)

@Serializable
data class Uvs(
    val version: String = "1.0",
    val meta: Meta,
    val subject: List<Subject> = emptyList(),
    val environment: Environment,
    val action: List<ActionBeat> = emptyList(),
    val camera: CameraSpec? = null,
    val lighting: LightingSpec? = null,
    val visualStyle: VisualStyle? = null,
    val audio: List<AudioSpec>? = null,
    val timeline: List<TimelineSegment> = emptyList(),
    val constraints: List<String> = emptyList(),
    val references: List<ReferenceItem> = emptyList(),
    val unknowns: List<UnknownItem> = emptyList(),
) {
    /** 与 Web 版 `rawUvs.unknowns` 的宽松读取等价 */
    fun unknownsList(): List<UnknownItem> = unknowns
}

/**
 * 与 JS 一致的数字写法：2.0 输出 "2"，8.5 输出 "8.5"。
 * JSON 层面也要保持一致，否则导出的文件会和 Web 版对不上。
 */
object JsNum {
    fun format(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return value.toString()
        if (value == Math.floor(value) && Math.abs(value) < 1e15) return value.toLong().toString()
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
    }
}

object JsDoubleSerializer : KSerializer<Double> {
    override val descriptor = PrimitiveSerialDescriptor("JsDouble", PrimitiveKind.DOUBLE)

    override fun deserialize(decoder: Decoder): Double = decoder.decodeDouble()

    override fun serialize(encoder: Encoder, value: Double) {
        // 整数走整型分支，保证导出是 2 而不是 2.0（与 JSON.stringify 一致）
        val isWhole = value == Math.floor(value) && Math.abs(value) < 1e15
        if (isWhole) encoder.encodeLong(value.toLong()) else encoder.encodeDouble(value)
    }
}

@OptIn(ExperimentalSerializationApi::class)
val AppJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    explicitNulls = false
    prettyPrint = true
    prettyPrintIndent = "  "
    isLenient = false
}

@OptIn(ExperimentalSerializationApi::class)
val CompactJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    explicitNulls = false
}
