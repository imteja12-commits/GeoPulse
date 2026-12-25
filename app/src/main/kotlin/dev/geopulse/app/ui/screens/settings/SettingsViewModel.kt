package dev.geopulse.app.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.geopulse.app.BuildConfig
import dev.geopulse.app.domain.location.LocationClient
import dev.geopulse.app.domain.location.MapSnapshotOutcome
import dev.geopulse.app.domain.location.MapSnapshotRenderer
import dev.geopulse.app.domain.location.TrackingController
import dev.geopulse.app.domain.model.DiagnosticEntry
import dev.geopulse.app.domain.model.DiagnosticLevel
import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.model.MapSnapshotConfig
import dev.geopulse.app.domain.model.ThemeMode
import dev.geopulse.app.domain.model.TrackingConfig
import dev.geopulse.app.domain.repository.DestinationRepository
import dev.geopulse.app.domain.repository.DiagnosticsRepository
import dev.geopulse.app.domain.repository.LocationHistoryRepository
import dev.geopulse.app.domain.repository.MapSnapshotRepository
import dev.geopulse.app.domain.repository.SettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val config: TrackingConfig = TrackingConfig(),
    val mapSnapshotConfig: MapSnapshotConfig = MapSnapshotConfig(),
    val diagnostics: List<DiagnosticEntry> = emptyList(),
    val selectedDiagnosticLevel: DiagnosticLevel? = null,
    val destinationCount: Int = 0,
    val playServicesAvailable: Boolean = false,
    val gpsEnabled: Boolean = false,
    val mapsApiKeyConfigured: Boolean = false,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val destinationRepository: DestinationRepository,
    private val historyRepository: LocationHistoryRepository,
    private val diagnosticsRepository: DiagnosticsRepository,
    private val trackingController: TrackingController,
    private val locationClient: LocationClient,
    private val mapSnapshotRepository: MapSnapshotRepository,
    private val mapSnapshotRenderer: MapSnapshotRenderer,
) : ViewModel() {

    constructor(
        settingsRepository: SettingsRepository,
        destinationRepository: DestinationRepository,
        historyRepository: LocationHistoryRepository,
        diagnosticsRepository: DiagnosticsRepository,
        trackingController: TrackingController,
        locationClient: LocationClient,
    ) : this(
        settingsRepository = settingsRepository,
        destinationRepository = destinationRepository,
        historyRepository = historyRepository,
        diagnosticsRepository = diagnosticsRepository,
        trackingController = trackingController,
        locationClient = locationClient,
        mapSnapshotRepository = NoOpMapSnapshotRepository,
        mapSnapshotRenderer = NoOpMapSnapshotRenderer,
    )

    private val selectedDiagnosticLevel = MutableStateFlow<DiagnosticLevel?>(null)
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.trackingConfig,
        mapSnapshotRepository.config,
        diagnosticsRepository.entries,
        selectedDiagnosticLevel,
        destinationRepository.destinations,
    ) { cfg, mapCfg, logs, levelFilter, dests ->
        val filteredLogs = if (levelFilter == null) logs else logs.filter { it.level == levelFilter }
        val key = BuildConfig.MAPS_API_KEY
        SettingsUiState(
            config = cfg,
            mapSnapshotConfig = mapCfg,
            diagnostics = filteredLogs,
            selectedDiagnosticLevel = levelFilter,
            destinationCount = dests.size,
            playServicesAvailable = locationClient.isPlayServicesAvailable(),
            gpsEnabled = locationClient.isLocationEnabled(),
            mapsApiKeyConfigured = key.isNotBlank() && key != "UNCONFIGURED" && !key.startsWith("YOUR_"),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState(),
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDynamicColor(enabled) }
    }

    fun setHighAccuracy(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateTrackingConfig { it.copy(highAccuracy = enabled) }
        }
    }

    fun setIncludeBatteryTelemetry(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateTrackingConfig { it.copy(includeBatteryTelemetry = enabled) }
        }
    }

    fun acceptProminentDisclosure() {
        viewModelScope.launch {
            settingsRepository.updateTrackingConfig { it.copy(prominentDisclosureAccepted = true) }
        }
    }

    fun saveMapSnapshotConfig(config: MapSnapshotConfig) {
        viewModelScope.launch {
            mapSnapshotRepository.saveConfig(config)
            mapSnapshotRenderer.clearCache()
            _events.tryEmit(
                if (config.enabled) "Map snapshot settings encrypted & saved." else "Map snapshot disabled.",
            )
        }
    }

    fun setTrackingMasterEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setTrackingMasterEnabled(enabled)
            if (!enabled) {
                trackingController.stopTracking()
                _events.tryEmit("Tracking master switch disabled. Active tracking stopped.")
            } else {
                _events.tryEmit("Tracking master switch enabled.")
            }
        }
    }

    fun setDiagnosticLevelFilter(level: DiagnosticLevel?) {
        selectedDiagnosticLevel.value = level
    }

    fun clearDiagnosticLogs() {
        viewModelScope.launch {
            diagnosticsRepository.clearLogs()
            _events.tryEmit("Diagnostic logs cleared.")
        }
    }

    fun clearEventHistory() {
        viewModelScope.launch {
            historyRepository.clearHistory()
            _events.tryEmit("Location event history cleared.")
        }
    }

    fun resetAppData() {
        viewModelScope.launch {
            trackingController.stopTracking()
            historyRepository.clearHistory()
            destinationRepository.clearAllDestinations()
            diagnosticsRepository.clearLogs()
            mapSnapshotRepository.clearConfig()
            mapSnapshotRenderer.clearCache()
            settingsRepository.resetAllSettings()
            _events.tryEmit("All GeoPulse settings, destinations, map keys, and logs reset.")
        }
    }
}

private object NoOpMapSnapshotRepository : MapSnapshotRepository {
    override val config: Flow<MapSnapshotConfig> = flowOf(MapSnapshotConfig())
    override suspend fun getSnapshotConfig(): MapSnapshotConfig = MapSnapshotConfig()
    override suspend fun saveConfig(config: MapSnapshotConfig) {}
    override suspend fun clearConfig() {}
}

private object NoOpMapSnapshotRenderer : MapSnapshotRenderer {
    override suspend fun renderMapSnapshot(
        sample: LocationSample,
        mapConfig: MapSnapshotConfig,
        trackingConfig: TrackingConfig,
    ): MapSnapshotOutcome = MapSnapshotOutcome.Disabled()

    override fun clearCache() {}
}
