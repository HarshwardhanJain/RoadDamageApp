package com.example.roaddamageapp.ui.shared.profile

import android.content.Context
import android.net.Uri
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.roaddamageapp.data.model.AccountDeletionRequestBody
import com.example.roaddamageapp.data.model.UpdateProfileRequest
import com.example.roaddamageapp.data.remote.ApiService
import com.example.roaddamageapp.data.repository.UserPreferencesRepository
import com.example.roaddamageapp.util.UserSession
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val apiService: ApiService,
    private val userSession: UserSession,
    private val userPrefsRepo: UserPreferencesRepository,
    @param:ApplicationContext private val context: Context
) : ViewModel() {

    sealed class SaveState {
        object Idle : SaveState()
        object Loading : SaveState()
        object Success : SaveState()
        data class Error(val message: String) : SaveState()
    }

    private val prefs = context.getSharedPreferences("profile_prefs", Context.MODE_PRIVATE)

    private val _saveState = MutableStateFlow<SaveState>(SaveState.Idle)
    val saveState: StateFlow<SaveState> = _saveState.asStateFlow()

    private val _accountDeleted = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val accountDeleted: SharedFlow<Unit> = _accountDeleted.asSharedFlow()

    private val _logoutEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val logoutEvent: SharedFlow<Unit> = _logoutEvent.asSharedFlow()

    fun logout() {
        viewModelScope.launch {
            userPrefsRepo.clearToken()
            _logoutEvent.emit(Unit)
        }
    }

    private val _avatarUri = MutableStateFlow<Uri?>(loadSavedAvatarUri())
    val avatarUri: StateFlow<Uri?> = _avatarUri.asStateFlow()

    private fun avatarKey() = "avatar_path_${userSession.userId}"

    private fun loadSavedAvatarUri(): Uri? {
        val path = prefs.getString(avatarKey(), null) ?: return null
        val file = File(path)
        return if (file.exists()) Uri.fromFile(file) else null
    }

    fun saveAvatar(sourceUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val destDir = File(context.filesDir, "profile").also { it.mkdirs() }
                val destFile = File(destDir, "${userSession.userId}.jpg")
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    destFile.outputStream().use { output -> input.copyTo(output) }
                }
                destFile
            }.onSuccess { file ->
                prefs.edit { putString(avatarKey(), file.absolutePath) }
                _avatarUri.value = Uri.fromFile(file)
            }
        }
    }

    fun deleteAvatar() {
        viewModelScope.launch(Dispatchers.IO) {
            val path = prefs.getString(avatarKey(), null)
            if (path != null) File(path).delete()
            prefs.edit { remove(avatarKey()) }
            _avatarUri.value = null
        }
    }

    fun save(firstName: String, lastName: String, phone: String) {
        viewModelScope.launch {
            _saveState.value = SaveState.Loading
            runCatching {
                apiService.updateProfile(UpdateProfileRequest(firstName, lastName, phone))
            }.onSuccess {
                userSession.userFirstName = firstName
                userSession.userLastName  = lastName
                userSession.userPhone     = phone
                userSession.userName      = "$firstName $lastName".trim()
                _saveState.value = SaveState.Success
            }.onFailure { e ->
                _saveState.value = SaveState.Error(e.message ?: "Failed to save profile")
            }
        }
    }

    fun clearState() {
        _saveState.value = SaveState.Idle
    }

    fun requestAccountDeletion() {
        viewModelScope.launch {
            runCatching {
                apiService.requestAccountDeletion(AccountDeletionRequestBody())
            }.onSuccess {
                _saveState.value = SaveState.Error("Deletion request submitted. An admin will review it.")
            }.onFailure { e ->
                val msg = e.message ?: "Failed to submit request"
                _saveState.value = SaveState.Error(msg)
            }
        }
    }

    fun deleteAccount() {
        viewModelScope.launch {
            _saveState.value = SaveState.Loading
            runCatching {
                apiService.deleteMyAccount()
            }.onSuccess {
                _accountDeleted.emit(Unit)
            }.onFailure { e ->
                _saveState.value = SaveState.Error(e.message ?: "Failed to delete account")
            }
        }
    }
}
