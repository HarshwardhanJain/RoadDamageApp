package com.example.roaddamageapp.data.model

import com.google.gson.annotations.SerializedName

data class DetectionResultResponse(
    val detected: Boolean,
    @SerializedName("detection_count") val detectionCount: Int = 0,
    @SerializedName("best_confidence") val bestConfidence: Float? = null,
    @SerializedName("best_damage_type") val bestDamageType: String? = null,
    val severity: String? = null,                    // LOW | MEDIUM | HIGH | CRITICAL
    val bbox: List<Float>? = null,                   // [x1, y1, x2, y2] pixels
    @SerializedName("annotated_image_url") val annotatedImageUrl: String? = null,
    @SerializedName("frames_processed") val framesProcessed: Int? = null,
    @SerializedName("processing_time_ms") val processingTimeMs: Int? = null,
    @SerializedName("detected_at") val detectedAt: Long? = null
)
