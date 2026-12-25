package dev.geopulse.app.fakes

import dev.geopulse.app.data.crypto.SecretCipher
import dev.geopulse.app.data.network.RetryDelayStrategy
import dev.geopulse.app.domain.location.CoordinateCardRenderer
import dev.geopulse.app.domain.location.CoordinateImageCard
import dev.geopulse.app.domain.location.LocationClient
import dev.geopulse.app.domain.location.MapSnapshotOutcome
import dev.geopulse.app.domain.location.MapSnapshotRenderer
import dev.geopulse.app.domain.location.TrackingController
import dev.geopulse.app.domain.model.DeliveryRecord
import dev.geopulse.app.domain.model.Destination
import dev.geopulse.app.domain.model.DiagnosticEntry
import dev.geopulse.app.domain.model.DiagnosticLevel
import dev.geopulse.app.domain.model.LocationEventWithDeliveries
import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.model.MapSnapshotConfig
import dev.geopulse.app.domain.model.ScheduleItem
import dev.geopulse.app.domain.model.ThemeMode
import dev.geopulse.app.domain.model.TrackingConfig
import dev.geopulse.app.domain.model.TrackingState
import dev.geopulse.app.domain.model.TrackingStatus
import dev.geopulse.app.domain.model.TriggerMode
import dev.geopulse.app.domain.repository.DestinationRepository
import dev.geopulse.app.domain.repository.DiagnosticsRepository
import dev.geopulse.app.domain.repository.LocationHistoryRepository
import dev.geopulse.app.domain.repository.MapSnapshotRepository
import dev.geopulse.app.domain.repository.SettingsRepository
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class FakeCoordinateCardRenderer : CoordinateCardRenderer {
    val renderCount = AtomicLong(0)

    override fun renderCard(
        sample: LocationSample,
        mode: TriggerMode,
        trail: List<LocationSample>,
        subtitle: String?,
    ): CoordinateImageCard {
        renderCount.incrementAndGet()
        val syntheticPng = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x01, 0x02)
        return CoordinateImageCard(
            pngBytes = syntheticPng,
            width = CoordinateImageCard.WIDTH,
            height = CoordinateImageCard.HEIGHT,
            fileName = CoordinateImageCard.DEFAULT_FILENAME,
        )
    }
}

class FakeMapSnapshotRenderer(
    var nextOutcomeProvider: ((LocationSample, MapSnapshotConfig, TrackingConfig) -> MapSnapshotOutcome)? = null,
) : MapSnapshotRenderer {
    val renderCount = AtomicLong(0)
    val clearCount = AtomicLong(0)

    override suspend fun renderMapSnapshot(
        sample: LocationSample,
        mapConfig: MapSnapshotConfig,
        trackingConfig: TrackingConfig,
    ): MapSnapshotOutcome {
        renderCount.incrementAndGet()
        nextOutcomeProvider?.let { return it(sample, mapConfig, trackingConfig) }
        if (!mapConfig.isConfiguredAndEnabled) {
            return MapSnapshotOutcome.Disabled(MapSnapshotConfig.DISABLED_HINT)
        }
        if (!trackingConfig.prominentDisclosureAccepted) {
            return MapSnapshotOutcome.Disabled("Location disclosure required.")
        }
        val syntheticMapPng = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x09, 0x0A)
        return MapSnapshotOutcome.Ready(
            CoordinateImageCard(
                pngBytes = syntheticMapPng,
                width = CoordinateImageCard.WIDTH,
                height = CoordinateImageCard.HEIGHT,
                fileName = CoordinateImageCard.MAP_FILENAME,
            ),
        )
    }

    override fun clearCache() {
        clearCount.incrementAndGet()
    }
}

class InMemoryMapSnapshotRepository(
    initial: MapSnapshotConfig = MapSnapshotConfig(),
) : MapSnapshotRepository {
    private val _config = MutableStateFlow(initial)
    override val config: Flow<MapSnapshotConfig> = _config

    override suspend fun getSnapshotConfig(): MapSnapshotConfig = _config.value

    override suspend fun saveConfig(config: MapSnapshotConfig) {
        _config.value = config.copy(zoom = config.clampedZoom)
    }

    override suspend fun clearConfig() {
        _config.value = MapSnapshotConfig()
    }
}

class FakeSecretCipher : SecretCipher {
    override fun encrypt(plaintext: String): String =
        Base64.getEncoder().encodeToString(plaintext.toByteArray(StandardCharsets.UTF_8))

    override fun decrypt(ciphertext: String): String =
        String(Base64.getDecoder().decode(ciphertext), StandardCharsets.UTF_8)
}

class InstantRetryDelayStrategy : RetryDelayStrategy {
    val recordedAttemptIndices = mutableListOf<Int>()
    override suspend fun delayBeforeAttempt(attemptIndex: Int) {
        recordedAttemptIndices.add(attemptIndex)
    }
}

class FakeLocationClient(
    var nextResult: Result<LocationSample> = Result.success(sampleGps()),
    var locationEnabled: Boolean = true,
    var playServicesAvailable: Boolean = true,
) : LocationClient {
    val updatesFlow = MutableSharedFlow<LocationSample>(extraBufferCapacity = 8)

    override suspend fun getCurrentLocation(highAccuracy: Boolean): Result<LocationSample> = nextResult
    override suspend fun getLastKnownLocation(): LocationSample? = nextResult.getOrNull()
    override fun locationUpdates(intervalMillis: Long, minDistanceMeters: Float, highAccuracy: Boolean): Flow<LocationSample> =
        updatesFlow
    override fun isLocationEnabled(): Boolean = locationEnabled
    override fun isPlayServicesAvailable(): Boolean = playServicesAvailable
}

class FakeTrackingController(
    initialState: TrackingState = TrackingState(),
) : TrackingController {
    private val _state = MutableStateFlow(initialState)
    override val state: StateFlow<TrackingState> = _state.asStateFlow()

    var oneTimeResult: Result<LocationSample> = Result.success(sampleGps())

    override suspend fun requestOneTimeLocation(): Result<LocationSample> {
        oneTimeResult.onSuccess { sample ->
            _state.update {
                it.copy(
                    lastSample = sample,
                    lastDeliverySummary = "Delivered to 1 destination(s)",
                    lastErrorMessage = null,
                )
            }
        }.onFailure { err ->
            _state.update { it.copy(lastErrorMessage = err.message) }
        }
        return oneTimeResult
    }

    override suspend fun startPeriodicTracking(scheduleName: String?) {
        _state.update {
            it.copy(
                status = TrackingStatus.TRACKING,
                activeScheduleName = scheduleName,
                nextUpdateAtMillis = System.currentTimeMillis() + 300_000L,
            )
        }
    }

    override suspend fun pauseTracking() {
        _state.update { it.copy(status = TrackingStatus.PAUSED, nextUpdateAtMillis = null) }
    }

    override suspend fun resumeTracking() {
        _state.update {
            it.copy(
                status = TrackingStatus.TRACKING,
                nextUpdateAtMillis = System.currentTimeMillis() + 300_000L,
            )
        }
    }

    override suspend fun stopTracking() {
        _state.update {
            it.copy(
                status = TrackingStatus.IDLE,
                nextUpdateAtMillis = null,
                activeScheduleName = null,
                totalUpdatesInSession = 0,
            )
        }
    }

    override fun clearError() {
        _state.update { it.copy(lastErrorMessage = null) }
    }
}

class InMemorySettingsRepository(
    initial: TrackingConfig = TrackingConfig(),
) : SettingsRepository {
    private val _config = MutableStateFlow(initial)
    override val trackingConfig: Flow<TrackingConfig> = _config

    override suspend fun updateTrackingConfig(transform: (TrackingConfig) -> TrackingConfig) {
        _config.update(transform)
    }

    override suspend fun setThemeMode(mode: ThemeMode) = updateTrackingConfig { it.copy(themeMode = mode) }
    override suspend fun setDynamicColor(enabled: Boolean) = updateTrackingConfig { it.copy(dynamicColor = enabled) }
    override suspend fun setOnboardingCompleted(completed: Boolean, disclosureAccepted: Boolean) =
        updateTrackingConfig { it.copy(onboardingCompleted = completed, prominentDisclosureAccepted = disclosureAccepted) }
    override suspend fun setTrackingMasterEnabled(enabled: Boolean) =
        updateTrackingConfig { it.copy(trackingMasterEnabled = enabled, periodicEnabled = if (!enabled) false else it.periodicEnabled) }
    override suspend fun resetAllSettings() {
        _config.value = TrackingConfig(onboardingCompleted = true, prominentDisclosureAccepted = true)
    }
}

class InMemoryDestinationRepository(
    initial: List<Destination> = emptyList(),
) : DestinationRepository {
    private val _destinations = MutableStateFlow(initial)
    override val destinations: Flow<List<Destination>> = _destinations

    override suspend fun getDestinationsSnapshot(): List<Destination> = _destinations.value
    override suspend fun getDestinationById(id: String): Destination? = _destinations.value.firstOrNull { it.id == id }
    override suspend fun upsertDestination(destination: Destination) {
        _destinations.update { list ->
            val idx = list.indexOfFirst { it.id == destination.id }
            if (idx >= 0) list.toMutableList().apply { set(idx, destination) } else list + destination
        }
    }
    override suspend fun setDestinationEnabled(id: String, enabled: Boolean) {
        _destinations.update { list -> list.map { if (it.id == id) it.copy(enabled = enabled) else it } }
    }
    override suspend fun recordTestOutcome(id: String, success: Boolean, timestampMillis: Long) {
        _destinations.update { list ->
            list.map { if (it.id == id) it.copy(lastTestSuccess = success, lastTestedAtMillis = timestampMillis) else it }
        }
    }
    override suspend fun deleteDestination(id: String) {
        _destinations.update { list -> list.filterNot { it.id == id } }
    }
    override suspend fun clearAllDestinations() {
        _destinations.value = emptyList()
    }
}

class InMemoryHistoryRepository : LocationHistoryRepository {
    private val nextEventId = AtomicLong(1)
    private val nextDeliveryId = AtomicLong(1)
    private val _events = MutableStateFlow<List<LocationEventWithDeliveries>>(emptyList())
    private val _schedules = MutableStateFlow<List<ScheduleItem>>(emptyList())

    override val eventsWithDeliveries: Flow<List<LocationEventWithDeliveries>> = _events
    override val schedules: Flow<List<ScheduleItem>> = _schedules

    override suspend fun insertLocationEvent(sample: LocationSample, triggerMode: TriggerMode): Long {
        val id = nextEventId.getAndIncrement()
        _events.update { listOf(LocationEventWithDeliveries(id, sample, triggerMode, emptyList())) + it }
        return id
    }

    override suspend fun insertDeliveryRecord(record: DeliveryRecord) {
        val stored = record.copy(id = nextDeliveryId.getAndIncrement())
        _events.update { list ->
            list.map { ev ->
                if (ev.id == record.eventId) ev.copy(deliveries = ev.deliveries + stored) else ev
            }
        }
    }

    override suspend fun clearHistory() {
        _events.value = emptyList()
    }

    override suspend fun getLatestSample(): LocationSample? = _events.value.firstOrNull()?.sample

    override suspend fun upsertSchedule(schedule: ScheduleItem) {
        _schedules.update { list ->
            val idx = list.indexOfFirst { it.id == schedule.id }
            if (idx >= 0) list.toMutableList().apply { set(idx, schedule) } else listOf(schedule) + list
        }
    }

    override suspend fun setScheduleEnabled(id: String, enabled: Boolean) {
        _schedules.update { list -> list.map { if (it.id == id) it.copy(enabled = enabled) else it } }
    }

    override suspend fun deleteSchedule(id: String) {
        _schedules.update { list -> list.filterNot { it.id == id } }
    }
}

class InMemoryDiagnosticsRepository : DiagnosticsRepository {
    private val nextId = AtomicLong(1)
    private val _entries = MutableStateFlow<List<DiagnosticEntry>>(emptyList())
    override val entries: Flow<List<DiagnosticEntry>> = _entries

    override suspend fun log(level: DiagnosticLevel, source: String, message: String) {
        val entry = DiagnosticEntry(
            id = nextId.getAndIncrement(),
            level = level,
            source = source,
            message = message,
            timestampMillis = System.currentTimeMillis(),
        )
        _entries.update { listOf(entry) + it }
    }

    override suspend fun clearLogs() {
        _entries.value = emptyList()
    }
}

fun sampleGps(
    lat: Double = 37.422094,
    lon: Double = -122.083922,
    accuracy: Float = 5.4f,
    speedMps: Float = 3.5f,
    ts: Long = 1_766_592_000_000L,
): LocationSample = LocationSample(
    latitude = lat,
    longitude = lon,
    accuracyMeters = accuracy,
    altitudeMeters = 18.2,
    speedMetersPerSecond = speedMps,
    bearingDegrees = 42f,
    timestampMillis = ts,
    provider = "fused",
    batteryPercent = 91,
)
