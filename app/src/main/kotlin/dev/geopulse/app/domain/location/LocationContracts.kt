package dev.geopulse.app.domain.location

import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.model.TrackingState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface LocationClient {
    suspend fun getCurrentLocation(highAccuracy: Boolean = true): Result<LocationSample>
    suspend fun getLastKnownLocation(): LocationSample?
    fun locationUpdates(intervalMillis: Long, minDistanceMeters: Float, highAccuracy: Boolean): Flow<LocationSample>
    fun isLocationEnabled(): Boolean
    fun isPlayServicesAvailable(): Boolean
}

interface TrackingController {
    val state: StateFlow<TrackingState>
    suspend fun requestOneTimeLocation(): Result<LocationSample>
    suspend fun startPeriodicTracking(scheduleName: String? = null)
    suspend fun pauseTracking()
    suspend fun resumeTracking()
    suspend fun stopTracking()
    fun clearError()
}
