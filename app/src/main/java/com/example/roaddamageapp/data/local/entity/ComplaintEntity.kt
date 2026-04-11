package com.example.roaddamageapp.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A road damage complaint filed by a citizen user.
 * Can include a photo or short video attachment.
 */
@Entity(tableName = "complaints")
data class ComplaintEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** The userId (from UserSession/server) of the citizen who filed this complaint */
    val userId: String = "",
    val title: String,
    val description: String,
    /** POTHOLE | CRACK | FLOODING | OTHER */
    val damageType: String,
    val latitude: Double,
    val longitude: Double,
    /** Absolute path to attached photo/video, null if none */
    val localMediaPath: String? = null,
    /** PHOTO | VIDEO | null */
    val mediaType: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    /** PENDING | UPLOADING | SUBMITTED | FAILED */
    val uploadStatus: String = "PENDING",
    /** Server-assigned ID after successful submission */
    val serverComplaintId: String? = null,
    /** OPEN | IN_REVIEW | APPROVED | REJECTED — set after server sync */
    val reviewStatus: String = "OPEN",
    val retryCount: Int = 0
)
