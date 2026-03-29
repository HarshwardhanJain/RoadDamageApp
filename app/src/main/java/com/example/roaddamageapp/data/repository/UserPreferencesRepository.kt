package com.example.roaddamageapp.data.repository

import kotlinx.coroutines.flow.Flow

interface UserPreferencesRepository {
    /** Emits the current access token, or null if not logged in. */
    val tokenFlow: Flow<String?>

    /** Persist token to DataStore and update the in-memory TokenProvider. */
    suspend fun saveToken(token: String)

    /**
     * Save token after login.
     * If [rememberMe] is true the token is persisted to DataStore so the user
     * stays logged in across app restarts.  Otherwise only the in-memory
     * TokenProvider is updated — the session ends when the app process dies.
     */
    suspend fun saveTokenWithRememberMe(token: String, rememberMe: Boolean)

    /** Remove token from DataStore (logout). */
    suspend fun clearToken()

    /** Chunk duration in seconds chosen by the user (default 300 = 5 min). */
    val chunkDurationFlow: Flow<Int>
    suspend fun saveChunkDuration(seconds: Int)

    /** Whether uploads should only happen on WiFi. */
    val wifiOnlyFlow: Flow<Boolean>
    suspend fun saveWifiOnly(wifiOnly: Boolean)
}
