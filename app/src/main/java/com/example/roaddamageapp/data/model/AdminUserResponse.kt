package com.example.roaddamageapp.data.model

data class AdminUserResponse(
    val id: String,
    val name: String,
    val email: String,
    val role: String,
    val isBanned: Boolean = false,
    val banReason: String? = null,
    val banUntilMs: Long? = null,
    val warningCount: Int = 0,
    val reportCount: Int = 0,
    val falseReportCount: Int = 0
)
