package com.example.roaddamageapp.data.local.dao

import androidx.room.*
import com.example.roaddamageapp.data.local.entity.CourseEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CourseDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(course: CourseEntity): Long

    @Update
    suspend fun update(course: CourseEntity)

    @Delete
    suspend fun delete(course: CourseEntity)

    @Query("SELECT * FROM courses ORDER BY createdAt DESC")
    fun getAllCourses(): Flow<List<CourseEntity>>

    @Query("SELECT * FROM courses WHERE createdByUserId = :userId ORDER BY createdAt DESC")
    fun getCoursesByUser(userId: String): Flow<List<CourseEntity>>

    @Query("SELECT * FROM courses WHERE id = :id")
    suspend fun getById(id: Long): CourseEntity?

    @Query("SELECT * FROM courses WHERE status = 'ACTIVE' ORDER BY createdAt DESC")
    fun getActiveCourses(): Flow<List<CourseEntity>>

    @Query("UPDATE courses SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String)

    @Query("UPDATE courses SET serverSurveyId = :serverId WHERE id = :id")
    suspend fun updateServerSurveyId(id: Long, serverId: String)

    @Query("UPDATE courses SET reviewStatus = :reviewStatus WHERE serverSurveyId = :serverId")
    suspend fun updateReviewStatus(serverId: String, reviewStatus: String)

    @Query("DELETE FROM courses WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)
}
