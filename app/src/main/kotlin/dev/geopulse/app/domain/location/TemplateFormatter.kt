package dev.geopulse.app.domain.location

import dev.geopulse.app.domain.model.Destination
import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.model.TriggerMode
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object TemplateFormatter {
    private val isoFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z")
        .withZone(ZoneId.systemDefault())

    fun formatTimestamp(timestampMillis: Long): String =
        isoFormatter.format(Instant.ofEpochMilli(timestampMillis))

    fun formatMessage(
        template: String,
        sample: LocationSample,
        mode: TriggerMode,
    ): String {
        val raw = template.ifBlank { Destination.DEFAULT_TEMPLATE }
        val modeLabel = when (mode) {
            TriggerMode.ONE_TIME -> "One-Time"
            TriggerMode.PERIODIC -> "Periodic"
            TriggerMode.SCHEDULED_WINDOW -> "Scheduled"
        }
        val lat = String.format(Locale.US, "%.6f", sample.latitude)
        val lon = String.format(Locale.US, "%.6f", sample.longitude)
        val acc = String.format(Locale.US, "%.1f", sample.accuracyMeters)
        val alt = sample.altitudeMeters?.let { String.format(Locale.US, "%.1f", it) } ?: "N/A"
        val speed = String.format(Locale.US, "%.1f", sample.speedKmh)
        val bearing = sample.bearingDegrees?.let { String.format(Locale.US, "%.0f", it) } ?: "N/A"
        val battery = sample.batteryPercent?.let { "$it%" } ?: "N/A"
        val time = formatTimestamp(sample.timestampMillis)

        return raw
            .replace("{{lat}}", lat)
            .replace("{{lon}}", lon)
            .replace("{{accuracy}}", acc)
            .replace("{{altitude}}", alt)
            .replace("{{speed}}", speed)
            .replace("{{bearing}}", bearing)
            .replace("{{battery}}", battery)
            .replace("{{time}}", time)
            .replace("{{mode}}", modeLabel)
            .replace("{{provider}}", sample.provider)
            .replace("{{maps_url}}", sample.googleMapsUrl)
    }

    /**
     * Evaluates whether a sample passes per-destination and global movement filters.
     * One-time manual requests bypass movement filters so explicit user checks always deliver.
     */
    fun shouldDispatch(
        sample: LocationSample,
        previousDispatchedSample: LocationSample?,
        destination: Destination,
        globalMinDistanceMeters: Float,
        globalMinSpeedKmh: Float,
        mode: TriggerMode,
    ): FilterDecision {
        if (mode == TriggerMode.ONE_TIME) {
            return FilterDecision.Allowed
        }

        val requiredDistance = maxOf(destination.minDistanceMeters, globalMinDistanceMeters)
        if (requiredDistance > 0f && previousDispatchedSample != null) {
            val moved = previousDispatchedSample.distanceMetersTo(sample)
            if (moved < requiredDistance) {
                return FilterDecision.Skipped(
                    "Moved ${"%.1f".format(Locale.US, moved)}m (< ${"%.0f".format(Locale.US, requiredDistance)}m threshold)"
                )
            }
        }

        val requiredSpeed = maxOf(destination.minSpeedKmh, globalMinSpeedKmh)
        if (requiredSpeed > 0f && sample.speedKmh < requiredSpeed) {
            return FilterDecision.Skipped(
                "Speed ${"%.1f".format(Locale.US, sample.speedKmh)} km/h (< ${"%.1f".format(Locale.US, requiredSpeed)} km/h threshold)"
            )
        }

        return FilterDecision.Allowed
    }
}

sealed interface FilterDecision {
    data object Allowed : FilterDecision
    data class Skipped(val reason: String) : FilterDecision
}
