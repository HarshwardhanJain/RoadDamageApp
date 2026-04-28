package com.example.roaddamageapp.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.roaddamageapp.data.model.AnalyticsTimelinePoint
import com.example.roaddamageapp.data.model.DamageBreakdownPoint
import com.example.roaddamageapp.data.model.SeverityTrendPoint
import com.example.roaddamageapp.data.remote.ApiService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

data class AdminAnalyticsState(
    val loading: Boolean = false,
    val error: String? = null,
    val timeline: List<AnalyticsTimelinePoint> = emptyList(),
    val damageBreakdown: List<DamageBreakdownPoint> = emptyList(),
    val severityTrend: List<SeverityTrendPoint> = emptyList(),
    val fromMs: Long = Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis,
    val toMs: Long = System.currentTimeMillis(),
    val lastLoadedAt: Long = 0L,
    val cachedFromMs: Long = 0L,
    val cachedToMs: Long = 0L
)

@HiltViewModel
class AdminAnalyticsViewModel @Inject constructor(
    private val apiService: ApiService
) : ViewModel() {

    companion object {
        private const val CACHE_TTL_MS = 5 * 60 * 1000L
    }

    private val _state = MutableStateFlow(AdminAnalyticsState())
    val state = _state.asStateFlow()

    init { loadAnalytics() }

    fun setDateRange(fromMs: Long, toMs: Long) {
        _state.update { it.copy(fromMs = fromMs, toMs = toMs) }
        loadAnalytics()
    }

    private fun granularityFor(fromMs: Long, toMs: Long): String {
        val days = (toMs - fromMs) / 86_400_000L
        return when {
            days <= 60  -> "day"
            days <= 180 -> "week"
            else        -> "month"
        }
    }

    fun loadAnalytics(force: Boolean = false) {
        val s = _state.value
        if (!force
            && s.timeline.isNotEmpty()
            && System.currentTimeMillis() - s.lastLoadedAt < CACHE_TTL_MS
            && s.cachedFromMs == s.fromMs
            && s.cachedToMs  == s.toMs) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val from = _state.value.fromMs
            val to   = _state.value.toMs
            val gran = granularityFor(from, to)
            try {
                val timelineDeferred  = async { apiService.adminGetAnalyticsTimeline(from, to, gran) }
                val breakdownDeferred = async { apiService.adminGetDamageBreakdown(from, to, gran) }
                val severityDeferred  = async { apiService.adminGetSeverityTrend(from, to, gran) }
                val timeline  = timelineDeferred.await()
                val breakdown = breakdownDeferred.await()
                val severity  = severityDeferred.await()
                _state.update { it.copy(loading = false, timeline = timeline, damageBreakdown = breakdown, severityTrend = severity, lastLoadedAt = System.currentTimeMillis(), cachedFromMs = from, cachedToMs = to) }
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.message ?: "Failed to load analytics") }
            }
        }
    }
}
