package com.example.roaddamageapp.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.roaddamageapp.data.model.AdminComplaintResponse
import com.example.roaddamageapp.data.model.AdminGpsTrackResponse
import com.example.roaddamageapp.data.remote.ApiService
import com.example.roaddamageapp.data.location.LocationTracker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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

    data class AdminMapState(
        val loading: Boolean = false,
        val complaints: List<AdminComplaintResponse> = emptyList(),
        val surveyTracks: List<AdminGpsTrackResponse> = emptyList(),
        val error: String? = null
    )

    private val _state = MutableStateFlow(AdminMapState())
    val state: StateFlow<AdminMapState> = _state.asStateFlow()

    private val _userLocation = MutableStateFlow<Pair<Double, Double>?>(null)
    val userLocation: StateFlow<Pair<Double, Double>?> = _userLocation.asStateFlow()

    init {
        loadMapData()
        startLocationUpdates()
    }

    fun loadMapData() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching {
                val complaintsDeferred = async { apiService.adminGetComplaints() }
                val surveysDeferred    = async { apiService.adminGetSurveys() }
                val complaints = complaintsDeferred.await()
                val surveys    = surveysDeferred.await()

                val tracks = surveys
                    .filter { it.hasVideo }
                    .map { survey ->
                        async {
                            runCatching { apiService.adminGetSurveyGpsTrack(survey.id) }.getOrNull()
                        }
                    }.awaitAll().filterNotNull()

                complaints to tracks
            }.onSuccess { (complaints, tracks) ->
                _state.update { it.copy(loading = false, complaints = complaints, surveyTracks = tracks) }
            }.onFailure { e ->
                _state.update { it.copy(loading = false, error = e.message) }
            }
        }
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
