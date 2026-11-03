package com.myai.uvs.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val createdAt: Long,
    val title: String,
    val idea: String,
    val durationSec: Int,
    val aspectRatio: String,
    val platform: String,
    val uvsJson: String,
    val valid: Boolean,
)

@Dao
interface ProjectDao {

    @Query("SELECT * FROM projects ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY createdAt DESC")
    suspend fun all(): List<ProjectEntity>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun byId(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun delete(id: String)

    @Query("UPDATE projects SET title = :title WHERE id = :id")
    suspend fun rename(id: String, title: String)

    @Query("DELETE FROM projects")
    suspend fun clear()

    @Query("SELECT COUNT(*) FROM projects")
    suspend fun count(): Int
}

@Database(entities = [ProjectEntity::class], version = 1, exportSchema = false)
abstract class UvsDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
}
