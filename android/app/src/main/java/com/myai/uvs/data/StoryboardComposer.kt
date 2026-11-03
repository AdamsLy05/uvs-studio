package com.myai.uvs.data

data class StoryboardRow(
    val index: Int,
    val range: String,
    val shot: String,
    val action: String?,
    val camera: String?,
    val audio: String?,
)

object StoryboardComposer {

    fun rows(uvs: Uvs): List<StoryboardRow> = uvs.timeline.mapIndexed { i, s ->
        StoryboardRow(
            index = i + 1,
            range = "${JsNum.format(s.startSec)}–${JsNum.format(s.endSec)}s",
            shot = s.shot,
            action = s.action,
            camera = s.camera,
            audio = s.audio,
        )
    }

    /** 供 golden 测试与表格渲染使用：与 Web 版行字段顺序一致 */
    fun cells(uvs: Uvs): List<List<String>> = rows(uvs).map {
        listOf(
            it.index.toString(),
            it.range,
            it.shot,
            it.action.orEmpty(),
            it.camera.orEmpty(),
            it.audio.orEmpty(),
        )
    }
}
