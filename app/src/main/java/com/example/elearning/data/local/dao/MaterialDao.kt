package com.example.elearning.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.elearning.data.local.entity.MaterialEntity
import kotlinx.coroutines.flow.Flow

data class DownloadedRow(val id: String, val courseId: String, val title: String, val type: String, val localPath: String?)

@Dao
interface MaterialDao {
    @Query("SELECT id, courseId, title, type, localPath FROM materials WHERE isDownloaded = 1 ORDER BY courseId, title, id")
    fun observeDownloaded(): Flow<List<DownloadedRow>>

    @Query("SELECT * FROM materials ORDER BY courseId, id")
    fun observeAll(): Flow<List<MaterialEntity>>

    @Query("SELECT * FROM materials WHERE courseId = :courseId")
    fun observeByCourse(courseId: String): Flow<List<MaterialEntity>>

    @Query("SELECT * FROM materials WHERE id = :id")
    fun observeById(id: String): Flow<MaterialEntity?>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNew(list: List<MaterialEntity>): List<Long>

    @Query("UPDATE materials SET localPath = :localPath, isDownloaded = 1 WHERE id = :id")
    suspend fun markDownloaded(id: String, localPath: String): Int

    @Query("UPDATE materials SET localPath = NULL, isDownloaded = 0 WHERE id = :id")
    suspend fun clearDownload(id: String): Int

    @androidx.room.Transaction
    suspend fun insertAll(list: List<MaterialEntity>): List<Long> {
        val ids = insertNew(list)
        list.forEachIndexed { i, row ->
            if (ids[i] == -1L) updateCatalogFields(row.id, row.courseId, row.title, row.type, row.contentUrl)
        }
        return ids
    }

    @Query("""UPDATE materials SET
        localPath = CASE WHEN type != :type OR contentUrl != :url THEN NULL ELSE localPath END,
        isDownloaded = CASE WHEN type != :type OR contentUrl != :url THEN 0 ELSE isDownloaded END,
        courseId = :courseId, title = :title, type = :type, contentUrl = :url WHERE id = :id""")
    suspend fun updateCatalogFields(id: String, courseId: String, title: String, type: String, url: String): Int

    @Query("""UPDATE materials SET localPath = :path, isDownloaded = 1
        WHERE id = :id AND type = :type AND contentUrl = :url""")
    suspend fun markCurrentDownload(id: String, path: String, type: String, url: String): Int

    @Query("DELETE FROM materials WHERE id IN (:ids)")
    suspend fun deleteMaterials(ids: List<String>): Int
}
