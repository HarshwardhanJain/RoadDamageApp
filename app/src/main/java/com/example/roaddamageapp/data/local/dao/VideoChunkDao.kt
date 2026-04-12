package com.example.roaddamageapp.data.local.dao

import androidx.room.*
import com.example.roaddamageapp.data.local.entity.VideoChunkEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoChunkDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(chunk: VideoChunkEntity): Long

    @Update
    suspend fun update(chunk: VideoChunkEntity)

    @Delete
    suspend fun delete(chunk: VideoChunkEntity)

    @Query("SELECT * FROM video_chunks WHERE courseId = :courseId ORDER BY recordedAt ASC")
    fun getChunksForCourse(courseId: Long): Flow<List<VideoChunkEntity>>

    @Query("SELECT * FROM video_chunks WHERE uploadStatus = 'PENDING' ORDER BY recordedAt ASC")
    suspend fun getPendingChunks(): List<VideoChunkEntity>

    @Query("SELECT * FROM video_chunks WHERE id = :id")
    suspend fun getById(id: Long): VideoChunkEntity?

    @Query("UPDATE video_chunks SET uploadStatus = :status WHERE id = :id")
    suspend fun updateUploadStatus(id: Long, status: String)

    @Query("UPDATE video_chunks SET uploadStatus = :status, serverChunkId = :serverChunkId WHERE id = :id")
    suspend fun markUploaded(id: Long, status: String = "UPLOADED", serverChunkId: String)

    @Query("UPDATE video_chunks SET retryCount = retryCount + 1, uploadStatus = 'FAILED' WHERE id = :id")
    suspend fun incrementRetry(id: Long)

    @Query("SELECT COUNT(*) FROM video_chunks WHERE courseId = :courseId AND uploadStatus != 'UPLOADED'")
    suspend fun getPendingCountForCourse(courseId: Long): Int

    @Query("SELECT * FROM video_chunks WHERE serverChunkId = :serverChunkId LIMIT 1")
    suspend fun getByServerChunkId(serverChunkId: String): VideoChunkEntity?

    @Query("SELECT * FROM video_chunks ORDER BY recordedAt ASC")
    fun getAllChunks(): Flow<List<VideoChunkEntity>>
}
