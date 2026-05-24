package com.example.roaddamageapp.data.remote

import com.example.roaddamageapp.data.model.AlertResponse
import com.example.roaddamageapp.data.model.CitizenComplaintListItem
import com.example.roaddamageapp.data.model.CitizenSurveyListItem
import com.example.roaddamageapp.data.model.AdminComplaintResponse
import com.example.roaddamageapp.data.model.AdminDetectionsResponse
import com.example.roaddamageapp.data.model.AdminGpsTrackResponse
import com.example.roaddamageapp.data.model.AdminSurveyResponse
import com.example.roaddamageapp.data.model.ComplaintDetailResponse
import com.example.roaddamageapp.data.model.SurveyVideoUrlsResponse
import com.example.roaddamageapp.data.model.AdminUserResponse
import com.example.roaddamageapp.data.model.BanUserRequest
import com.example.roaddamageapp.data.model.ChunkUploadResponse
import com.example.roaddamageapp.data.model.ComplaintUploadResponse
import com.example.roaddamageapp.data.model.SurveyCreateRequest
import com.example.roaddamageapp.data.model.SurveyCreateResponse
import com.example.roaddamageapp.data.model.SurveyDetailResponse
import com.example.roaddamageapp.data.model.SurveyDetectionsResponse
import com.example.roaddamageapp.data.model.GenericMessageResponse
import com.example.roaddamageapp.data.model.LoginRequest
import com.example.roaddamageapp.data.model.LoginResponse
import com.example.roaddamageapp.data.model.MeResponse
import com.example.roaddamageapp.data.model.UpdateProfileRequest
import com.example.roaddamageapp.data.model.SignupRequest
import com.example.roaddamageapp.data.model.SignupResponse
import com.example.roaddamageapp.data.model.UpdateComplaintStatusRequest
import com.example.roaddamageapp.data.model.IssueWarnRequest
import com.example.roaddamageapp.data.model.WarnPreviewRequest
import com.example.roaddamageapp.data.model.WarnUserRequest
import com.example.roaddamageapp.data.model.AccountDeletionRequestBody
import com.example.roaddamageapp.data.model.AnalyticsTimelinePoint
import com.example.roaddamageapp.data.model.DamageBreakdownPoint
import com.example.roaddamageapp.data.model.SeverityTrendPoint
import com.example.roaddamageapp.data.model.ExportRequest
import com.example.roaddamageapp.data.model.ReportRequest
import com.example.roaddamageapp.data.model.ReportResponse
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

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

    /** Fetch the current user's own complaints from the server (used to re-populate local DB). */
    @GET("complaints")
    suspend fun listMyComplaints(): List<CitizenComplaintListItem>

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

    /** Get signed URLs for the AI-annotated videos produced after analysis. */
    @GET("surveys/{surveyId}/analyzed-video-urls")
    suspend fun getSurveyAnalyzedVideoUrls(@Path("surveyId") surveyId: String): SurveyVideoUrlsResponse

    /** Get GPS-tagged damage detections for an approved survey. */
    @GET("surveys/{surveyId}/detections")
    suspend fun getSurveyDetections(@Path("surveyId") surveyId: String): SurveyDetectionsResponse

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

    @GET("admin/surveys/{id}/gps-track")
    suspend fun adminGetSurveyGpsTrack(@Path("id") id: String): AdminGpsTrackResponse

    /** All GPS-tagged detections from every survey with proximity-based severity. */
    @GET("admin/detections")
    suspend fun adminGetAllDetections(): AdminDetectionsResponse

    /** Re-trigger AI detection on a survey whose videos are already on the server. */
    @POST("admin/surveys/{id}/run-detection")
    suspend fun adminRunSurveyDetection(@Path("id") id: String): GenericMessageResponse

    /** Re-trigger AI detection on a complaint whose photo is already on the server. */
    @POST("admin/complaints/{id}/run-detection")
    suspend fun adminRunComplaintDetection(@Path("id") id: String): GenericMessageResponse

    @PATCH("admin/surveys/{id}/status")
    suspend fun adminUpdateSurveyStatus(
        @Path("id") id: String,
        @Body req: UpdateComplaintStatusRequest
    ): GenericMessageResponse

    @POST("admin/alerts/warn")
    suspend fun adminIssueWarn(@Body req: IssueWarnRequest): GenericMessageResponse

    @POST("admin/alerts/warn/preview")
    suspend fun adminPreviewWarnMessage(@Body req: WarnPreviewRequest): GenericMessageResponse

    // ── Survey upload ─────────────────────────────────────────────────────────

    @GET("surveys/{id}")
    suspend fun getSurvey(@Path("id") id: String): SurveyDetailResponse

    @DELETE("surveys/{id}")
    suspend fun deleteSurvey(@Path("id") id: String): GenericMessageResponse

    /** Fetch the current user's own surveys from the server (used to re-populate local DB). */
    @GET("surveys")
    suspend fun listMySurveys(): List<CitizenSurveyListItem>

    /** GPS track for a survey — citizen-accessible, ownership-checked on server. */
    @GET("surveys/{id}/gps-track")
    suspend fun getSurveyGpsTrack(@Path("id") id: String): AdminGpsTrackResponse

    /** Create a new survey record on the server (call once when course is created). */
    @POST("surveys")
    suspend fun createSurvey(@Body req: SurveyCreateRequest): SurveyCreateResponse

    /** Upload one recorded video chunk + companion GPS JSON linked to a server survey. */
    @Multipart
    @POST("surveys/{surveyId}/chunks")
    suspend fun uploadChunkToSurvey(
        @Path("surveyId") surveyId: String,
        @Part video: MultipartBody.Part,
        @Part gps: MultipartBody.Part?,
        @Part("time_of_day") timeOfDay: RequestBody,
        @Part("recorded_at") recordedAt: RequestBody,
        @Part("duration_seconds") durationSeconds: RequestBody
    ): ChunkUploadResponse

    /**
     * Call after all chunks have been uploaded to trigger AI damage detection.
     * Sets survey status to IN_REVIEW on the server.
     */
    @POST("surveys/{surveyId}/finalize")
    suspend fun finalizeSurvey(@Path("surveyId") surveyId: String): GenericMessageResponse

    /** Legacy chunk upload — kept for backward compat, does NOT create a DB record. */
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

    // ── Analytics & Reports ───────────────────────────────────────────────────

    @GET("admin/analytics/timeline")
    suspend fun adminGetAnalyticsTimeline(
        @Query("from_ms") fromMs: Long,
        @Query("to_ms") toMs: Long,
        @Query("granularity") granularity: String
    ): List<AnalyticsTimelinePoint>

    @GET("admin/analytics/damage-breakdown")
    suspend fun adminGetDamageBreakdown(
        @Query("from_ms") fromMs: Long,
        @Query("to_ms") toMs: Long,
        @Query("granularity") granularity: String
    ): List<DamageBreakdownPoint>

    @GET("admin/analytics/severity-trend")
    suspend fun adminGetSeverityTrend(
        @Query("from_ms") fromMs: Long,
        @Query("to_ms") toMs: Long,
        @Query("granularity") granularity: String
    ): List<SeverityTrendPoint>

    @POST("admin/reports/generate")
    suspend fun adminGenerateReport(@Body req: ReportRequest): ReportResponse

    @Streaming
    @POST("admin/reports/export")
    suspend fun adminExportReport(@Body req: ExportRequest): ResponseBody

    @GET("citizen/alerts")
    suspend fun getCitizenAlerts(): List<AlertResponse>

    @POST("citizen/alerts/{id}/read")
    suspend fun markAlertRead(@Path("id") id: String): GenericMessageResponse
}
