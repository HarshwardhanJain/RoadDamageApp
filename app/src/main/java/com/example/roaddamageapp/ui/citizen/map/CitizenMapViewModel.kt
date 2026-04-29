package com.example.roaddamageapp.ui.citizen.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.roaddamageapp.data.local.dao.ComplaintDao
import com.example.roaddamageapp.data.local.dao.SurveyDao
import com.example.roaddamageapp.data.local.dao.GpsPointDao
import com.example.roaddamageapp.data.local.entity.GpsPointEntity
import com.example.roaddamageapp.data.location.LocationTracker
import com.example.roaddamageapp.data.model.SurveyDetectionItem
import com.example.roaddamageapp.data.remote.ApiService
import com.example.roaddamageapp.util.UserSession
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CitizenMapViewModel @Inject constructor(
    private val apiService: ApiService,
    private val complaintDao: ComplaintDao,
    private val courseDao: SurveyDao,
    private val gpsPointDao: GpsPointDao,
    private val locationTracker: LocationTracker,
    private val userSession: UserSession
) : ViewModel() {

    data class SurveyTrack(
        val courseId: Long,
        val courseName: String,
        val points: List<GpsPointEntity>
    )

    private val _severityFilter = MutableStateFlow<String?>(null)

    val complaints = complaintDao.getComplaintsByUserId(userSession.userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Fully reactive: re-emits whenever courses are added/removed OR GPS points change for any course
    val surveyTracks: StateFlow<List<SurveyTrack>> =
        courseDao.getSurveysByUser(userSession.userId)
            .flatMapLatest { courses ->
                if (courses.isEmpty()) flowOf(emptyList())
                else combine(
                    courses.map { course ->
                        gpsPointDao.observePointsForCourse(course.id).map { points ->
                            SurveyTrack(course.id, course.name, points)
                        }
                    }
                ) { it.toList() }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _allDetections = MutableStateFlow<List<SurveyDetectionItem>>(emptyList())

    val detections: StateFlow<List<SurveyDetectionItem>> =
        combine(_allDetections, _severityFilter) { list, filter ->
            if (filter == null) list else list.filter { it.severity == filter }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _userLocation = MutableStateFlow<Pair<Double, Double>?>(null)
    val userLocation: StateFlow<Pair<Double, Double>?> = _userLocation.asStateFlow()

    private var locationJob: Job? = null

    init {
        startLocationUpdates()
        fetchDetections()
    }

    private fun fetchDetections() {
        viewModelScope.launch {
            runCatching {
                val surveys = courseDao.getSurveysOnce(userSession.userId)
                val approved = surveys.filter {
                    it.serverSurveyId != null && it.reviewStatus == "APPROVED"
                }
                val results = approved.map { survey ->
                    async {
                        runCatching {
                            apiService.getSurveyDetections(survey.serverSurveyId!!)
                                .detections
                                .filter { it.latitude != 0.0 || it.longitude != 0.0 }
                        }.getOrDefault(emptyList())
                    }
                }.awaitAll().flatten()
                _allDetections.value = results
            }
        }
    }

    private fun startLocationUpdates() {
        locationJob?.cancel()
        locationJob = viewModelScope.launch {
            runCatching {
                locationTracker.locationUpdates(2_000L).collect { loc ->
                    _userLocation.value = loc.latitude to loc.longitude
                }
            }
        }
    }

    /** Call on screen resume so the map gets a fresh fix if GPS was off at launch. */
    fun restartLocationUpdates() {
        if (_userLocation.value == null) startLocationUpdates()
    }

    fun setSeverityFilter(severity: String?) {
        _severityFilter.update { if (it == severity) null else severity }
    }
}
