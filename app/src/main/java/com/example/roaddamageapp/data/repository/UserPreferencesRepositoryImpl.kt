package com.example.roaddamageapp.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.roaddamageapp.util.TokenProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserPreferencesRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val tokenProvider: TokenProvider
) : UserPreferencesRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        private val KEY_ACCESS_TOKEN = stringPreferencesKey("accessToken")
        private val KEY_CHUNK_DURATION = intPreferencesKey("chunkDurationSeconds")
        private val KEY_WIFI_ONLY = booleanPreferencesKey("wifiOnly")
        private const val DEFAULT_CHUNK_DURATION = 300 // 5 minutes
    }

    init {
        // Continuously sync DataStore token → TokenProvider so AuthInterceptor
        // always has the latest value without any runBlocking call.
        scope.launch {
            dataStore.data.collect { prefs ->
                tokenProvider.token = prefs[KEY_ACCESS_TOKEN]
            }
        }
    }

    override val tokenFlow: Flow<String?> = dataStore.data.map { it[KEY_ACCESS_TOKEN] }

    override suspend fun saveToken(token: String) {
        dataStore.edit { it[KEY_ACCESS_TOKEN] = token }
        // TokenProvider will be updated by the collect above on next emission.
        // Set it eagerly too so callers don't need to wait for the flow.
        tokenProvider.token = token
    }

    override suspend fun saveTokenWithRememberMe(token: String, rememberMe: Boolean) {
        if (rememberMe) {
            saveToken(token)   // persist to DataStore so the session survives restarts
        } else {
            tokenProvider.token = token   // in-memory only; cleared when the process dies
        }
    }

    override suspend fun clearToken() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_ACCESS_TOKEN)
        }
        tokenProvider.token = null
    }

    override val chunkDurationFlow: Flow<Int> = dataStore.data.map {
        it[KEY_CHUNK_DURATION] ?: DEFAULT_CHUNK_DURATION
    }

    override suspend fun saveChunkDuration(seconds: Int) {
        dataStore.edit { it[KEY_CHUNK_DURATION] = seconds }
    }

    override val wifiOnlyFlow: Flow<Boolean> = dataStore.data.map {
        it[KEY_WIFI_ONLY] ?: false
    }

    override suspend fun saveWifiOnly(wifiOnly: Boolean) {
        dataStore.edit { it[KEY_WIFI_ONLY] = wifiOnly }
    }
}
