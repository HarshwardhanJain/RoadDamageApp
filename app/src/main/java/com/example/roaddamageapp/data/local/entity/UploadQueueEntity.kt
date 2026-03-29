package com.example.roaddamageapp.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Generic upload queue entry. WorkManager picks these up and processes them.
 * Keeps WorkManager request IDs so we can cancel/observe individual uploads.
 */
@Entity(tableName = "upload_queue")
data class UploadQueueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** CHUNK | COMPLAINT */
    val itemType: String,
    /** id from video_chunks or complaints table */
    val itemId: Long,
    /** WorkManager work request UUID string */
    val workRequestId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    /** QUEUED | IN_PROGRESS | DONE | FAILED */
    val status: String = "QUEUED",
    val retryCount: Int = 0,
    val lastAttemptAt: Long? = null,
    val errorMessage: String? = null
)
