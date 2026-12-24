package dev.geopulse.app.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class TrackingStatus {
    IDLE,
    ONE_TIME_FETCHING,
    TRACKING,
    PAUSED,
}

@Serializable
enum class TriggerMode {
    ONE_TIME,
    PERIODIC,
    SCHEDULED_WINDOW,
}

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

@Serializable
data class TrackingConfig(
    val periodicEnabled: Boolean = false,
    val intervalMinutes: Int = 5,
    val minDistanceMeters: Float = 0f,
    val minSpeedKmh: Float = 0f,
    val highAccuracy: Boolean = true,
    val includeBatteryTelemetry: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val prominentDisclosureAccepted: Boolean = false,
    val trackingMasterEnabled: Boolean = true,
) {
    val intervalMillis: Long
        get() = intervalMinutes.coerceIn(1, 1440) * 60_000L
}

data class TrackingState(
    val status: TrackingStatus = TrackingStatus.IDLE,
    val lastSample: LocationSample? = null,
    val trail: List<LocationSample> = emptyList(),
    val nextUpdateAtMillis: Long? = null,
    val activeScheduleName: String? = null,
    val totalUpdatesInSession: Int = 0,
    val lastErrorMessage: String? = null,
    val lastDeliverySummary: String? = null,
)

@Serializable
data class ScheduleItem(
    val id: String,
    val label: String,
    val intervalMinutes: Int,
    val minDistanceMeters: Float = 0f,
    val highAccuracy: Boolean = true,
    val enabled: Boolean = true,
    val createdAtMillis: Long,
    val nextTriggerAtMillis: Long? = null,
)
