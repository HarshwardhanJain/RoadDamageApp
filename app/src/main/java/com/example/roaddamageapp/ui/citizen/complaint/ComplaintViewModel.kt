package com.example.roaddamageapp.ui.citizen.complaint

import android.content.Context
import android.location.LocationManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.roaddamageapp.data.local.dao.ComplaintDao
import com.example.roaddamageapp.data.local.entity.ComplaintEntity
import com.example.roaddamageapp.data.location.LocationTracker
import com.example.roaddamageapp.data.remote.ApiService
import com.example.roaddamageapp.util.UserSession
import com.example.roaddamageapp.worker.UploadScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import retrofit2.HttpException
import javax.inject.Inject

@HiltViewModel
class ComplaintViewModel @Inject constructor(
    private val complaintDao: ComplaintDao,
    private val uploadScheduler: UploadScheduler,
    private val locationTracker: LocationTracker,
    private val userSession: UserSession,
    private val apiService: ApiService,
    @param:ApplicationContext private val appContext: Context
) : ViewModel() {

    data class UiState(
        val latitude: Double? = null,
        val longitude: Double? = null,
        val locationLoading: Boolean = true,
        val showGpsPrompt: Boolean = false,
        val damageType: String = "Longitudinal Crack",
        val title: String = "",
        val description: String = "",
        val photoPath: String? = null,
        val saving: Boolean = false,
        val submitted: Boolean = false,
        val error: String? = null
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    val complaints: StateFlow<List<ComplaintEntity>> = complaintDao
        .getComplaintsByUserId(userSession.userId)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        syncFromServer()
    }

    fun refresh() = syncFromServer()

    private fun syncFromServer() {
        viewModelScope.launch {
            runCatching {
                val list = apiService.listMyComplaints()
                list.forEach { item ->
                    runCatching {
                        val detail = apiService.getComplaint(item.id)
                        if (complaintDao.existsByServerId(item.id) == 0) {
                            complaintDao.insert(
                                ComplaintEntity(
                                    userId            = userSession.userId,
                                    title             = detail.title,
                                    description       = detail.description ?: "",
                                    damageType        = detail.damageType,
                                    latitude          = detail.latitude,
                                    longitude         = detail.longitude,
                                    createdAt         = detail.submittedAt,
                                    uploadStatus      = "SUBMITTED",
                                    serverComplaintId = detail.id,
                                    reviewStatus      = detail.status
                                )
                            )
                        } else {
                            complaintDao.updateDetailByServerId(
                                serverId     = detail.id,
                                damageType   = detail.damageType,
                                latitude     = detail.latitude,
                                longitude    = detail.longitude,
                                reviewStatus = detail.status
                            )
                        }
                    }
                }
            }
        }
    }

    private val _serverMediaUrls = MutableStateFlow<Map<String, String?>>(emptyMap())
    val serverMediaUrls: StateFlow<Map<String, String?>> = _serverMediaUrls.asStateFlow()

    fun fetchServerMediaUrl(serverComplaintId: String) {
        if (_serverMediaUrls.value.containsKey(serverComplaintId)) return
        viewModelScope.launch {
            runCatching {
                val detail = apiService.getComplaint(serverComplaintId)
                _serverMediaUrls.update { it + (serverComplaintId to detail.mediaUrl) }
            }
        }
    }

    private var fetchJob: Job? = null

    fun fetchLocation() {
        // Already have a fix — nothing to do
        if (_uiState.value.latitude != null) return

        val lm = appContext.getSystemService(LocationManager::class.java)
        if (lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == false) {
            // GPS is off — show prompt immediately, leave button disabled
            _uiState.update { it.copy(locationLoading = false, showGpsPrompt = true) }
            return
        }

        // GPS is on — cancel any prior attempt and start fresh
        fetchJob?.cancel()
        _uiState.update { it.copy(locationLoading = true, showGpsPrompt = false) }
        fetchJob = viewModelScope.launch {
            runCatching {
                withTimeout(30_000L) {
                    locationTracker.locationUpdates(1_000L).collect { location ->
                        _uiState.update {
                            it.copy(
                                latitude = location.latitude,
                                longitude = location.longitude,
                                locationLoading = false
                            )
                        }
                        return@collect // take only first fix
                    }
                }
            }.onFailure {
                // 30s elapsed with no fix — stop spinner but keep button disabled
                _uiState.update { it.copy(locationLoading = false) }
            }
        }
    }

    fun setDamageType(type: String) = _uiState.update { it.copy(damageType = type) }
    fun setTitle(value: String)      = _uiState.update { it.copy(title = value, error = null) }
    fun setDescription(value: String)= _uiState.update { it.copy(description = value) }
    fun setPhotoPath(path: String?)  = _uiState.update { it.copy(photoPath = path) }
    fun clearError()                 = _uiState.update { it.copy(error = null) }
    fun dismissGpsPrompt()           = _uiState.update { it.copy(showGpsPrompt = false) }
    fun onNavigated()                = _uiState.update { it.copy(submitted = false) }

    private var reviewSyncJob: Job? = null

    fun startSyncPolling() {
        if (reviewSyncJob?.isActive == true) return
        reviewSyncJob = viewModelScope.launch {
            while (true) {
                val pending = complaints.value
                    .filter { it.uploadStatus == "SUBMITTED" && it.serverComplaintId != null &&
                               it.reviewStatus !in listOf("APPROVED", "REJECTED") }
                if (pending.isEmpty()) break
                pending.forEach { complaint ->
                    runCatching {
                        val remote = apiService.getComplaint(complaint.serverComplaintId!!)
                        if (remote.status != complaint.reviewStatus) {
                            complaintDao.updateReviewStatus(complaint.serverComplaintId, remote.status)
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

    /** One-shot sync — kept for callers that don't need the loop. */
    fun syncReviewStatuses() {
        viewModelScope.launch {
            complaints.value
                .filter { it.uploadStatus == "SUBMITTED" && it.serverComplaintId != null &&
                           it.reviewStatus !in listOf("APPROVED", "REJECTED") }
                .forEach { complaint ->
                    runCatching {
                        val remote = apiService.getComplaint(complaint.serverComplaintId!!)
                        if (remote.status != complaint.reviewStatus) {
                            complaintDao.updateReviewStatus(complaint.serverComplaintId, remote.status)
                        }
                    }
                }
        }
    }

    fun retryUpload(complaint: ComplaintEntity) {
        viewModelScope.launch {
            complaintDao.update(complaint.copy(uploadStatus = "PENDING", retryCount = 0))
            uploadScheduler.scheduleComplaintUpload(complaint.id)
        }
    }

    fun deleteComplaint(complaint: ComplaintEntity) {
        viewModelScope.launch {
            val serverId = complaint.serverComplaintId
            if (serverId != null) {
                val result = runCatching { apiService.deleteComplaint(serverId) }
                if (result.isFailure) {
                    val e = result.exceptionOrNull()
                    // 404 = already gone from server — safe to clean up locally
                    val alreadyGone = e is HttpException && e.code() == 404
                    if (!alreadyGone) {
                        _uiState.update { it.copy(error = "Could not delete: ${e?.message}") }
                        return@launch
                    }
                }
            }
            complaint.localMediaPath?.let { java.io.File(it).delete() }
            complaintDao.delete(complaint)
        }
    }

    fun updateComplaint(
        complaint: ComplaintEntity,
        newTitle: String,
        newDescription: String,
        newDamageType: String,
        newPhotoPath: String?
    ) {
        viewModelScope.launch {
            val updated = complaint.copy(
                title          = newTitle.trim(),
                description    = newDescription.trim(),
                damageType     = newDamageType,
                localMediaPath = newPhotoPath ?: complaint.localMediaPath,
                uploadStatus   = if (complaint.uploadStatus == "SUBMITTED") "SUBMITTED" else "PENDING"
            )
            complaintDao.update(updated)

            if (complaint.uploadStatus == "SUBMITTED" && complaint.serverComplaintId != null) {
                // Complaint is already on the server — PATCH it with the updated fields
                runCatching {
                    val text = "text/plain".toMediaType()
                    val photoPart: MultipartBody.Part? = newPhotoPath
                        ?.takeIf { it != complaint.localMediaPath }
                        ?.let { path ->
                            val file = File(path)
                            if (file.exists()) MultipartBody.Part.createFormData(
                                "photo", file.name,
                                file.asRequestBody("image/jpeg".toMediaType())
                            ) else null
                        }
                    apiService.updateComplaint(
                        id          = complaint.serverComplaintId,
                        title       = newTitle.trim().toRequestBody(text),
                        description = newDescription.trim().toRequestBody(text),
                        damageType  = newDamageType.toRequestBody(text),
                        photo       = photoPart
                    )
                }
            } else if (complaint.uploadStatus != "SUBMITTED") {
                // Not yet uploaded — schedule a fresh upload
                runCatching { uploadScheduler.scheduleComplaintUpload(complaint.id) }
            }
        }
    }

    fun submit() {
        val s = _uiState.value
        if (s.title.isBlank()) {
            _uiState.update { it.copy(error = "Title is required") }
            return
        }
        if (s.photoPath == null) {
            _uiState.update { it.copy(error = "Photo is required") }
            return
        }
        val lat = s.latitude ?: run {
            _uiState.update { it.copy(error = "Waiting for GPS location…") }
            return
        }
        val lng = s.longitude!!

        viewModelScope.launch {
            _uiState.update { it.copy(saving = true, error = null) }
            runCatching {
                val id = complaintDao.insert(
                    ComplaintEntity(
                        userId        = userSession.userId,
                        title         = s.title.trim(),
                        description   = s.description.trim(),
                        damageType    = s.damageType,
                        latitude      = lat,
                        longitude     = lng,
                        localMediaPath= s.photoPath,
                        mediaType     = "PHOTO"
                    )
                )
                uploadScheduler.scheduleComplaintUpload(id)
            }.onSuccess {
                _uiState.update { it.copy(saving = false, submitted = true) }
            }.onFailure { e ->
                _uiState.update { it.copy(saving = false, error = e.message ?: "Failed to save") }
            }
        }
    }
}
