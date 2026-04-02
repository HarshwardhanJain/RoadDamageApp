package com.example.roaddamageapp.data.model

enum class SubmissionType { COMPLAINT, SURVEY }

data class AdminSubmissionItem(
    val id: String,
    val type: SubmissionType,
    val title: String,
    val submittedBy: String,       // email — primary key combined with title
    val submittedAt: Long,
    val status: String,
    // Complaint-specific (null for surveys)
    val damageType: String? = null,
    val hasPhoto: Boolean = false,
    val mediaUrl: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    // Survey-specific (null for complaints)
    val description: String? = null,
    val hasVideo: Boolean = false,
    // AI detection result — null while IN_REVIEW or not yet processed
    val detection: DetectionResultResponse? = null
)
