package com.example.roaddamageapp.data.model

data class LoginRequest(
    val email: String,
    val password: String,
    val rememberMe: Boolean = true
)
