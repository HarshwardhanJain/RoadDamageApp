package com.example.roaddamageapp.data.local.dao

import androidx.room.*
import com.example.roaddamageapp.data.local.entity.ComplaintEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ComplaintDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(complaint: ComplaintEntity): Long

    @Update
    suspend fun update(complaint: ComplaintEntity)

    @Delete
    suspend fun delete(complaint: ComplaintEntity)

    @Query("SELECT * FROM complaints ORDER BY createdAt DESC")
    fun getAllComplaints(): Flow<List<ComplaintEntity>>

    @Query("SELECT * FROM complaints WHERE userId = :userId ORDER BY createdAt DESC")
    fun getComplaintsByUserId(userId: String): Flow<List<ComplaintEntity>>

    @Query("SELECT * FROM complaints WHERE uploadStatus = 'PENDING' OR uploadStatus = 'FAILED'")
    suspend fun getUnsubmittedComplaints(): List<ComplaintEntity>

    @Query("SELECT * FROM complaints WHERE id = :id")
    suspend fun getById(id: Long): ComplaintEntity?

    @Query("UPDATE complaints SET uploadStatus = :status WHERE id = :id")
    suspend fun updateUploadStatus(id: Long, status: String)

    @Query("UPDATE complaints SET uploadStatus = 'SUBMITTED', serverComplaintId = :serverComplaintId WHERE id = :id")
    suspend fun markSubmitted(id: Long, serverComplaintId: String)

    @Query("UPDATE complaints SET reviewStatus = :reviewStatus WHERE serverComplaintId = :serverComplaintId")
    suspend fun updateReviewStatus(serverComplaintId: String, reviewStatus: String)

    @Query("UPDATE complaints SET retryCount = retryCount + 1, uploadStatus = 'FAILED' WHERE id = :id")
    suspend fun incrementRetry(id: Long)

    @Query("SELECT COUNT(*) FROM complaints WHERE serverComplaintId = :serverId")
    suspend fun existsByServerId(serverId: String): Int

    @Query("UPDATE complaints SET damageType = :damageType, latitude = :latitude, longitude = :longitude, reviewStatus = :reviewStatus WHERE serverComplaintId = :serverId")
    suspend fun updateDetailByServerId(serverId: String, damageType: String, latitude: Double, longitude: Double, reviewStatus: String)
}
