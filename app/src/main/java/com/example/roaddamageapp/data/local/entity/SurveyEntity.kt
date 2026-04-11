package com.example.roaddamageapp.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A named survey route created by a field worker.
 * e.g. "NH-44 Morning Run 2026-03-24"
 */
@Entity(tableName = "courses")
data class SurveyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    /** field_worker user id from backend */
    val createdByUserId: String,
    /** epoch millis */
    val createdAt: Long = System.currentTimeMillis(),
    /** ACTIVE | COMPLETED | UPLOADING */
    val status: String = "ACTIVE",
    /** Server-assigned UUID after successful POST /surveys, null until then */
    val serverSurveyId: String? = null,
    /** AI analysis result synced from server: APPROVED | REJECTED | IN_REVIEW | "" */
    val reviewStatus: String = ""
)
