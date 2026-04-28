package com.example.roaddamageapp.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.roaddamageapp.data.model.AdminComplaintResponse
import com.example.roaddamageapp.data.model.AdminDetectionItem
import com.example.roaddamageapp.data.model.AdminGpsTrackResponse
import com.example.roaddamageapp.data.remote.ApiService
import com.example.roaddamageapp.data.location.LocationTracker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AdminMapViewModel @Inject constructor(
    private val apiService: ApiService,
    private val locationTracker: LocationTracker
) : ViewModel() {

    companion object {
        private const val CACHE_TTL_MS = 5 * 60 * 1000L
    }

    data class AdminMapState(
        val loading: Boolean = false,
        val complaints: List<AdminComplaintResponse> = emptyList(),
        val surveyTracks: List<AdminGpsTrackResponse> = emptyList(),
        val detections: List<AdminDetectionItem> = emptyList(),
        val error: String? = null,
        val lastLoadedAt: Long = 0L
    )

    private val _state = MutableStateFlow(AdminMapState())
    val state: StateFlow<AdminMapState> = _state.asStateFlow()

    private val _userLocation = MutableStateFlow<Pair<Double, Double>?>(null)
    val userLocation: StateFlow<Pair<Double, Double>?> = _userLocation.asStateFlow()

    private var pollingJob: Job? = null

    init {
        loadMapData()
        startLocationUpdates()
    }

    fun loadMapData(force: Boolean = false) {
        val s = _state.value
        if (!force && s.complaints.isNotEmpty() && System.currentTimeMillis() - s.lastLoadedAt < CACHE_TTL_MS) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching {
                val complaintsDeferred  = async { apiService.adminGetComplaints() }
                val surveysDeferred     = async { apiService.adminGetSurveys() }
                val detectionsDeferred  = async {
                    runCatching { apiService.adminGetAllDetections().detections }
                        .onFailure { e -> android.util.Log.e("AdminMap", "detections fetch failed: ${e.message}", e) }
                        .getOrDefault(emptyList())
                }

                val complaints = complaintsDeferred.await()
                val surveys    = surveysDeferred.await()
                val detections = detectionsDeferred.await()

                val tracks = surveys
                    .filter { it.hasVideo }
                    .map { survey ->
                        async {
                            runCatching { apiService.adminGetSurveyGpsTrack(survey.id) }.getOrNull()
                        }
                    }.awaitAll().filterNotNull()

                // Pass surveys along so we can check IN_REVIEW without a second network call
                Pair(Triple(complaints, tracks, detections), surveys)
            }.onSuccess { (mapData, surveys) ->
                val (complaints, tracks, detections) = mapData
                _state.update {
                    it.copy(
                        loading      = false,
                        complaints   = complaints,
                        surveyTracks = tracks,
                        detections   = detections,
                        lastLoadedAt = System.currentTimeMillis()
                    )
                }
                schedulePollingIfNeeded(surveys.any { it.status == "IN_REVIEW" })
            }.onFailure { e ->
                _state.update { it.copy(loading = false, error = e.message) }
            }
        }
    }

    /** Auto-refresh every 8 s while any survey is still being processed. */
    private fun schedulePollingIfNeeded(hasInReview: Boolean) {
        pollingJob?.cancel()
        if (hasInReview) {
            pollingJob = viewModelScope.launch {
                delay(8_000)
                loadMapData(force = true)
            }
        }
    }

    fun stopPolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    override fun onCleared() {
        super.onCleared()
        stopPolling()
    }

    private fun startLocationUpdates() {
        viewModelScope.launch {
            runCatching {
                locationTracker.locationUpdates(2_000L).collect { loc ->
                    _userLocation.value = loc.latitude to loc.longitude
                }
            }
        }
    }
}
