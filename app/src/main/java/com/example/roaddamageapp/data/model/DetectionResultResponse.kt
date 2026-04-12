package com.example.roaddamageapp.data.model

import com.google.gson.annotations.SerializedName

data class DamageTypeBreakdown(
    @SerializedName("damage_type") val damageType: String,
    val count: Int,
    @SerializedName("avg_confidence") val avgConfidence: Float,
    @SerializedName("proximity_severity") val proximitySeverity: String? = null
)

data class DetectionResultResponse(
    val detected: Boolean,
    @SerializedName("detection_count") val detectionCount: Int = 0,
    @SerializedName("avg_confidence") val avgConfidence: Float? = null,
    @SerializedName("damage_breakdown") val damageBreakdown: List<DamageTypeBreakdown>? = null,
    // kept for backward-compat (complaints still use these)
    @SerializedName("best_confidence") val bestConfidence: Float? = null,
    @SerializedName("best_damage_type") val bestDamageType: String? = null,
    val severity: String? = null,
    @SerializedName("proximity_severity") val proximitySeverity: String? = null,
    val bbox: List<Float>? = null,
    @SerializedName("annotated_image_url") val annotatedImageUrl: String? = null,
    @SerializedName("frames_processed") val framesProcessed: Int? = null,
    @SerializedName("processing_time_ms") val processingTimeMs: Int? = null,
    @SerializedName("detected_at") val detectedAt: Long? = null
)
