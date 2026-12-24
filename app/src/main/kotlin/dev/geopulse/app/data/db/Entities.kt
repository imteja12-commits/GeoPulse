package dev.geopulse.app.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import dev.geopulse.app.domain.model.DeliveryRecord
import dev.geopulse.app.domain.model.DeliveryStatus
import dev.geopulse.app.domain.model.DestinationType
import dev.geopulse.app.domain.model.DiagnosticEntry
import dev.geopulse.app.domain.model.DiagnosticLevel
import dev.geopulse.app.domain.model.LocationEventWithDeliveries
import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.model.ScheduleItem
import dev.geopulse.app.domain.model.TriggerMode

@Entity(
    tableName = "location_events",
    indices = [Index(value = ["timestampMillis"])],
)
data class LocationEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val altitudeMeters: Double?,
    val speedMetersPerSecond: Float?,
    val bearingDegrees: Float?,
    val timestampMillis: Long,
    val provider: String,
    val batteryPercent: Int?,
    val triggerMode: String,
)

@Entity(
    tableName = "delivery_logs",
    foreignKeys = [
        ForeignKey(
            entity = LocationEventEntity::class,
            parentColumns = ["id"],
            childColumns = ["eventId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["eventId"]), Index(value = ["timestampMillis"])],
)
data class DeliveryLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventId: Long,
    val destinationId: String,
    val destinationName: String,
    val destinationType: String,
    val status: String,
    val attemptCount: Int,
    val httpCode: Int?,
    val message: String,
    val timestampMillis: Long,
)

data class LocationEventWithDeliveriesRelation(
    @Embedded val event: LocationEventEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "eventId",
    )
    val deliveries: List<DeliveryLogEntity>,
)

@Entity(
    tableName = "diagnostic_logs",
    indices = [Index(value = ["timestampMillis"])],
)
data class DiagnosticLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val level: String,
    val source: String,
    val message: String,
    val timestampMillis: Long,
)

@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey val id: String,
    val label: String,
    val intervalMinutes: Int,
    val minDistanceMeters: Float,
    val highAccuracy: Boolean,
    val enabled: Boolean,
    val createdAtMillis: Long,
    val nextTriggerAtMillis: Long?,
)

fun LocationEventEntity.toDomain(): LocationSample = LocationSample(
    latitude = latitude,
    longitude = longitude,
    accuracyMeters = accuracyMeters,
    altitudeMeters = altitudeMeters,
    speedMetersPerSecond = speedMetersPerSecond,
    bearingDegrees = bearingDegrees,
    timestampMillis = timestampMillis,
    provider = provider,
    batteryPercent = batteryPercent,
)

fun LocationSample.toEntity(triggerMode: TriggerMode): LocationEventEntity = LocationEventEntity(
    latitude = latitude,
    longitude = longitude,
    accuracyMeters = accuracyMeters,
    altitudeMeters = altitudeMeters,
    speedMetersPerSecond = speedMetersPerSecond,
    bearingDegrees = bearingDegrees,
    timestampMillis = timestampMillis,
    provider = provider,
    batteryPercent = batteryPercent,
    triggerMode = triggerMode.name,
)

fun DeliveryLogEntity.toDomain(): DeliveryRecord = DeliveryRecord(
    id = id,
    eventId = eventId,
    destinationId = destinationId,
    destinationName = destinationName,
    destinationType = runCatching { DestinationType.valueOf(destinationType) }.getOrDefault(DestinationType.WEBHOOK),
    status = runCatching { DeliveryStatus.valueOf(status) }.getOrDefault(DeliveryStatus.FAILED),
    attemptCount = attemptCount,
    httpCode = httpCode,
    message = message,
    timestampMillis = timestampMillis,
)

fun DeliveryRecord.toEntity(): DeliveryLogEntity = DeliveryLogEntity(
    id = id,
    eventId = eventId,
    destinationId = destinationId,
    destinationName = destinationName,
    destinationType = destinationType.name,
    status = status.name,
    attemptCount = attemptCount,
    httpCode = httpCode,
    message = message,
    timestampMillis = timestampMillis,
)

fun LocationEventWithDeliveriesRelation.toDomain(): LocationEventWithDeliveries =
    LocationEventWithDeliveries(
        id = event.id,
        sample = event.toDomain(),
        triggerMode = runCatching { TriggerMode.valueOf(event.triggerMode) }.getOrDefault(TriggerMode.PERIODIC),
        deliveries = deliveries.sortedBy { it.id }.map { it.toDomain() },
    )

fun DiagnosticLogEntity.toDomain(): DiagnosticEntry = DiagnosticEntry(
    id = id,
    level = runCatching { DiagnosticLevel.valueOf(level) }.getOrDefault(DiagnosticLevel.INFO),
    source = source,
    message = message,
    timestampMillis = timestampMillis,
)

fun ScheduleEntity.toDomain(): ScheduleItem = ScheduleItem(
    id = id,
    label = label,
    intervalMinutes = intervalMinutes,
    minDistanceMeters = minDistanceMeters,
    highAccuracy = highAccuracy,
    enabled = enabled,
    createdAtMillis = createdAtMillis,
    nextTriggerAtMillis = nextTriggerAtMillis,
)

fun ScheduleItem.toEntity(): ScheduleEntity = ScheduleEntity(
    id = id,
    label = label,
    intervalMinutes = intervalMinutes,
    minDistanceMeters = minDistanceMeters,
    highAccuracy = highAccuracy,
    enabled = enabled,
    createdAtMillis = createdAtMillis,
    nextTriggerAtMillis = nextTriggerAtMillis,
)
