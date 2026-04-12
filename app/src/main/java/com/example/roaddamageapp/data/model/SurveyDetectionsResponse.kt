package com.example.roaddamageapp.data.model

import com.google.gson.annotations.SerializedName

data class SurveyDetectionItem(
    @SerializedName("damage_type")     val damageType: String,
    val severity: String?,
    val confidence: Float,
    val latitude: Double,
    val longitude: Double,
    @SerializedName("server_chunk_id") val serverChunkId: String?,
    @SerializedName("frame_idx")       val frameIdx: Int = 0,
)

data class SurveyDetectionsResponse(
    @SerializedName("survey_id")  val surveyId: String,
    val detections: List<SurveyDetectionItem>
)
