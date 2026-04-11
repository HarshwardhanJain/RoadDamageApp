package com.example.roaddamageapp.ui.citizen.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.roaddamageapp.data.model.MeResponse
import com.example.roaddamageapp.data.remote.ApiService
import com.example.roaddamageapp.data.repository.UserPreferencesRepository
import com.example.roaddamageapp.util.UserSession
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val apiService: ApiService,
    private val userPrefsRepo: UserPreferencesRepository,
    private val userSession: UserSession
) : ViewModel() {

    data class UiState(
        val loading: Boolean = true,
        val error: String? = null,
        val user: MeResponse? = null
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private val _logoutEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val logoutEvent: SharedFlow<Unit> = _logoutEvent.asSharedFlow()

    init {
        loadUser()
    }

    fun loadUser() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            runCatching { apiService.me() }
                .onSuccess { me ->
                    userSession.userId    = me.id
                    userSession.userName  = me.name
                    val parts = me.name.trim().split(" ", limit = 2)
                    userSession.userFirstName = parts.getOrElse(0) { "" }
                    userSession.userLastName  = parts.getOrElse(1) { "" }
                    userSession.userEmail = me.email
                    userSession.userRole  = me.role
                    userSession.userPhone = me.mobile ?: ""
                    _uiState.update { it.copy(loading = false, user = me) }
                }
                .onFailure { e -> _uiState.update { it.copy(loading = false, error = e.message ?: "Failed to load user") } }
        }
    }

    fun logout() {
        viewModelScope.launch {
            userPrefsRepo.clearToken()
            _logoutEvent.emit(Unit)
        }
    }
}
