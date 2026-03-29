package com.example.roaddamageapp.data.model

data class MeResponse(
    val id: String,
    val email: String,
    val name: String,
    val role: String = "citizen", // "citizen" | "admin"
    val mobile: String? = null
)
