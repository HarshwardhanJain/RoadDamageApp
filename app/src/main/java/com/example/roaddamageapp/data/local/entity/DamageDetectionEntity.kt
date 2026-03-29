package com.example.roaddamageapp.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * ML damage detection result returned from the cloud backend,
 * linked to the specific chunk it was detected in.
 */
@Entity(
    tableName = "damage_detections",
    foreignKeys = [
        ForeignKey(
            entity = VideoChunkEntity::class,
            parentColumns = ["id"],
            childColumns = ["chunkId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("chunkId")]
)
data class DamageDetectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val chunkId: Long,
    /** Server-assigned detection ID — used for deduplication */
    val serverDetectionId: String,
    /** POTHOLE | CRACK | RUTTING | PATCHING | etc. */
    val damageType: String,
    /** LOW | MEDIUM | HIGH | CRITICAL */
    val severity: String,
    val latitude: Double,
    val longitude: Double,
    /** 0.0 – 1.0 confidence score from ML model */
    val confidence: Float,
    /** epoch millis offset inside the chunk where damage appears */
    val timestampOffsetMs: Long,
    val detectedAt: Long = System.currentTimeMillis()
)
