package dev.geopulse.app.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.BatteryManager
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.geopulse.app.domain.location.LocationClient
import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.repository.SettingsRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@Singleton
class FusedLocationClientImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val fusedClient: FusedLocationProviderClient,
    private val settingsRepository: SettingsRepository,
) : LocationClient {

    override fun isLocationEnabled(): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return LocationManagerCompat.isLocationEnabled(lm)
    }

    override fun isPlayServicesAvailable(): Boolean =
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS

    fun hasForegroundLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    override suspend fun getCurrentLocation(highAccuracy: Boolean): Result<LocationSample> {
        if (!hasForegroundLocationPermission()) {
            return Result.failure(SecurityException("Location permission has not been granted."))
        }
        if (!isLocationEnabled()) {
            return Result.failure(IllegalStateException("Device location services (GPS) are turned off."))
        }
        return runCatching {
            val priority = if (highAccuracy) {
                Priority.PRIORITY_HIGH_ACCURACY
            } else {
                Priority.PRIORITY_BALANCED_POWER_ACCURACY
            }
            val request = CurrentLocationRequest.Builder()
                .setPriority(priority)
                .setMaxUpdateAgeMillis(15_000L)
                .setDurationMillis(10_000L)
                .build()
            val cts = CancellationTokenSource()
            val location = try {
                fusedClient.getCurrentLocation(request, cts.token).await()
                    ?: fusedClient.lastLocation.await()
            } finally {
                cts.cancel()
            }
            val includeBattery = settingsRepository.trackingConfig.first().includeBatteryTelemetry
            location?.toSample(if (includeBattery) readBatteryPercent() else null)
                ?: throw IllegalStateException("GPS signal unavailable. Try moving outdoors or enabling Wi-Fi location.")
        }
    }

    @SuppressLint("MissingPermission")
    override suspend fun getLastKnownLocation(): LocationSample? {
        if (!hasForegroundLocationPermission()) return null
        return runCatching {
            val includeBattery = settingsRepository.trackingConfig.first().includeBatteryTelemetry
            fusedClient.lastLocation.await()?.toSample(if (includeBattery) readBatteryPercent() else null)
        }.getOrNull()
    }

    @SuppressLint("MissingPermission")
    override fun locationUpdates(
        intervalMillis: Long,
        minDistanceMeters: Float,
        highAccuracy: Boolean,
    ): Flow<LocationSample> = callbackFlow {
        if (!hasForegroundLocationPermission()) {
            close(SecurityException("Location permission has not been granted."))
            return@callbackFlow
        }

        val priority = if (highAccuracy) {
            Priority.PRIORITY_HIGH_ACCURACY
        } else {
            Priority.PRIORITY_BALANCED_POWER_ACCURACY
        }
        val safeInterval = intervalMillis.coerceAtLeast(5_000L)
        val request = LocationRequest.Builder(priority, safeInterval)
            .setMinUpdateIntervalMillis((safeInterval / 2).coerceAtLeast(5_000L))
            .setMinUpdateDistanceMeters(minDistanceMeters.coerceAtLeast(0f))
            .setWaitForAccurateLocation(highAccuracy)
            .build()

        var includeBattery = settingsRepository.trackingConfig.first().includeBatteryTelemetry
        launch {
            settingsRepository.trackingConfig.collect { includeBattery = it.includeBatteryTelemetry }
        }

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                trySend(loc.toSample(if (includeBattery) readBatteryPercent() else null))
            }
        }

        fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
            .addOnFailureListener { err ->
                close(err)
            }

        awaitClose {
            fusedClient.removeLocationUpdates(callback)
        }
    }

    private fun readBatteryPercent(): Int? {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return null
        val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        return pct.takeIf { it in 0..100 }
    }

    private fun Location.toSample(batteryPercent: Int?): LocationSample = LocationSample(
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = accuracy,
        altitudeMeters = if (hasAltitude()) altitude else null,
        speedMetersPerSecond = if (hasSpeed()) speed else null,
        bearingDegrees = if (hasBearing()) bearing else null,
        timestampMillis = time.takeIf { it > 0 } ?: System.currentTimeMillis(),
        provider = provider ?: "fused",
        batteryPercent = batteryPercent,
    )
}
