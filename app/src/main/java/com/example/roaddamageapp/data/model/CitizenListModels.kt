package com.example.roaddamageapp.data.model

data class CitizenComplaintListItem(
    val id: String,
    val title: String,
    val description: String?,
    val submittedAt: Long
)

data class CitizenSurveyListItem(
    val id: String,
    val title: String,
    val description: String?,
    val submittedAt: Long
)
