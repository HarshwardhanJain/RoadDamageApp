package com.example.roaddamageapp.data.model

data class AdminComplaintResponse(
    val id: String,
    val title: String,
    val description: String,
    val damageType: String,
    val latitude: Double,
    val longitude: Double,
    val status: String,         // OPEN | IN_REVIEW | RESOLVED | REJECTED
    val submittedBy: String,
    val submittedAt: Long,
    val hasPhoto: Boolean = false
)
