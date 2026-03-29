package com.example.roaddamageapp.data.model

data class AdminSurveyResponse(
    val id: String,
    val title: String,
    val description: String? = null,
    val submittedBy: String,
    val submittedAt: Long,
    val status: String,
    val hasVideo: Boolean = false
)
