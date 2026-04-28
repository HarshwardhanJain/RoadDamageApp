package com.example.roaddamageapp.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.roaddamageapp.data.model.AnalyticsTimelinePoint
import com.example.roaddamageapp.data.model.DamageBreakdownPoint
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
    val fromMs: Long = System.currentTimeMillis() - 30 * 86_400_000L,
    val toMs: Long = System.currentTimeMillis()
)

@HiltViewModel
class AdminAnalyticsViewModel @Inject constructor(
    private val apiService: ApiService
) : ViewModel() {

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

    fun loadAnalytics() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val from = _state.value.fromMs
            val to   = _state.value.toMs
            val gran = granularityFor(from, to)
            try {
                val timelineDeferred  = async { apiService.adminGetAnalyticsTimeline(from, to, gran) }
                val breakdownDeferred = async { apiService.adminGetDamageBreakdown(from, to, gran) }
                val timeline  = timelineDeferred.await()
                val breakdown = breakdownDeferred.await()
                _state.update { it.copy(loading = false, timeline = timeline, damageBreakdown = breakdown) }
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.message ?: "Failed to load analytics") }
            }
        }
    }
}
