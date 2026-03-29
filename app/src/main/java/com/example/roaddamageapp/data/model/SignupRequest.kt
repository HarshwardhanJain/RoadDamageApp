package com.example.roaddamageapp.data.model

data class SignupRequest(
    val firstName: String,
    val lastName: String,
    val mobile: String? = null,
    val email: String,
    val password: String
)
