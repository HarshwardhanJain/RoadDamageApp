package com.example.roaddamageapp.ui.shared.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.roaddamageapp.data.repository.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val chunkDurationSeconds: Int = 300,
    val wifiOnly: Boolean = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val prefs: UserPreferencesRepository
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        prefs.chunkDurationFlow,
        prefs.wifiOnlyFlow
    ) { duration, wifiOnly ->
        SettingsUiState(chunkDurationSeconds = duration, wifiOnly = wifiOnly)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SettingsUiState())

    fun setChunkDuration(seconds: Int) {
        viewModelScope.launch { prefs.saveChunkDuration(seconds) }
    }

    fun setWifiOnly(enabled: Boolean) {
        viewModelScope.launch { prefs.saveWifiOnly(enabled) }
    }
}
