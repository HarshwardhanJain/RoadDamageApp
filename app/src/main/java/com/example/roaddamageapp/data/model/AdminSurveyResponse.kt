package com.example.roaddamageapp.data.model

data class AdminSurveyResponse(
    val id: String,
    val title: String,
    val description: String? = null,
    val submittedBy: String,
    val submittedAt: Long,
    val status: String,         // OPEN | IN_REVIEW | APPROVED | REJECTED
    val hasVideo: Boolean = false,
    val detection: DetectionResultResponse? = null  // null while IN_REVIEW or not yet submitted
)
