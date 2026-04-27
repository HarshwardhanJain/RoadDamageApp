package com.example.roaddamageapp.data.model

import com.google.gson.annotations.SerializedName

data class AnalyticsTimelinePoint(
    val month: String,
    val complaints: Int,
    val surveys: Int
)

data class DamageBreakdownPoint(
    val month: String,
    @SerializedName("damage_type") val damageType: String,
    val count: Int
)
