package com.example.roaddamageapp.data.model

data class LoginResponse(
    val accessToken: String,
    val tokenType: String = "bearer",
    val expiresIn: Int
)
