package com.example.roaddamageapp.data.model

data class UpdateComplaintStatusRequest(val status: String)

data class BanUserRequest(
    val reason: String,
    val isPermanent: Boolean = false,
    val banUntilMs: Long? = null
)

data class WarnUserRequest(val reason: String)

data class GenericMessageResponse(val message: String)
