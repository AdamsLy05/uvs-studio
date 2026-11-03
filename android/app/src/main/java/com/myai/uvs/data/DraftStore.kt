package com.myai.uvs.data

import android.content.Context
import kotlinx.serialization.Serializable

@Serializable
data class QaPair(val question: String, val answer: String)

/** 工作台草稿：与 Web 版 localStorage 的那份状态对应 */
@Serializable
data class Draft(
    val idea: String = "",
    val durationSec: Int = 5,
    val aspectRatio: String = "9:16",
    val platform: String = "muse",
    val outcome: ParseOutcome? = null,
    val qa: List<QaPair> = emptyList(),
    val answers: Map<String, String> = emptyMap(),
    val suggestions: Map<String, String> = emptyMap(),
    val includeTimeline: Boolean = true,
    val parsedParams: String = "",
)

class DraftStore(context: Context) {

    private val prefs = context.getSharedPreferences("uvs_draft", Context.MODE_PRIVATE)

    fun save(draft: Draft) {
        runCatching {
            prefs.edit().putString("draft", AppJson.encodeToString(Draft.serializer(), draft)).apply()
        }
    }

    fun load(): Draft? {
        val raw = prefs.getString("draft", null) ?: return null
        return runCatching { AppJson.decodeFromString(Draft.serializer(), raw) }.getOrNull()
    }

    fun clear() {
        prefs.edit().remove("draft").apply()
    }
}
