package com.example.roaddamageapp.data.model

import com.google.gson.annotations.SerializedName

data class SurveyDetailResponse(
    val id: String,
    val title: String,
    val description: String?,
    val status: String,
    @SerializedName("submitted_at") val submittedAt: Long
)
