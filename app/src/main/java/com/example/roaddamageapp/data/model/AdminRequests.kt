package com.example.roaddamageapp.data.model

data class UpdateComplaintStatusRequest(val status: String)

data class BanUserRequest(
    val reason: String,
    val isPermanent: Boolean = false,
    val banUntilMs: Long? = null
)

data class WarnUserRequest(val reason: String)

data class IssueWarnRequest(
    val source_type: String,
    val source_id: String,
    val message: String
)

data class WarnPreviewRequest(
    val source_type: String,
    val source_id: String
)

data class GenericMessageResponse(val message: String)
