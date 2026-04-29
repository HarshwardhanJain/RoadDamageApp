package com.example.roaddamageapp.ui.citizen.alerts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.roaddamageapp.data.model.AlertResponse
import com.example.roaddamageapp.data.remote.ApiService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AlertsState(
    val loading: Boolean = false,
    val alerts: List<AlertResponse> = emptyList(),
    val error: String? = null
)

@HiltViewModel
class AlertsViewModel @Inject constructor(
    private val apiService: ApiService
) : ViewModel() {

    private val _state = MutableStateFlow(AlertsState())
    val state = _state.asStateFlow()

    init { loadAlerts() }

    fun loadAlerts() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            try {
                val alerts = apiService.getCitizenAlerts()
                _state.update { it.copy(loading = false, alerts = alerts) }
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.message ?: "Failed to load alerts") }
            }
        }
    }

    fun markRead(alertId: String) {
        viewModelScope.launch {
            try {
                apiService.markAlertRead(alertId)
                _state.update { s ->
                    s.copy(alerts = s.alerts.map { if (it.id == alertId) it.copy(isRead = true) else it })
                }
            } catch (_: Exception) {}
        }
    }
}
