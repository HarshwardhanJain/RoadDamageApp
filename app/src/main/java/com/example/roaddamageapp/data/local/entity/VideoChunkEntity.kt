package com.example.roaddamageapp.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Metadata for one recorded video chunk.
 * The actual file lives at [localFilePath].
 */
@Entity(
    tableName = "video_chunks",
    foreignKeys = [
        ForeignKey(
            entity = CourseEntity::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("courseId")]
)
data class VideoChunkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseId: Long,
    /** Absolute path on device storage */
    val localFilePath: String,
    /** Companion GPS JSON file path */
    val gpsFilePath: String,
    /** epoch millis — recording start */
    val recordedAt: Long = System.currentTimeMillis(),
    /** seconds */
    val durationSeconds: Int,
    /** DAY | NIGHT */
    val timeOfDay: String,
    /** PENDING | UPLOADING | UPLOADED | FAILED */
    val uploadStatus: String = "PENDING",
    /** Server-assigned ID after successful upload, null until then */
    val serverChunkId: String? = null,
    val retryCount: Int = 0
)
