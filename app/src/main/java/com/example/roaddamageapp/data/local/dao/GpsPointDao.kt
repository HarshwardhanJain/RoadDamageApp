package com.example.roaddamageapp.data.local.dao

import androidx.room.*
import com.example.roaddamageapp.data.local.entity.GpsPointEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GpsPointDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(point: GpsPointEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(points: List<GpsPointEntity>)

    @Query("SELECT * FROM gps_points WHERE chunkId = :chunkId ORDER BY timestamp ASC")
    suspend fun getPointsForChunk(chunkId: Long): List<GpsPointEntity>

    @Query("SELECT * FROM gps_points WHERE chunkId = :chunkId ORDER BY timestamp ASC")
    fun observePointsForChunk(chunkId: Long): Flow<List<GpsPointEntity>>

    @Query("DELETE FROM gps_points WHERE chunkId = :chunkId")
    suspend fun deleteForChunk(chunkId: Long)

    /**
     * All GPS points for every chunk in a course, ordered by time.
     * Distance calculation is done in the repository layer using Location.distanceBetween().
     */
    @Query("""
        SELECT * FROM gps_points
        WHERE chunkId IN (SELECT id FROM video_chunks WHERE courseId = :courseId)
        ORDER BY timestamp ASC
    """)
    suspend fun getPointsForCourse(courseId: Long): List<GpsPointEntity>

    /** Reactive version — emits a new list whenever points are inserted/deleted for a course. */
    @Query("""
        SELECT * FROM gps_points
        WHERE chunkId IN (SELECT id FROM video_chunks WHERE courseId = :courseId)
        ORDER BY timestamp ASC
    """)
    fun observePointsForCourse(courseId: Long): Flow<List<GpsPointEntity>>
}
