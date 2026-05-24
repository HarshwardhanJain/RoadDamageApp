package com.example.roaddamageapp.ui.citizen.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.roaddamageapp.data.local.dao.ComplaintDao
import com.example.roaddamageapp.data.local.dao.SurveyDao
import com.example.roaddamageapp.data.local.dao.GpsPointDao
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
        val points: List<Pair<Double, Double>>  // lat to lng
    )

    private val _severityFilter = MutableStateFlow<String?>(null)
    private val _serverGpsTracks = MutableStateFlow<Map<Long, List<Pair<Double, Double>>>>(emptyMap())

    val complaints = complaintDao.getComplaintsByUserId(userSession.userId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Combines local GPS points with server-fetched tracks as fallback
    val surveyTracks: StateFlow<List<SurveyTrack>> =
        combine(
            courseDao.getSurveysByUser(userSession.userId)
                .flatMapLatest { courses ->
                    if (courses.isEmpty()) flowOf(emptyList())
                    else combine(
                        courses.map { course ->
                            gpsPointDao.observePointsForCourse(course.id).map { points ->
                                course to points.map { it.latitude to it.longitude }
                            }
                        }
                    ) { it.toList() }
                },
            _serverGpsTracks
        ) { localTracks, serverMap ->
            localTracks.map { (course, localPoints) ->
                val points = localPoints.ifEmpty { serverMap[course.id] ?: emptyList() }
                SurveyTrack(course.id, course.name, points)
            }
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
        fetchServerGpsTracks()
    }

    private fun fetchServerGpsTracks() {
        viewModelScope.launch {
            runCatching {
                val courses = courseDao.getSurveysOnce(userSession.userId)
                courses.filter { it.serverSurveyId != null }.forEach { course ->
                    runCatching {
                        val localEmpty = gpsPointDao.observePointsForCourse(course.id)
                            .map { it.isEmpty() }
                            .stateIn(viewModelScope, SharingStarted.Eagerly, true)
                            .value
                        if (localEmpty) {
                            val response = apiService.getSurveyGpsTrack(course.serverSurveyId!!)
                            if (response.points.isNotEmpty()) {
                                _serverGpsTracks.update {
                                    it + (course.id to response.points.map { p -> p.lat to p.lng })
                                }
                            }
                        }
                    }
                }
            }
        }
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

    fun refresh() {
        fetchDetections()
        fetchServerGpsTracks()
    }

    /** Call on screen resume so the map gets a fresh fix if GPS was off at launch. */
    fun restartLocationUpdates() {
        if (_userLocation.value == null) startLocationUpdates()
    }

    fun setSeverityFilter(severity: String?) {
        _severityFilter.update { if (it == severity) null else severity }
    }
}
