package com.example.roaddamageapp.ui.citizen.survey

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import com.example.roaddamageapp.data.local.dao.SurveyDao
import com.example.roaddamageapp.data.local.dao.UploadQueueDao
import com.example.roaddamageapp.data.local.dao.VideoChunkDao
import com.example.roaddamageapp.data.local.entity.SurveyEntity
import com.example.roaddamageapp.data.model.SurveyCreateRequest
import com.example.roaddamageapp.data.remote.ApiService
import com.example.roaddamageapp.util.UserSession
import com.example.roaddamageapp.worker.UploadScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class SurveyViewModel @Inject constructor(
    private val courseDao: SurveyDao,
    private val videoChunkDao: VideoChunkDao,
    private val uploadQueueDao: UploadQueueDao,
    private val uploadScheduler: UploadScheduler,
    private val workManager: WorkManager,
    private val userSession: UserSession,
    private val apiService: ApiService
) : ViewModel() {

    data class CreateState(
        val saving: Boolean = false,
        val error: String? = null,
        val savedCourseId: Long? = null
    )

    val courses: StateFlow<List<SurveyEntity>> = courseDao.getSurveysByUser(userSession.userId)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        syncFromServer()
    }

    fun refresh() = syncFromServer()

    private fun syncFromServer() {
        viewModelScope.launch {
            runCatching {
                val list = apiService.listMySurveys()
                list.forEach { item ->
                    runCatching {
                        val detail = apiService.getSurvey(item.id)
                        if (courseDao.existsByServerId(item.id) == 0) {
                            courseDao.insert(
                                SurveyEntity(
                                    name            = detail.title,
                                    description     = detail.description ?: "",
                                    createdByUserId = userSession.userId,
                                    createdAt       = detail.submittedAt,
                                    status          = "COMPLETED",
                                    serverSurveyId  = detail.id,
                                    reviewStatus    = detail.status
                                )
                            )
                        } else {
                            courseDao.updateDetailByServerId(
                                serverId     = detail.id,
                                reviewStatus = detail.status
                            )
                        }
                    }
                }
            }
        }
    }

    /**
     * Maps each courseId to its upload status derived from chunk states:
     * null  → no chunks yet (nothing to show)
     * "UPLOADING" → at least one chunk is not yet uploaded
     * "UPLOADED"  → all chunks are uploaded
     */
    val courseUploadStatuses: StateFlow<Map<Long, String?>> =
        combine(courses, videoChunkDao.getAllChunks()) { courseList, allChunks ->
            val chunksByCourse = allChunks.groupBy { it.courseId }
            courseList.associate { course ->
                val chunks = chunksByCourse[course.id] ?: emptyList()
                course.id to when {
                    chunks.isEmpty() && course.serverSurveyId != null -> "UPLOADED"
                    chunks.isEmpty() -> null
                    chunks.all { it.uploadStatus == "UPLOADED" } -> "UPLOADED"
                    else -> "UPLOADING"
                }
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    fun getChunksForCourse(courseId: Long) = videoChunkDao.getChunksForCourse(courseId)

    private val _serverVideoUrls = MutableStateFlow<Map<Long, List<String>>>(emptyMap())
    val serverVideoUrls: StateFlow<Map<Long, List<String>>> = _serverVideoUrls.asStateFlow()

    fun fetchServerVideoUrls(courseId: Long, serverSurveyId: String) {
        if (_serverVideoUrls.value.containsKey(courseId)) return
        viewModelScope.launch {
            runCatching {
                val response = apiService.getSurveyVideoUrls(serverSurveyId)
                _serverVideoUrls.update { it + (courseId to response.urls) }
            }
        }
    }

    private val _createState = MutableStateFlow(CreateState())
    val createState: StateFlow<CreateState> = _createState.asStateFlow()

    fun createCourse(name: String, description: String) {
        if (name.isBlank()) {
            _createState.update { it.copy(error = "Course name cannot be empty") }
            return
        }
        viewModelScope.launch {
            _createState.update { it.copy(saving = true, error = null) }
            runCatching {
                // 1. Insert locally so recording can begin regardless of connectivity
                val localId = courseDao.insert(
                    SurveyEntity(
                        name = name.trim(),
                        description = description.trim(),
                        createdByUserId = userSession.userId
                    )
                )
                // 2. Register survey on server — best effort; worker will retry if this fails
                runCatching {
                    val resp = apiService.createSurvey(
                        SurveyCreateRequest(
                            title = name.trim(),
                            description = description.trim().takeIf { it.isNotEmpty() }
                        )
                    )
                    courseDao.updateServerSurveyId(localId, resp.id)
                }
                localId
            }.onSuccess { id ->
                _createState.update { it.copy(saving = false, savedCourseId = id) }
            }.onFailure { e ->
                _createState.update { it.copy(saving = false, error = e.message ?: "Failed to create course") }
            }
        }
    }

    fun clearError() = _createState.update { it.copy(error = null) }
    fun onNavigated() = _createState.update { it.copy(savedCourseId = null) }

    // ── Delete error ────────────────────────────────────────────────────────
    private val _deleteError = MutableStateFlow<String?>(null)
    val deleteError: StateFlow<String?> = _deleteError.asStateFlow()
    fun clearDeleteError() = _deleteError.update { null }

    /** Call server DELETE first; only remove locally if server confirms (or 404). */
    private suspend fun serverDeleteSurvey(course: SurveyEntity): Boolean {
        val serverId = course.serverSurveyId ?: return true  // never uploaded — safe to remove locally
        val result = runCatching { apiService.deleteSurvey(serverId) }
        if (result.isFailure) {
            val e = result.exceptionOrNull()
            if (e is HttpException && e.code() == 404) return true  // already gone
            _deleteError.update { "Could not delete \"${course.name}\": ${e?.message}" }
            return false
        }
        return true
    }

    // ── Selection / Delete ──────────────────────────────────────────────────

    private val _selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedIds: StateFlow<Set<Long>> = _selectedIds.asStateFlow()

    fun toggleSelection(id: Long) = _selectedIds.update { current ->
        if (id in current) current - id else current + id
    }

    fun selectAll(ids: List<Long>) = _selectedIds.update { ids.toSet() }

    fun clearSelection() = _selectedIds.update { emptySet() }

    fun deleteSurvey(course: SurveyEntity) {
        viewModelScope.launch {
            if (!serverDeleteSurvey(course)) return@launch
            cancelAndCleanCourse(course.id)
            courseDao.delete(course)
        }
    }

    /** Cancel any in-flight WorkManager jobs for all chunks of [courseId], delete local files,
     *  and remove upload queue entries. */
    private suspend fun cancelAndCleanCourse(courseId: Long) {
        videoChunkDao.getChunksForCourse(courseId).first().forEach { chunk ->
            // Cancel the WorkManager job if one is queued/running
            val queueEntry = uploadQueueDao.findByItem("CHUNK", chunk.id)
            queueEntry?.workRequestId?.let { uuid ->
                runCatching { workManager.cancelWorkById(UUID.fromString(uuid)) }
            }
            if (queueEntry != null) uploadQueueDao.delete(queueEntry)
            // Delete local files
            java.io.File(chunk.localFilePath).delete()
            java.io.File(chunk.gpsFilePath).delete()
        }
    }

    private var reviewSyncJob: Job? = null

    /**
     * Start polling the server for AI review results.
     * Keeps re-syncing every 8 s while any survey is IN_REVIEW; stops once all reach a final state.
     * Safe to call multiple times — only one poll loop runs at a time.
     */
    fun startSyncPolling() {
        if (reviewSyncJob?.isActive == true) return
        reviewSyncJob = viewModelScope.launch {
            while (true) {
                val pending = courses.value
                    .filter { it.serverSurveyId != null && it.reviewStatus !in listOf("APPROVED", "REJECTED") }
                if (pending.isEmpty()) break
                pending.forEach { course ->
                    val surveyId = course.serverSurveyId ?: return@forEach
                    runCatching {
                        val remote = apiService.getSurvey(surveyId)
                        if (remote.status != course.reviewStatus) {
                            courseDao.updateReviewStatus(surveyId, remote.status)
                        }
                    }
                }
                delay(8_000)
            }
        }
    }


    fun stopSyncPolling() {
        reviewSyncJob?.cancel()
        reviewSyncJob = null
    }

    /** One-shot sync — still available for callers that don't need the loop. */
    fun syncReviewStatuses() {
        viewModelScope.launch {
            courses.value
                .filter { it.serverSurveyId != null && it.reviewStatus !in listOf("APPROVED", "REJECTED") }
                .forEach { course ->
                    runCatching {
                        val remote = apiService.getSurvey(course.serverSurveyId!!)
                        if (remote.status != course.reviewStatus) {
                            courseDao.updateReviewStatus(course.serverSurveyId, remote.status)
                        }
                    }
                }
        }
    }

    fun completeCourse(courseId: Long) {
        viewModelScope.launch {
            courseDao.updateStatus(courseId, "COMPLETED")
            // Re-schedule any chunks that failed or had no network during recording
            videoChunkDao.getChunksForCourse(courseId).first()
                .filter { it.uploadStatus in listOf("PENDING", "FAILED") }
                .forEach { chunk -> uploadScheduler.scheduleChunkUpload(chunk.id) }
        }
    }

    /** Delete the survey silently if the user backs out before recording any video.
     *  Suspend so the caller can await full completion (including server DELETE) before navigating. */
    suspend fun deleteIfEmpty(courseId: Long) {
        val chunks = videoChunkDao.getChunksForCourse(courseId).first()
        if (chunks.isEmpty()) {
            val course = courseDao.getById(courseId) ?: return
            cancelAndCleanCourse(courseId)
            courseDao.delete(course)
            course.serverSurveyId?.let { serverId ->
                runCatching { apiService.deleteSurvey(serverId) }
            }
        }
    }

    fun updateSurvey(course: SurveyEntity, newName: String, newDescription: String) {
        viewModelScope.launch {
            courseDao.update(course.copy(name = newName.trim(), description = newDescription.trim()))
        }
    }

    fun deleteSelected() {
        viewModelScope.launch {
            val ids = _selectedIds.value.toList()
            if (ids.isEmpty()) return@launch
            val toDeleteLocally = mutableListOf<Long>()
            ids.forEach { courseId ->
                val course = courseDao.getById(courseId) ?: return@forEach
                if (serverDeleteSurvey(course)) {
                    cancelAndCleanCourse(courseId)
                    toDeleteLocally.add(courseId)
                }
            }
            if (toDeleteLocally.isNotEmpty()) courseDao.deleteByIds(toDeleteLocally)
            _selectedIds.update { emptySet() }
        }
    }
}
