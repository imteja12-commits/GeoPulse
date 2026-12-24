package dev.geopulse.app.domain.model

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.serialization.Serializable

/**
 * Immutable snapshot of a single GPS / Fused Location fix.
 */
@Serializable
data class LocationSample(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val altitudeMeters: Double? = null,
    val speedMetersPerSecond: Float? = null,
    val bearingDegrees: Float? = null,
    val timestampMillis: Long,
    val provider: String = "fused",
    val batteryPercent: Int? = null,
) {
    val speedKmh: Double
        get() = ((speedMetersPerSecond ?: 0f).coerceAtLeast(0f)) * 3.6

    val googleMapsUrl: String
        get() = "https://maps.google.com?q=${"%.6f".format(latitude)},${"%.6f".format(longitude)}"

    /**
     * Haversine distance in meters between this sample and [other].
     */
    fun distanceMetersTo(other: LocationSample): Double {
        val earthRadiusMeters = 6_371_000.0
        val dLat = Math.toRadians(other.latitude - latitude)
        val dLon = Math.toRadians(other.longitude - longitude)
        val lat1 = Math.toRadians(latitude)
        val lat2 = Math.toRadians(other.latitude)

        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(lat1) * cos(lat2) * sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadiusMeters * c
    }
}
