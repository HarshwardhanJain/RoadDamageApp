package com.example.roaddamageapp.ui.admin

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.roaddamageapp.data.model.AdminSubmissionItem
import com.example.roaddamageapp.data.model.AdminUserResponse
import com.example.roaddamageapp.data.model.BanUserRequest
import com.example.roaddamageapp.data.model.ComplaintDetailResponse
import com.example.roaddamageapp.data.model.SubmissionType
import com.example.roaddamageapp.data.model.IssueWarnRequest
import com.example.roaddamageapp.data.model.WarnPreviewRequest
import com.example.roaddamageapp.data.model.WarnUserRequest
import com.example.roaddamageapp.data.remote.ApiService
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

@HiltViewModel
class AdminViewModel @Inject constructor(
    private val apiService: ApiService,
    @param:ApplicationContext private val context: Context
) : ViewModel() {

    private val gson = Gson()
    private val cacheFile = File(context.filesDir, "admin_submissions_cache.json")

    companion object {
        private const val CACHE_TTL_MS = 5 * 60 * 1000L // 5 minutes
    }

    // ── Submissions (complaints + surveys unified) ────────────────────────────

    data class SubmissionsState(
        val loading: Boolean = false,
        val items: List<AdminSubmissionItem> = emptyList(),
        val error: String? = null,
        val searchQuery: String = "",
        val sortOrder: String = "newest",       // "newest" | "oldest" | "complaints" | "surveys"
        val typeFilter: String? = null,          // null=ALL | "COMPLAINT" | "SURVEY"
        val statusFilter: String? = null,        // null=ALL | "OPEN" | "IN_REVIEW" | "RESOLVED" | "REJECTED"
        val lastLoadedAt: Long = 0L
    )

    private val _submissionsState = MutableStateFlow(SubmissionsState())
    val submissionsState: StateFlow<SubmissionsState> = _submissionsState.asStateFlow()

    private var pollingJob: Job? = null

    val filteredSubmissions get() = _submissionsState.value.let { s ->
        var list = s.items

        // Search: title OR email
        if (s.searchQuery.isNotBlank()) {
            val q = s.searchQuery.trim().lowercase()
            list = list.filter {
                it.title.lowercase().contains(q) || it.submittedBy.lowercase().contains(q)
            }
        }

        // Type filter
        if (s.typeFilter != null) {
            val t = SubmissionType.valueOf(s.typeFilter)
            list = list.filter { it.type == t }
        }

        // Status filter (only applies to COMPLAINT type items)
        if (s.statusFilter != null) {
            list = list.filter { it.status == s.statusFilter }
        }

        // Sort
        list = when (s.sortOrder) {
            "oldest"     -> list.sortedBy { it.submittedAt }
            "complaints" -> list.sortedWith(compareBy({ if (it.type == SubmissionType.COMPLAINT) 0 else 1 }, { -it.submittedAt }))
            "surveys"    -> list.sortedWith(compareBy({ if (it.type == SubmissionType.SURVEY) 0 else 1 }, { -it.submittedAt }))
            else         -> list.sortedByDescending { it.submittedAt }   // "newest"
        }

        list
    }

    fun loadSubmissions(force: Boolean = false) {
        val state = _submissionsState.value
        if (!force && state.items.isNotEmpty() && System.currentTimeMillis() - state.lastLoadedAt < CACHE_TTL_MS) return
        viewModelScope.launch {
            _submissionsState.update { it.copy(loading = true, error = null) }
            val complaintsDeferred = async { runCatching { apiService.adminGetComplaints() } }
            val surveysDeferred    = async { runCatching { apiService.adminGetSurveys() } }

            val complaintsResult = complaintsDeferred.await()
            val surveysResult    = surveysDeferred.await()

            if (complaintsResult.isFailure && surveysResult.isFailure) {
                // Fall back to disk cache if available
                val cached = readCache()
                if (cached != null) {
                    _submissionsState.update {
                        it.copy(loading = false, items = cached, error = "Offline — showing cached data")
                    }
                } else {
                    _submissionsState.update {
                        it.copy(loading = false, error = complaintsResult.exceptionOrNull()?.message)
                    }
                }
                return@launch
            }

            val complaintItems = complaintsResult.getOrElse { emptyList() }.map { c ->
                AdminSubmissionItem(
                    id          = c.id,
                    type        = SubmissionType.COMPLAINT,
                    title       = c.title,
                    submittedBy = c.submittedBy,
                    submittedAt = c.submittedAt,
                    status      = c.status,
                    damageType  = c.damageType,
                    hasPhoto    = c.hasPhoto,
                    mediaUrl    = c.mediaUrl,
                    latitude    = c.latitude,
                    longitude   = c.longitude,
                    detection   = c.detection
                )
            }

            val surveyItems = surveysResult.getOrElse { emptyList() }.map { s ->
                AdminSubmissionItem(
                    id          = s.id,
                    type        = SubmissionType.SURVEY,
                    title       = s.title,
                    submittedBy = s.submittedBy,
                    submittedAt = s.submittedAt,
                    status      = s.status,
                    description = s.description,
                    hasVideo    = s.hasVideo,
                    detection   = s.detection
                )
            }

            val merged = (complaintItems + surveyItems).sortedByDescending { it.submittedAt }
            writeCache(merged)
            _submissionsState.update { it.copy(loading = false, items = merged, lastLoadedAt = System.currentTimeMillis()) }
            schedulePollingIfNeeded(merged)
        }
    }

    private fun schedulePollingIfNeeded(items: List<AdminSubmissionItem>) {
        pollingJob?.cancel()
        if (items.any { it.status == "IN_REVIEW" }) {
            pollingJob = viewModelScope.launch {
                delay(8_000)
                loadSubmissions()
            }
        }
    }

    fun stopPolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    private fun writeCache(items: List<AdminSubmissionItem>) {
        runCatching { cacheFile.writeText(gson.toJson(items)) }
    }

    private fun readCache(): List<AdminSubmissionItem>? = runCatching {
        if (!cacheFile.exists()) return null
        val type = object : TypeToken<List<AdminSubmissionItem>>() {}.type
        gson.fromJson<List<AdminSubmissionItem>>(cacheFile.readText(), type)
    }.getOrNull()

    fun setSubmissionsSearch(q: String)     = _submissionsState.update { it.copy(searchQuery = q) }
    fun setSubmissionsSort(order: String)   = _submissionsState.update { it.copy(sortOrder = order) }
    fun setTypeFilter(type: String?)        = _submissionsState.update { it.copy(typeFilter = if (it.typeFilter == type) null else type) }
    fun setStatusFilter(status: String?)    = _submissionsState.update { it.copy(statusFilter = if (it.statusFilter == status) null else status) }

    fun finalizeSurvey(surveyId: String) {
        viewModelScope.launch {
            runCatching { apiService.finalizeSurvey(surveyId) }
                .onSuccess { loadSubmissions() }
                .onFailure { e -> _submissionsState.update { it.copy(error = e.message) } }
        }
    }

    // ── Survey videos ─────────────────────────────────────────────────────────

    data class SurveyVideosState(
        val loading: Boolean = false,
        val urls: List<String> = emptyList(),
        val error: String? = null
    )

    private val _surveyVideosState = MutableStateFlow(SurveyVideosState())
    val surveyVideosState: StateFlow<SurveyVideosState> = _surveyVideosState.asStateFlow()

    fun loadSurveyVideos(surveyId: String) {
        viewModelScope.launch {
            _surveyVideosState.update { it.copy(loading = true, error = null) }
            runCatching { apiService.getSurveyVideoUrls(surveyId) }
                .onSuccess { resp -> _surveyVideosState.update { it.copy(loading = false, urls = resp.urls) } }
                .onFailure { e -> _surveyVideosState.update { it.copy(loading = false, error = e.message) } }
        }
    }

    fun clearSurveyVideos() = _surveyVideosState.update { SurveyVideosState() }

    // ── AI-analyzed videos ────────────────────────────────────────────────────

    private val _surveyAnalyzedVideosState = MutableStateFlow(SurveyVideosState())
    val surveyAnalyzedVideosState: StateFlow<SurveyVideosState> = _surveyAnalyzedVideosState.asStateFlow()

    fun loadSurveyAnalyzedVideos(surveyId: String) {
        viewModelScope.launch {
            _surveyAnalyzedVideosState.update { it.copy(loading = true, error = null) }
            runCatching { apiService.getSurveyAnalyzedVideoUrls(surveyId) }
                .onSuccess { resp -> _surveyAnalyzedVideosState.update { it.copy(loading = false, urls = resp.urls) } }
                .onFailure { e  -> _surveyAnalyzedVideosState.update { it.copy(loading = false, error = e.message) } }
        }
    }

    fun clearSurveyAnalyzedVideos() = _surveyAnalyzedVideosState.update { SurveyVideosState() }

    // ── Re-run detection ──────────────────────────────────────────────────────

    data class ReRunState(
        val loading: Boolean = false,
        val success: Boolean = false,
        val error: String? = null
    )

    private val _reRunState = MutableStateFlow(ReRunState())
    val reRunState: StateFlow<ReRunState> = _reRunState.asStateFlow()

    fun reRunSurveyDetection(surveyId: String) {
        viewModelScope.launch {
            _reRunState.update { it.copy(loading = true, error = null, success = false) }
            runCatching { apiService.adminRunSurveyDetection(surveyId) }
                .onSuccess {
                    _reRunState.update { it.copy(loading = false, success = true) }
                    loadSubmissions()
                }
                .onFailure { e -> _reRunState.update { it.copy(loading = false, error = e.message) } }
        }
    }

    fun reRunComplaintDetection(complaintId: String) {
        viewModelScope.launch {
            _reRunState.update { it.copy(loading = true, error = null, success = false) }
            runCatching { apiService.adminRunComplaintDetection(complaintId) }
                .onSuccess {
                    _reRunState.update { it.copy(loading = false, success = true) }
                    loadSubmissions()
                }
                .onFailure { e -> _reRunState.update { it.copy(loading = false, error = e.message) } }
        }
    }

    fun clearReRunState() = _reRunState.update { ReRunState() }

    // ── Issue warning ─────────────────────────────────────────────────────────

    data class WarnState(
        val loading: Boolean = false,
        val success: Boolean = false,
        val error: String? = null
    )

    private val _warnState = MutableStateFlow(WarnState())
    val warnState: StateFlow<WarnState> = _warnState.asStateFlow()

    fun issueWarn(sourceType: String, sourceId: String, message: String) {
        viewModelScope.launch {
            _warnState.update { it.copy(loading = true, error = null, success = false) }
            runCatching { apiService.adminIssueWarn(IssueWarnRequest(sourceType, sourceId, message)) }
                .onSuccess {
                    _warnState.update { it.copy(loading = false, success = true) }
                    loadUsers(force = true)
                }
                .onFailure { e -> _warnState.update { it.copy(loading = false, error = e.message) } }
        }
    }

    fun clearWarnState() = _warnState.update { WarnState() }

    // ── Warn message preview (Groq) ───────────────────────────────────────────

    data class WarnPreviewState(
        val loading: Boolean = false,
        val message: String  = "",
        val error: String?   = null
    )

    private val _warnPreviewState = MutableStateFlow(WarnPreviewState())
    val warnPreviewState: StateFlow<WarnPreviewState> = _warnPreviewState.asStateFlow()

    fun generateWarnMessage(sourceType: String, sourceId: String) {
        viewModelScope.launch {
            _warnPreviewState.update { it.copy(loading = true, error = null) }
            runCatching { apiService.adminPreviewWarnMessage(WarnPreviewRequest(sourceType, sourceId)) }
                .onSuccess { r -> _warnPreviewState.update { it.copy(loading = false, message = r.message) } }
                .onFailure { e -> _warnPreviewState.update { it.copy(loading = false, error = e.message) } }
        }
    }

    fun clearWarnPreview() = _warnPreviewState.update { WarnPreviewState() }

    // ── Complaint detail (for photo loading in detail sheet) ──────────────────

    data class ComplaintDetailState(
        val loading: Boolean = false,
        val detail: ComplaintDetailResponse? = null,
        val error: String? = null
    )

    private val _complaintDetailState = MutableStateFlow(ComplaintDetailState())
    val complaintDetailState: StateFlow<ComplaintDetailState> = _complaintDetailState.asStateFlow()

    fun loadComplaintDetail(id: String) {
        viewModelScope.launch {
            _complaintDetailState.update { it.copy(loading = true, error = null) }
            runCatching { apiService.getComplaint(id) }
                .onSuccess { d -> _complaintDetailState.update { it.copy(loading = false, detail = d) } }
                .onFailure { e -> _complaintDetailState.update { it.copy(loading = false, error = e.message) } }
        }
    }

    fun clearComplaintDetail() = _complaintDetailState.update { ComplaintDetailState() }

    // ── Users ─────────────────────────────────────────────────────────────────

    data class UsersState(
        val loading: Boolean = false,
        val users: List<AdminUserResponse> = emptyList(),
        val error: String? = null,
        val actionSuccess: String? = null,
        val searchQuery: String = "",
        val lastLoadedAt: Long = 0L
    )

    private val _usersState = MutableStateFlow(UsersState())
    val usersState: StateFlow<UsersState> = _usersState.asStateFlow()

    val filteredUsers get() = _usersState.value.let { s ->
        if (s.searchQuery.isBlank()) s.users
        else {
            val q = s.searchQuery.trim().lowercase()
            s.users.filter {
                it.name.lowercase().contains(q) || it.email.lowercase().contains(q)
            }
        }
    }

    fun setUsersSearch(q: String) = _usersState.update { it.copy(searchQuery = q) }

    fun loadUsers(force: Boolean = false) {
        val state = _usersState.value
        if (!force && state.users.isNotEmpty() && System.currentTimeMillis() - state.lastLoadedAt < CACHE_TTL_MS) return
        viewModelScope.launch {
            _usersState.update { it.copy(loading = true, error = null) }
            runCatching { apiService.adminGetUsers() }
                .onSuccess { list -> _usersState.update { it.copy(loading = false, users = list, lastLoadedAt = System.currentTimeMillis()) } }
                .onFailure { e  -> _usersState.update { it.copy(loading = false, error = e.message) } }
        }
    }

    fun warnUser(id: String, reason: String) {
        viewModelScope.launch {
            runCatching { apiService.adminWarnUser(id, WarnUserRequest(reason)) }
                .onSuccess { _usersState.update { it.copy(actionSuccess = "Warning issued") }; loadUsers(force = true) }
                .onFailure { e -> _usersState.update { it.copy(error = e.message) } }
        }
    }

    fun banUser(id: String, reason: String, isPermanent: Boolean, banUntilMs: Long?) {
        viewModelScope.launch {
            runCatching { apiService.adminBanUser(id, BanUserRequest(reason, isPermanent, banUntilMs)) }
                .onSuccess { _usersState.update { it.copy(actionSuccess = "User banned") }; loadUsers() }
                .onFailure { e -> _usersState.update { it.copy(error = e.message) } }
        }
    }

    fun unbanUser(id: String) {
        viewModelScope.launch {
            runCatching { apiService.adminUnbanUser(id) }
                .onSuccess { _usersState.update { it.copy(actionSuccess = "User unbanned") }; loadUsers() }
                .onFailure { e -> _usersState.update { it.copy(error = e.message) } }
        }
    }

    fun makeAdmin(id: String) {
        viewModelScope.launch {
            runCatching { apiService.adminMakeAdmin(id) }
                .onSuccess { _usersState.update { it.copy(actionSuccess = "User promoted to admin") }; loadUsers() }
                .onFailure { e -> _usersState.update { it.copy(error = e.message) } }
        }
    }

    fun removeAdmin(id: String) {
        viewModelScope.launch {
            runCatching { apiService.adminRemoveAdmin(id) }
                .onSuccess { _usersState.update { it.copy(actionSuccess = "Admin role removed") }; loadUsers() }
                .onFailure { e -> _usersState.update { it.copy(error = e.message) } }
        }
    }

    fun clearActionSuccess() = _usersState.update { it.copy(actionSuccess = null) }
}
