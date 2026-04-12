package com.example.roaddamageapp.data.model

import com.google.gson.annotations.SerializedName

data class AdminDetectionItem(
    @SerializedName("damage_type")  val damageType: String,
    val severity: String,
    @SerializedName("event_count")  val eventCount: Int,
    val confidence: Float,
    val latitude: Double,
    val longitude: Double,
    @SerializedName("survey_id")    val surveyId: String?,
    @SerializedName("survey_title") val surveyTitle: String?,
)

data class AdminDetectionsResponse(
    val detections: List<AdminDetectionItem>
)
