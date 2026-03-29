package com.example.roaddamageapp.data.model

data class ComplaintDetailResponse(
    val id: String,
    val title: String,
    val description: String?,
    val damageType: String,
    val status: String,
    val latitude: Double,
    val longitude: Double,
    val submittedAt: Long,
    val submittedBy: String,
    val mediaUrl: String? = null
)
