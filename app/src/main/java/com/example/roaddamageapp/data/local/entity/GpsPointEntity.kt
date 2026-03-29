package com.example.roaddamageapp.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Individual GPS sample recorded during a video chunk.
 * These are also written to the companion JSON file alongside the video.
 */
@Entity(
    tableName = "gps_points",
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
data class GpsPointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val chunkId: Long,
    /** epoch millis */
    val timestamp: Long,
    val latitude: Double,
    val longitude: Double,
    val altitude: Double,
    /** metres/sec */
    val speed: Float,
    /** metres */
    val accuracy: Float
)
