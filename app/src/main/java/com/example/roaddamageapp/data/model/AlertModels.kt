package com.example.roaddamageapp.data.model

import com.google.gson.annotations.SerializedName

data class AlertResponse(
    val id: String,
    val title: String,
    val message: String,
    @SerializedName("source_type") val sourceType: String?,
    @SerializedName("source_id")   val sourceId: String?,
    @SerializedName("is_read")     val isRead: Boolean,
    @SerializedName("created_at")  val createdAt: String
)
