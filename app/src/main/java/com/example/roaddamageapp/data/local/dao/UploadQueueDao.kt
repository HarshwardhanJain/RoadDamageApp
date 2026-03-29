package com.example.roaddamageapp.data.local.dao

import androidx.room.*
import com.example.roaddamageapp.data.local.entity.UploadQueueEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UploadQueueDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun enqueue(item: UploadQueueEntity): Long

    @Update
    suspend fun update(item: UploadQueueEntity)

    @Delete
    suspend fun delete(item: UploadQueueEntity)

    @Query("SELECT * FROM upload_queue WHERE status = 'QUEUED' ORDER BY createdAt ASC")
    suspend fun getQueued(): List<UploadQueueEntity>

    @Query("SELECT * FROM upload_queue ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<UploadQueueEntity>>

    @Query("SELECT * FROM upload_queue WHERE id = :id")
    suspend fun getById(id: Long): UploadQueueEntity?

    @Query("SELECT * FROM upload_queue WHERE itemType = :type AND itemId = :itemId LIMIT 1")
    suspend fun findByItem(type: String, itemId: Long): UploadQueueEntity?

    @Query("UPDATE upload_queue SET status = :status, workRequestId = :workRequestId WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, workRequestId: String? = null)

    @Query("UPDATE upload_queue SET status = 'FAILED', retryCount = retryCount + 1, lastAttemptAt = :now, errorMessage = :error WHERE id = :id")
    suspend fun markFailed(id: Long, now: Long, error: String?)

    @Query("DELETE FROM upload_queue WHERE status = 'DONE'")
    suspend fun clearCompleted()
}
