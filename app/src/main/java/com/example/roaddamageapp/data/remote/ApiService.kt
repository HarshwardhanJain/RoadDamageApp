package com.example.roaddamageapp.data.remote

import com.example.roaddamageapp.data.model.AdminComplaintResponse
import com.example.roaddamageapp.data.model.AdminSurveyResponse
import com.example.roaddamageapp.data.model.ComplaintDetailResponse
import com.example.roaddamageapp.data.model.SurveyVideoUrlsResponse
import com.example.roaddamageapp.data.model.AdminUserResponse
import com.example.roaddamageapp.data.model.BanUserRequest
import com.example.roaddamageapp.data.model.ChunkUploadResponse
import com.example.roaddamageapp.data.model.ComplaintUploadResponse
import com.example.roaddamageapp.data.model.GenericMessageResponse
import com.example.roaddamageapp.data.model.LoginRequest
import com.example.roaddamageapp.data.model.LoginResponse
import com.example.roaddamageapp.data.model.MeResponse
import com.example.roaddamageapp.data.model.UpdateProfileRequest
import com.example.roaddamageapp.data.model.SignupRequest
import com.example.roaddamageapp.data.model.SignupResponse
import com.example.roaddamageapp.data.model.UpdateComplaintStatusRequest
import com.example.roaddamageapp.data.model.WarnUserRequest
import com.example.roaddamageapp.data.model.AccountDeletionRequestBody
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path

interface ApiService {

    @POST("auth/login")
    suspend fun login(@Body req: LoginRequest): LoginResponse

    @POST("auth/register")
    suspend fun register(@Body req: SignupRequest): SignupResponse

    // Authorization header is added automatically by AuthInterceptor
    @GET("users/me")
    suspend fun me(): MeResponse

    @PATCH("users/me")
    suspend fun updateProfile(@Body req: UpdateProfileRequest): MeResponse

    /** Submit a road damage complaint (photo optional). */
    @Multipart
    @POST("complaints")
    suspend fun submitComplaint(
        @Part("title") title: RequestBody,
        @Part("description") description: RequestBody,
        @Part("damage_type") damageType: RequestBody,
        @Part("latitude") latitude: RequestBody,
        @Part("longitude") longitude: RequestBody,
        @Part photo: MultipartBody.Part?
    ): ComplaintUploadResponse

    @DELETE("complaints/{id}")
    suspend fun deleteComplaint(@Path("id") id: String): GenericMessageResponse

    /** Edit an existing complaint (only PENDING/OPEN, owner only). */
    @Multipart
    @PATCH("complaints/{id}")
    suspend fun updateComplaint(
        @Path("id") id: String,
        @Part("title") title: RequestBody?,
        @Part("description") description: RequestBody?,
        @Part("damage_type") damageType: RequestBody?,
        @Part photo: MultipartBody.Part?
    ): ComplaintUploadResponse

    /** Get signed Supabase video URLs for a survey's chunks. */
    @GET("surveys/{surveyId}/video-urls")
    suspend fun getSurveyVideoUrls(@Path("surveyId") surveyId: String): SurveyVideoUrlsResponse

    @POST("account/delete-request")
    suspend fun requestAccountDeletion(@Body req: AccountDeletionRequestBody): GenericMessageResponse

    @DELETE("users/me")
    suspend fun deleteMyAccount(): GenericMessageResponse

    // ── Admin endpoints (role=admin only) ────────────────────────────────────

    @GET("complaints/{id}")
    suspend fun getComplaint(@Path("id") id: String): ComplaintDetailResponse

    @GET("admin/complaints")
    suspend fun adminGetComplaints(): List<AdminComplaintResponse>

    @GET("admin/surveys")
    suspend fun adminGetSurveys(): List<AdminSurveyResponse>

    @PATCH("admin/complaints/{id}/status")
    suspend fun adminUpdateComplaintStatus(
        @Path("id") id: String,
        @Body req: UpdateComplaintStatusRequest
    ): GenericMessageResponse

    @GET("admin/users")
    suspend fun adminGetUsers(): List<AdminUserResponse>

    @PATCH("admin/users/{id}/warn")
    suspend fun adminWarnUser(
        @Path("id") id: String,
        @Body req: WarnUserRequest
    ): GenericMessageResponse

    @PATCH("admin/users/{id}/ban")
    suspend fun adminBanUser(
        @Path("id") id: String,
        @Body req: BanUserRequest
    ): GenericMessageResponse

    @PATCH("admin/users/{id}/unban")
    suspend fun adminUnbanUser(@Path("id") id: String): GenericMessageResponse

    @PATCH("admin/users/{id}/make-admin")
    suspend fun adminMakeAdmin(@Path("id") id: String): GenericMessageResponse

    @PATCH("admin/users/{id}/remove-admin")
    suspend fun adminRemoveAdmin(@Path("id") id: String): GenericMessageResponse

    // ── Survey upload ─────────────────────────────────────────────────────────

    /** Upload one recorded video chunk + companion GPS JSON. */
    @Multipart
    @POST("surveys/chunks")
    suspend fun uploadChunk(
        @Part video: MultipartBody.Part,
        @Part gps: MultipartBody.Part?,
        @Part("course_id") courseId: RequestBody,
        @Part("time_of_day") timeOfDay: RequestBody,
        @Part("recorded_at") recordedAt: RequestBody,
        @Part("duration_seconds") durationSeconds: RequestBody
    ): ChunkUploadResponse
}
