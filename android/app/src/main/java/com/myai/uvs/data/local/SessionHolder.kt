package com.myai.uvs.data.local

import kotlinx.coroutines.flow.MutableStateFlow

/** 历史 → 工作台的交接：避免把整份 UVS 塞进导航参数 */
object SessionHolder {
    data class Loaded(
        val projectId: String,
        val uvs: com.myai.uvs.data.Uvs,
        val idea: String,
        val durationSec: Int,
        val aspectRatio: String,
        val platform: String,
    )

    val flow = MutableStateFlow<Loaded?>(null)

    fun put(value: Loaded) {
        flow.value = value
    }

    fun take(): Loaded? {
        val v = flow.value
        flow.value = null
        return v
    }
}
