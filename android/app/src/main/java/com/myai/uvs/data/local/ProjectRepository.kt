package com.myai.uvs.data.local

import com.myai.uvs.data.AppJson
import com.myai.uvs.data.CompactJson
import com.myai.uvs.data.ExportInput
import com.myai.uvs.data.Transfer
import com.myai.uvs.data.Uvs
import kotlinx.coroutines.flow.Flow
import java.util.UUID

data class Project(
    val id: String,
    val createdAt: Long,
    val title: String,
    val idea: String,
    val durationSec: Int,
    val aspectRatio: String,
    val platform: String,
    val uvs: Uvs?,
    val uvsJson: String,
    val valid: Boolean,
)

class ProjectRepository(private val dao: ProjectDao) {

    fun observeAll(): Flow<List<ProjectEntity>> = dao.observeAll()

    suspend fun all(): List<Project> = dao.all().map { it.toProject() }

    suspend fun byId(id: String): Project? = dao.byId(id)?.toProject()

    suspend fun save(
        uvs: Uvs,
        idea: String,
        durationSec: Int,
        aspectRatio: String,
        platform: String,
        valid: Boolean,
    ): String {
        val id = UUID.randomUUID().toString()
        val title = uvs.meta.title?.takeIf { it.isNotBlank() } ?: idea.take(20).ifBlank { "未命名" }
        dao.upsert(
            ProjectEntity(
                id = id,
                createdAt = System.currentTimeMillis(),
                title = title,
                idea = idea,
                durationSec = durationSec,
                aspectRatio = aspectRatio,
                platform = platform,
                uvsJson = CompactJson.encodeToString(Uvs.serializer(), uvs),
                valid = valid,
            ),
        )
        return id
    }

    suspend fun delete(id: String) = dao.delete(id)

    suspend fun rename(id: String, title: String) = dao.rename(id, title.trim().ifEmpty { "未命名" })

    suspend fun count(): Int = dao.count()

    suspend fun clearAll() = dao.clear()

    /** 占用空间（按 UVS 文本字节估算，够用且不依赖系统 API） */
    suspend fun usedBytes(): Long = dao.all().sumOf { it.uvsJson.toByteArray().size.toLong() }

    /** 把一条历史重新导出成可再次导入的完整包 */
    suspend fun exportBundle(id: String): String? {
        val p = byId(id) ?: return null
        val uvs = p.uvs ?: return null
        return Transfer.buildExport(uvs, ExportInput(p.idea, p.durationSec, p.aspectRatio, p.platform))
    }
}

fun ProjectEntity.toProject(): Project = Project(
    id = id,
    createdAt = createdAt,
    title = title,
    idea = idea,
    durationSec = durationSec,
    aspectRatio = aspectRatio,
    platform = platform,
    uvs = runCatching { AppJson.decodeFromString(Uvs.serializer(), uvsJson) }.getOrNull(),
    uvsJson = uvsJson,
    valid = valid,
)
