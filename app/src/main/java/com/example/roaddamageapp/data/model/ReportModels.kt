package com.example.roaddamageapp.data.model

import com.google.gson.annotations.SerializedName

data class ReportRequest(
    @SerializedName("from_ms")     val fromMs: Long,
    @SerializedName("to_ms")      val toMs: Long,
    @SerializedName("damage_type") val damageType: String? = null,
    @SerializedName("include_ai")  val includeAi: Boolean = true
)

data class ReportResponse(
    @SerializedName("report_text") val reportText: String,
    val stats: Map<String, Any>
)

data class ExportRequest(
    @SerializedName("from_ms")      val fromMs: Long,
    @SerializedName("to_ms")       val toMs: Long,
    val format: String,
    @SerializedName("damage_type")  val damageType: String? = null,
    @SerializedName("report_text")  val reportText: String = ""
)
