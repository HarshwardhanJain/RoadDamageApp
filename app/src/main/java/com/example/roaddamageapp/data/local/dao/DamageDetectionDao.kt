package com.example.roaddamageapp.data.local.dao

import androidx.room.*
import com.example.roaddamageapp.data.local.entity.DamageDetectionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DamageDetectionDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(detection: DamageDetectionEntity): Long

    /** Insert list, ignoring duplicates (serverDetectionId uniqueness enforced at app level) */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(detections: List<DamageDetectionEntity>)

    @Query("SELECT * FROM damage_detections WHERE chunkId = :chunkId")
    suspend fun getForChunk(chunkId: Long): List<DamageDetectionEntity>

    /** All detections for the damage map, ordered by severity for rendering priority */
    @Query("SELECT * FROM damage_detections ORDER BY detectedAt DESC")
    fun getAllDetections(): Flow<List<DamageDetectionEntity>>

    /** Detections belonging to surveys recorded by the given user */
    @Query("""
        SELECT dd.* FROM damage_detections dd
        INNER JOIN video_chunks vc ON dd.chunkId = vc.id
        INNER JOIN courses c ON vc.courseId = c.id
        WHERE c.createdByUserId = :userId
        ORDER BY dd.detectedAt DESC
    """)
    fun getDetectionsByUserId(userId: String): Flow<List<DamageDetectionEntity>>

    @Query("SELECT * FROM damage_detections WHERE severity = :severity ORDER BY detectedAt DESC")
    fun getDetectionsBySeverity(severity: String): Flow<List<DamageDetectionEntity>>

    /** Deduplication check — returns true if already stored */
    @Query("SELECT COUNT(*) > 0 FROM damage_detections WHERE serverDetectionId = :serverDetectionId")
    suspend fun exists(serverDetectionId: String): Boolean

    @Query("DELETE FROM damage_detections WHERE chunkId = :chunkId")
    suspend fun deleteForChunk(chunkId: Long)
}
