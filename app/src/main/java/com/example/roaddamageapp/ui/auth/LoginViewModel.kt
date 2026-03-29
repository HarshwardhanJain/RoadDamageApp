package com.example.roaddamageapp.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.roaddamageapp.data.model.LoginRequest
import com.example.roaddamageapp.data.remote.ApiService
import com.example.roaddamageapp.data.repository.UserPreferencesRepository
import com.example.roaddamageapp.util.UserSession
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val apiService: ApiService,
    private val userPrefsRepo: UserPreferencesRepository,
    private val userSession: UserSession
) : ViewModel() {

    data class UiState(
        val loading: Boolean = false,
        val error: String? = null,
        val loginSuccess: Boolean = false
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    fun login(email: String, password: String, rememberMe: Boolean = false) {
        if (email.isBlank() || password.isBlank()) {
            _uiState.update { it.copy(error = if (email.isBlank()) "Email required" else "Password required") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            runCatching {
                val res = apiService.login(LoginRequest(email, password, rememberMe = rememberMe))
                userPrefsRepo.saveTokenWithRememberMe(res.accessToken, rememberMe)
                // Populate UserSession NOW so home-screen ViewModels read the correct userId
                // when they are initialized after navigation.
                val me = apiService.me()
                userSession.userId        = me.id
                userSession.userEmail     = me.email
                userSession.userName      = me.name
                userSession.userRole      = me.role
                userSession.userPhone     = me.mobile ?: ""
                val parts = me.name.trim().split(" ", limit = 2)
                userSession.userFirstName = parts.getOrElse(0) { "" }
                userSession.userLastName  = parts.getOrElse(1) { "" }
            }.onSuccess {
                _uiState.update { it.copy(loading = false, loginSuccess = true) }
            }.onFailure { e ->
                val msg = when (e) {
                    is HttpException -> "Login failed (${e.code()})"
                    else -> e.message ?: "Login failed"
                }
                _uiState.update { it.copy(loading = false, error = msg) }
            }
        }
    }

    fun clearError() = _uiState.update { it.copy(error = null) }
    fun onNavigated() = _uiState.update { it.copy(loginSuccess = false) }
}
