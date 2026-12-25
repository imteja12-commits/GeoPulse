package dev.geopulse.app.domain.repository

import dev.geopulse.app.domain.model.Destination
import dev.geopulse.app.domain.model.DiagnosticEntry
import dev.geopulse.app.domain.model.DiagnosticLevel
import dev.geopulse.app.domain.model.DeliveryRecord
import dev.geopulse.app.domain.model.LocationEventWithDeliveries
import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.model.MapSnapshotConfig
import dev.geopulse.app.domain.model.ScheduleItem
import dev.geopulse.app.domain.model.ThemeMode
import dev.geopulse.app.domain.model.TrackingConfig
import dev.geopulse.app.domain.model.TriggerMode
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val trackingConfig: Flow<TrackingConfig>
    suspend fun updateTrackingConfig(transform: (TrackingConfig) -> TrackingConfig)
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setDynamicColor(enabled: Boolean)
    suspend fun setOnboardingCompleted(completed: Boolean, disclosureAccepted: Boolean)
    suspend fun setTrackingMasterEnabled(enabled: Boolean)
    suspend fun resetAllSettings()
}

interface MapSnapshotRepository {
    val config: Flow<MapSnapshotConfig>
    suspend fun getSnapshotConfig(): MapSnapshotConfig
    suspend fun saveConfig(config: MapSnapshotConfig)
    suspend fun clearConfig()
}

interface DestinationRepository {
    val destinations: Flow<List<Destination>>
    suspend fun getDestinationsSnapshot(): List<Destination>
    suspend fun getDestinationById(id: String): Destination?
    suspend fun upsertDestination(destination: Destination)
    suspend fun setDestinationEnabled(id: String, enabled: Boolean)
    suspend fun recordTestOutcome(id: String, success: Boolean, timestampMillis: Long)
    suspend fun deleteDestination(id: String)
    suspend fun clearAllDestinations()
}

interface LocationHistoryRepository {
    val eventsWithDeliveries: Flow<List<LocationEventWithDeliveries>>
    val schedules: Flow<List<ScheduleItem>>
    suspend fun insertLocationEvent(sample: LocationSample, triggerMode: TriggerMode): Long
    suspend fun insertDeliveryRecord(record: DeliveryRecord)
    suspend fun clearHistory()
    suspend fun getLatestSample(): LocationSample?
    suspend fun upsertSchedule(schedule: ScheduleItem)
    suspend fun setScheduleEnabled(id: String, enabled: Boolean)
    suspend fun deleteSchedule(id: String)
}

interface DiagnosticsRepository {
    val entries: Flow<List<DiagnosticEntry>>
    suspend fun log(level: DiagnosticLevel, source: String, message: String)
    suspend fun clearLogs()
}
