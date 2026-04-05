package com.example.roaddamageapp.ui.course

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import com.example.roaddamageapp.data.local.dao.CourseDao
import com.example.roaddamageapp.data.local.dao.UploadQueueDao
import com.example.roaddamageapp.data.local.dao.VideoChunkDao
import com.example.roaddamageapp.data.local.entity.CourseEntity
import com.example.roaddamageapp.data.model.SurveyCreateRequest
import com.example.roaddamageapp.data.remote.ApiService
import com.example.roaddamageapp.util.UserSession
import com.example.roaddamageapp.worker.UploadScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class CourseViewModel @Inject constructor(
    private val courseDao: CourseDao,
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

    val courses: StateFlow<List<CourseEntity>> = courseDao.getCoursesByUser(userSession.userId)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun getChunksForCourse(courseId: Long) = videoChunkDao.getChunksForCourse(courseId)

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
                    CourseEntity(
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

    // ── Selection / Delete ──────────────────────────────────────────────────

    private val _selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedIds: StateFlow<Set<Long>> = _selectedIds.asStateFlow()

    fun toggleSelection(id: Long) = _selectedIds.update { current ->
        if (id in current) current - id else current + id
    }

    fun selectAll(ids: List<Long>) = _selectedIds.update { ids.toSet() }

    fun clearSelection() = _selectedIds.update { emptySet() }

    fun deleteCourse(course: CourseEntity) {
        viewModelScope.launch {
            cancelAndCleanCourse(course.id)
            courseDao.delete(course)
            course.serverSurveyId?.let { serverId ->
                runCatching { apiService.deleteSurvey(serverId) }
            }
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

    /** Sync AI result (APPROVED / REJECTED) for all uploaded surveys that haven't reached a final state. */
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

    fun updateCourse(course: CourseEntity, newName: String, newDescription: String) {
        viewModelScope.launch {
            courseDao.update(course.copy(name = newName.trim(), description = newDescription.trim()))
        }
    }

    fun deleteSelected() {
        viewModelScope.launch {
            val ids = _selectedIds.value.toList()
            if (ids.isNotEmpty()) {
                ids.forEach { courseId ->
                    val course = courseDao.getById(courseId)
                    cancelAndCleanCourse(courseId)
                    course?.serverSurveyId?.let { runCatching { apiService.deleteSurvey(it) } }
                }
                courseDao.deleteByIds(ids)
                _selectedIds.update { emptySet() }
            }
        }
    }
}
