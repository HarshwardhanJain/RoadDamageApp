package com.example.roaddamageapp.data.model

import com.google.gson.annotations.SerializedName

data class AnalyticsTimelinePoint(
    val period: String,
    val complaints: Int,
    val surveys: Int
)

data class DamageBreakdownPoint(
    val period: String,
    @SerializedName("damage_type") val damageType: String,
    val count: Int
)

data class SeverityTrendPoint(
    val period: String,
    val severity: String,
    val count: Int
)
