package com.example.roaddamageapp.data.model

data class AdminGpsTrackPoint(val lat: Double, val lng: Double)

data class AdminGpsTrackResponse(
    val surveyId: String,
    val title: String,
    val points: List<AdminGpsTrackPoint>
)
