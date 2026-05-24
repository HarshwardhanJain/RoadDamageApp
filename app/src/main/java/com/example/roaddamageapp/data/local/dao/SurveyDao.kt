package com.example.roaddamageapp.data.local.dao

import androidx.room.*
import com.example.roaddamageapp.data.local.entity.SurveyEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SurveyDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(survey: SurveyEntity): Long

    @Update
    suspend fun update(survey: SurveyEntity)

    @Delete
    suspend fun delete(survey: SurveyEntity)

    @Query("SELECT * FROM courses ORDER BY createdAt DESC")
    fun getAllSurveys(): Flow<List<SurveyEntity>>

    @Query("SELECT * FROM courses WHERE createdByUserId = :userId ORDER BY createdAt DESC")
    fun getSurveysByUser(userId: String): Flow<List<SurveyEntity>>

    @Query("SELECT * FROM courses WHERE createdByUserId = :userId ORDER BY createdAt DESC")
    suspend fun getSurveysOnce(userId: String): List<SurveyEntity>

    @Query("SELECT * FROM courses WHERE id = :id")
    suspend fun getById(id: Long): SurveyEntity?

    @Query("SELECT * FROM courses WHERE status = 'ACTIVE' ORDER BY createdAt DESC")
    fun getActiveSurveys(): Flow<List<SurveyEntity>>

    @Query("UPDATE courses SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String)

    @Query("UPDATE courses SET serverSurveyId = :serverId WHERE id = :id")
    suspend fun updateServerSurveyId(id: Long, serverId: String)

    @Query("UPDATE courses SET reviewStatus = :reviewStatus WHERE serverSurveyId = :serverId")
    suspend fun updateReviewStatus(serverId: String, reviewStatus: String)

    @Query("DELETE FROM courses WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("SELECT COUNT(*) FROM courses WHERE serverSurveyId = :serverId")
    suspend fun existsByServerId(serverId: String): Int

    @Query("UPDATE courses SET reviewStatus = :reviewStatus WHERE serverSurveyId = :serverId")
    suspend fun updateDetailByServerId(serverId: String, reviewStatus: String)
}
