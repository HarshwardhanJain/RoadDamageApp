package com.example.roaddamageapp.data.location

import android.location.Location
import kotlinx.coroutines.flow.Flow

/**
 * Provides a continuous stream of GPS location updates.
 * Implementations use FusedLocationProviderClient under the hood.
 */
interface LocationTracker {
    /** Emits location updates while the flow is collected. Stops when cancelled. */
    fun locationUpdates(intervalMs: Long = 1_000L): Flow<Location>

    /** One-shot: returns the best last-known location, or null if unavailable. */
    suspend fun getLastLocation(): Location?
}
