package dev.geopulse.app.domain.model

enum class DeliveryStatus {
    SUCCESS,
    FAILED,
    RETRYING,
    SKIPPED_FILTER,
}

data class DeliveryRecord(
    val id: Long = 0,
    val eventId: Long,
    val destinationId: String,
    val destinationName: String,
    val destinationType: DestinationType,
    val status: DeliveryStatus,
    val attemptCount: Int,
    val httpCode: Int? = null,
    val message: String,
    val timestampMillis: Long,
)

data class LocationEventWithDeliveries(
    val id: Long,
    val sample: LocationSample,
    val triggerMode: TriggerMode,
    val deliveries: List<DeliveryRecord>,
)

enum class DiagnosticLevel {
    INFO,
    WARN,
    ERROR,
}

data class DiagnosticEntry(
    val id: Long = 0,
    val level: DiagnosticLevel,
    val source: String,
    val message: String,
    val timestampMillis: Long,
)
