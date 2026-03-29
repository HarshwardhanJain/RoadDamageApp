package com.example.roaddamageapp.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.roaddamageapp.data.model.SignupRequest
import com.example.roaddamageapp.data.remote.ApiService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

@HiltViewModel
class SignupViewModel @Inject constructor(
    private val apiService: ApiService
) : ViewModel() {

    data class UiState(
        val loading: Boolean = false,
        val error: String? = null,
        val signupSuccess: Boolean = false
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    fun register(
        firstName: String,
        lastName: String,
        mobile: String?,
        email: String,
        password: String,
        confirmPassword: String
    ) {
        val validationError = when {
            firstName.isBlank() -> "First name required"
            lastName.isBlank() -> "Last name required"
            email.isBlank() -> "Email required"
            password.length < 8 -> "Min 8 characters"
            password != confirmPassword -> "Passwords do not match"
            else -> null
        }
        if (validationError != null) {
            _uiState.update { it.copy(error = validationError) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            runCatching {
                apiService.register(
                    SignupRequest(
                        firstName = firstName,
                        lastName = lastName,
                        mobile = mobile?.ifBlank { null },
                        email = email,
                        password = password
                    )
                )
            }.onSuccess {
                _uiState.update { it.copy(loading = false, signupSuccess = true) }
            }.onFailure { e ->
                val msg = when (e) {
                    is HttpException -> {
                        val body = runCatching {
                            e.response()?.errorBody()?.string()
                                ?.let { org.json.JSONObject(it).optString("detail", "").ifEmpty { null } }
                        }.getOrNull()
                        body ?: "Signup failed (${e.code()})"
                    }
                    else -> e.message ?: "Signup failed"
                }
                _uiState.update { it.copy(loading = false, error = msg) }
            }
        }
    }

    fun clearError() = _uiState.update { it.copy(error = null) }
    fun onNavigated() = _uiState.update { it.copy(signupSuccess = false) }
}
