package com.example.roaddamageapp.util

import javax.inject.Inject
import javax.inject.Singleton

/**
 * In-memory token cache used by [com.example.roaddamageapp.data.remote.AuthInterceptor]
 * to inject the Bearer token into every outgoing request.
 *
 * Kept in sync by [com.example.roaddamageapp.data.repository.UserPreferencesRepositoryImpl]
 * which continuously collects from DataStore.
 */
@Singleton
class TokenProvider @Inject constructor() {
    @Volatile
    var token: String? = null
}
